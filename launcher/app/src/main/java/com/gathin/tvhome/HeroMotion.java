package com.gathin.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The reflection that passes once over each new app's logo, as over glass: always the same one, always from the top left
 * to the bottom right, with no colour of its own. Only the logo takes it (LogoLight); the empty part of the card stays
 * still. Nothing moves once it has passed: Home at rest draws no frame at all.
 */
final class HeroMotion {
    private static final long PASS_MS = 1350;
    /** The way it goes, in degrees below the horizontal. */
    static final float ANGLE = 28f;
    /**
     * The reflection's strips, across it from its back to its front: {start, end, strength}, as shares of its width. A
     * wide veil with a clean edge, a gap, then a thin bright line. LIGHT is how much coloured and dark strokes brighten;
     * SHADE how much white ones dim, which is all that can show on them: they dim around the line and stay white on it.
     */
    private static final float[][] LIGHT = {{0.10f, 0.46f, 0.45f}, {0.60f, 0.74f, 0.95f}};
    private static final float[][] SHADE = {{0.06f, 0.42f, 0.22f}, {0.42f, 0.60f, 0.38f}, {0.74f, 0.94f, 0.38f}};

    private ValueAnimator pass;

    /** The card went or Home was left: the reflection is over. */
    void pause() {
        if (pass != null) pass.end();
    }

    /** Plays it over the logo of the card that stands at face in this view, once, after a delay. */
    void shine(View card, RectF face, LogoLight.Logo<Bitmap> logo, long delayMs) {
        if (pass != null) pass.end();
        if (logo == null) return;   // a picture with no logo to follow: nothing rather than light on everything
        Glass glass = new Glass(face, logo);
        card.setForeground(glass);
        pass = ValueAnimator.ofFloat(0f, 1f);
        pass.setStartDelay(delayMs);
        pass.setDuration(PASS_MS);
        pass.setInterpolator(new android.view.animation.PathInterpolator(0.4f, 0f, 0.35f, 1f));
        pass.addUpdateListener(a -> glass.at((float) a.getAnimatedValue()));
        pass.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (card.getForeground() == glass) card.setForeground(null);
            }
        });
        pass.start();
    }

    /** Home is going away. */
    void cancel() {
        if (pass != null) pass.cancel();
        pass = null;
    }

    private static final class Glass extends Drawable {
        private final RectF face, card = new RectF();
        private final LogoLight.Logo<Bitmap> logo;
        private final Paint strokes = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Paint whites = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private float width, from, to, high, low, t = -1f;

        Glass(RectF face, LogoLight.Logo<Bitmap> logo) {
            this.face = face;
            this.logo = logo;
        }

        void at(float t) {
            this.t = t;
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(Rect b) {
            card.set(face);
            card.offset(b.left, b.top);
            picture(strokes, logo.strokes);
            picture(whites, logo.whites);
            width = card.height() * 0.72f;
            // Measured along its way (across: along the strips), from just before the top left corner to just past the
            // bottom right one.
            double a = Math.toRadians(ANGLE);
            float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
            from = card.left * dx + card.top * dy - width;
            to = card.right * dx + card.bottom * dy;
            high = card.top * dx - card.right * dy;
            low = card.bottom * dx - card.left * dy;
        }

        /** Paints with the logo's shape, which stays in its place on the card while the strips, drawn turned, pass. */
        private void picture(Paint paint, Bitmap b) {
            if (b == null) return;
            BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(card.width() / b.getWidth(), card.height() / b.getHeight());
            m.postTranslate(card.left, card.top);
            m.postRotate(-ANGLE);
            s.setLocalMatrix(m);
            paint.setShader(s);
        }

        @Override
        public void draw(Canvas canvas) {
            if (t <= 0f || t >= 1f) return;
            canvas.save();
            canvas.clipRect(card);
            canvas.rotate(ANGLE);
            float x = from + t * (to - from);
            if (logo.strokes != null) strips(canvas, x, LIGHT, strokes);
            if (logo.whites != null) strips(canvas, x, SHADE, whites);
            canvas.restore();
        }

        private void strips(Canvas canvas, float x, float[][] strips, Paint paint) {
            for (float[] s : strips) {
                paint.setAlpha(Math.round(255 * s[2]));
                canvas.drawRect(x + s[0] * width, high, x + s[1] * width, low, paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
