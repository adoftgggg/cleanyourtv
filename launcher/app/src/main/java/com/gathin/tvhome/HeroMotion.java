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
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.Random;

/**
 * The light that plays once over each new band. One effect is drawn for a whole visit to Home and every app gets that
 * one (a different effect at each app read as noise); the next visit draws another. It follows the remote: moving right,
 * the light travels right. It is masked by the band's own picture, so it lies exactly on the shape shown. Nothing moves
 * once it has passed: Home at rest draws no frame at all.
 */
final class HeroMotion {
    /** A slanted beam in the direction moved; a halo opening from the card; a soft light coming down. */
    static final int BEAM = 0, HALO = 1, DAWN = 2, EFFECTS = 3;
    private static final long SHINE_MS = 900;
    private static final float SLANT = 20f;

    /** Kept across Home's rebuilds in one process, so a rebuild does not bring the same effect twice. */
    private static int effect = -1;

    private ValueAnimator shine;

    /** An effect other than the last one. */
    static int nextEffect(int last, int draw) {
        int e = Math.floorMod(draw, EFFECTS - (last >= 0 ? 1 : 0));
        return last >= 0 && e >= last ? e + 1 : e;
    }

    /** Home is shown again: this visit's effect. */
    void newVisit() {
        effect = nextEffect(effect, new Random().nextInt(Integer.MAX_VALUE));
    }

    /** The light's direction in degrees (screen y down) for an effect and the way moved: -1 left, 1 right, 0 neither. */
    static float angle(int effect, int way) {
        if (effect == DAWN) return 90f;
        return way < 0 ? 180f + SLANT : -SLANT;
    }

    /** The card went or Home was left: the effect ends where it is. */
    void pause() {
        if (shine != null) shine.end();
    }

    /** A new band arrived, moving the way given (-1 left, 1 right, 0 up or down): play this visit's light over it, once. */
    void shine(View card, android.graphics.Bitmap shape, int way, long delayMs) {
        if (shine != null) shine.end();
        if (effect < 0) newVisit();
        Shine light = new Shine(effect, angle(effect, way), shape);
        card.setForeground(light);
        shine = ValueAnimator.ofFloat(0f, 1f);
        shine.setStartDelay(delayMs);
        shine.setDuration(SHINE_MS);
        shine.setInterpolator(new android.view.animation.PathInterpolator(0.3f, 0f, 0.3f, 1f));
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
        private final int mode;
        private final float angle;
        private final android.graphics.Bitmap shape;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix matrix = new Matrix();
        private final RectF card = new RectF();
        private Shader light, mask;
        /** Sweep: where the band starts and ends along its direction, and its width. */
        private float from, to, band;
        private float t = -1f;

        Shine(int mode, float angle, android.graphics.Bitmap shape) {
            this.mode = mode;
            this.angle = angle;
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
            if (mode != HALO) {
                // A beam across the band, perpendicular to its direction: its coordinate along the direction is
                // p.d - s, so it runs from the band's nearest corner (minus the beam) to its farthest.
                band = Math.max(1f, card.height() * (mode == DAWN ? 0.9f : 0.75f));
                double a = Math.toRadians(angle);
                float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                float[] p = {card.left * dx + card.top * dy, card.right * dx + card.top * dy,
                        card.left * dx + card.bottom * dy, card.right * dx + card.bottom * dy};
                from = Math.min(Math.min(p[0], p[1]), Math.min(p[2], p[3])) - band;
                to = Math.max(Math.max(p[0], p[1]), Math.max(p[2], p[3]));
                int peak = mode == DAWN ? 0x40FFFFFF : 0x59FFFFFF;
                light = new LinearGradient(0, 0, band, 0, new int[] {0x00FFFFFF, peak & 0xFFFFFF | (peak >>> 25) << 24, peak,
                        peak & 0xFFFFFF | (peak >>> 25) << 24, 0x00FFFFFF},
                        new float[] {0f, 0.28f, 0.5f, 0.72f, 1f}, Shader.TileMode.CLAMP);
            } else {
                light = new RadialGradient(cx, cy, Math.max(1f, card.width() / 2f), new int[] {0x00FFFFFF, 0x00FFFFFF,
                        0x59FFFFFF, 0x00FFFFFF}, new float[] {0f, 0.45f, 0.75f, 1f}, Shader.TileMode.CLAMP);
            }
        }

        @Override
        public void draw(Canvas canvas) {
            if (light == null || mask == null || t < 0f || t >= 1f) return;
            float cx = card.centerX(), cy = card.centerY();
            if (mode != HALO) {
                matrix.setTranslate(from + t * (to - from), 0f);
                matrix.postRotate(angle);
                paint.setAlpha(255);
            } else {
                // The halo opens from behind the card to past the ends, and fades as it goes.
                float s = 0.15f + 1.35f * t;
                matrix.setScale(s, s, cx, cy);
                paint.setAlpha(Math.round(255 * (1f - t)));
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
