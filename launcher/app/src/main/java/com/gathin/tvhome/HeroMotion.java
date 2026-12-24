package com.gathin.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Random;

/**
 * The hero card's life on Home: each new card gets one light effect, drawn at random among six (a band sweeping across
 * it in one of four directions, a ring of light opening from its centre, or a beam turning once over it) masked by the
 * card's own picture so it lies exactly on the shape shown, then drifts slowly towards the viewer (2% larger and a few pixels up, left or right, over six seconds) and comes to rest.
 * Nothing moves once it rests: a breath that never stopped drew 60 frames a second and took 28% of the Xiaomi box's CPU
 * with Home idle; this costs those six seconds after a move and nothing after. Only view properties move (RenderNode
 * scale and translation) and one gradient is drawn, so no frame re-records the card itself.
 */
final class HeroMotion {
    private static final long DRIFT_MS = 6000;
    private static final float DRIFT_SCALE = 1.012f;   // a band the width of the screen: 1% is already 20 px

    /** The effects, in Shine.mode order: four sweeps (angle in degrees, screen y down), the ring and the rim glint. */
    static final int SWEEP_UP_RIGHT = 0, SWEEP_DOWN_LEFT = 1, SWEEP_DOWN = 2, SWEEP_LEFT = 3, RING = 4, RIM = 5;
    static final int EFFECTS = 6;
    private static final float[] SWEEP_ANGLES = {-30f, 150f, 80f, 195f};

    private final float density;
    private final Random random = new Random();
    private int lastEffect = -1;
    private ValueAnimator shine;

    HeroMotion(float density) {
        this.density = density;
    }

    /** An effect other than the last one, so two cards in a row never get the same. */
    static int nextEffect(int last, int draw) {
        int e = Math.floorMod(draw, EFFECTS - (last >= 0 ? 1 : 0));
        return last >= 0 && e >= last ? e + 1 : e;
    }

    /** The card has settled from its entrance: drift towards the viewer, once, up or a little to one side. */
    void drift(View card) {
        float x = 0f, y = -5 * density;
        switch (random.nextInt(3)) {
            case 1: x = -4 * density; y = -3 * density; break;
            case 2: x = 4 * density; y = -3 * density; break;
            default: break;
        }
        card.animate().scaleX(DRIFT_SCALE).scaleY(DRIFT_SCALE).translationX(x).translationY(y).setDuration(DRIFT_MS)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    /** The card went or Home was left: the effect ends where it is. */
    void pause() {
        if (shine != null) shine.end();
    }

    /**
     * A new card arrived: play one light effect across it, once, after delayMs. The light is masked by the card's own
     * picture (its alpha), so it lies exactly on the shape shown, soft edges and all, never on the bitmap's corners.
     */
    void shine(View card, android.graphics.Bitmap shape, long delayMs) {
        if (shine != null) shine.end();
        int effect = nextEffect(lastEffect, random.nextInt(Integer.MAX_VALUE));
        lastEffect = effect;
        Shine light = new Shine(effect, shape);
        card.setForeground(light);
        shine = ValueAnimator.ofFloat(0f, 1f);
        shine.setStartDelay(delayMs);
        shine.setDuration(effect == RIM ? 1500 : effect == RING ? 1000 : 1100);
        shine.setInterpolator(new DecelerateInterpolator(effect == RIM ? 1f : 1.4f));
        shine.addUpdateListener(a -> light.at((float) a.getAnimatedValue()));
        shine.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (card.getForeground() == light) card.setForeground(null);
            }
        });
        shine.start();
    }

    /** Home is going away. */
    void cancel() {
        if (shine != null) shine.cancel();
        shine = null;
    }

    /**
     * One light effect over the card, through its picture's alpha (SRC_IN over a shader of the picture), so the light
     * has the card's exact shape; at(t) plays it.
     */
    private static final class Shine extends Drawable {
        private static final int PEAK = 0x66;
        private final int mode;
        private final android.graphics.Bitmap shape;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix matrix = new Matrix();
        private final RectF card = new RectF();
        private Shader light, mask;
        /** Sweep: where the band starts and ends along its direction, and its width. */
        private float from, to, band;
        private float t = -1f;

        Shine(int mode, android.graphics.Bitmap shape) {
            this.mode = mode;
            this.shape = shape;
        }

        void at(float t) {
            this.t = t;
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(Rect b) {
            card.set(b);
            float cx = card.centerX(), cy = card.centerY();
            if (shape != null && !shape.isRecycled() && shape.getWidth() > 0 && shape.getHeight() > 0) {
                android.graphics.BitmapShader bs = new android.graphics.BitmapShader(shape, Shader.TileMode.CLAMP,
                        Shader.TileMode.CLAMP);
                Matrix m = new Matrix();
                m.setScale(card.width() / shape.getWidth(), card.height() / shape.getHeight());
                m.postTranslate(card.left, card.top);
                bs.setLocalMatrix(m);
                mask = bs;
            }
            if (mode < RING) {
                // A band across the card, perpendicular to its direction: its coordinate along the direction is
                // p.d - s, so it runs from the card's nearest corner (minus the band) to its farthest.
                band = Math.max(1f, Math.min(card.width(), card.height()) * 0.55f);
                double a = Math.toRadians(SWEEP_ANGLES[mode]);
                float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                float[] p = {card.left * dx + card.top * dy, card.right * dx + card.top * dy,
                        card.left * dx + card.bottom * dy, card.right * dx + card.bottom * dy};
                from = Math.min(Math.min(p[0], p[1]), Math.min(p[2], p[3])) - band;
                to = Math.max(Math.max(p[0], p[1]), Math.max(p[2], p[3]));
                light = new LinearGradient(0, 0, band, 0, new int[] {0x00FFFFFF, PEAK << 24 | 0xFFFFFF, 0x00FFFFFF},
                        new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            } else if (mode == RING) {
                float r = (float) Math.hypot(card.width(), card.height()) / 2f;
                light = new RadialGradient(cx, cy, Math.max(1f, r), new int[] {0x00FFFFFF, 0x00FFFFFF,
                        PEAK << 24 | 0xFFFFFF, 0x00FFFFFF}, new float[] {0f, 0.62f, 0.8f, 1f}, Shader.TileMode.CLAMP);
            } else {
                // A beam of light turning once over the card, like a lighthouse sweeping it.
                light = new SweepGradient(cx, cy, new int[] {0x00FFFFFF, 0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF},
                        new float[] {0f, 0.84f, 0.95f, 1f});
            }
        }

        @Override
        public void draw(Canvas canvas) {
            if (light == null || mask == null || t < 0f || t >= 1f) return;
            float cx = card.centerX(), cy = card.centerY();
            if (mode < RING) {
                matrix.setTranslate(from + t * (to - from), 0f);
                matrix.postRotate(SWEEP_ANGLES[mode]);
                paint.setAlpha(255);
            } else if (mode == RING) {
                // The ring opens from the centre to past the corners and fades as it goes.
                float s = 0.25f + 1.1f * t;
                matrix.setScale(s, s, cx, cy);
                paint.setAlpha(Math.round(255 * (1f - t)));
            } else {
                matrix.setRotate(-90f + 360f * t, cx, cy);
                paint.setAlpha(Math.round(255 * Math.min(1f, (1f - t) * 4f)));
            }
            light.setLocalMatrix(matrix);
            // A new compose each frame, so the moved light is never a stale copy; the picture keeps only its alpha.
            paint.setShader(new android.graphics.ComposeShader(mask, light, android.graphics.PorterDuff.Mode.SRC_IN));
            canvas.drawRect(card, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            paint.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
