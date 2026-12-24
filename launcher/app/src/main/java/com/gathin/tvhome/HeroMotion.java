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
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * The hero card's life on Home: each new card gets a light sweep across it, then drifts slowly towards the viewer (2%
 * larger and a few pixels higher over six seconds) and comes to rest. Nothing moves once it rests: a breath that never
 * stopped drew 60 frames a second and took 28% of the Xiaomi box's CPU with Home idle; this costs those six seconds
 * after a move and nothing after. Only view properties move (RenderNode scale and translation) and one gradient band is
 * drawn, so no frame re-records the card itself.
 */
final class HeroMotion {
    private static final long DRIFT_MS = 6000;
    private static final float DRIFT_SCALE = 1.02f;
    private static final long SHINE_MS = 1100;

    private final float lift;
    private ValueAnimator shine;

    HeroMotion(float density) {
        this.lift = -5 * density;
    }

    /** The card has settled from its entrance: drift towards the viewer, once. */
    void drift(View card) {
        card.animate().scaleX(DRIFT_SCALE).scaleY(DRIFT_SCALE).translationY(lift).setDuration(DRIFT_MS)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    /** The card went or Home was left: the sweep ends where it is. */
    void pause() {
        if (shine != null) shine.end();
    }

    /** A new card arrived: sweep a soft light across it, once, after delayMs. */
    void shine(View card, int pad, float radius, long delayMs) {
        if (shine != null) shine.end();
        Shine band = new Shine(pad, radius);
        card.setForeground(band);
        shine = ValueAnimator.ofFloat(0f, 1f);
        shine.setStartDelay(delayMs);
        shine.setDuration(SHINE_MS);
        shine.setInterpolator(new DecelerateInterpolator(1.4f));
        shine.addUpdateListener(a -> band.at((float) a.getAnimatedValue()));
        shine.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (card.getForeground() == band) card.setForeground(null);
            }
        });
        shine.start();
    }

    /** Home is going away. */
    void cancel() {
        if (shine != null) shine.cancel();
        shine = null;
    }

    /** A diagonal band of white light inside the card's rounded rectangle; at(t) moves it from left to right. */
    private static final class Shine extends Drawable {
        private final int pad;
        private final float radius;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix matrix = new Matrix();
        private final RectF card = new RectF();
        private LinearGradient gradient;
        private float t = -1f;

        Shine(int pad, float radius) {
            this.pad = pad;
            this.radius = radius;
        }

        void at(float t) {
            this.t = t;
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(Rect b) {
            card.set(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad);
            float w = Math.max(1f, card.width() * 0.35f);
            // The band, before it is moved: a soft white peak, tilted by its own length across the card's height.
            gradient = new LinearGradient(0, 0, w, -card.height() * 0.5f,
                    new int[] {0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF}, new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            paint.setShader(gradient);
        }

        @Override
        public void draw(Canvas canvas) {
            if (gradient == null || t < 0f || t >= 1f) return;
            float w = card.width() * 0.35f;
            matrix.setTranslate(card.left - w + t * (card.width() + 2 * w), card.top);
            gradient.setLocalMatrix(matrix);
            canvas.drawRoundRect(card, radius, radius, paint);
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
