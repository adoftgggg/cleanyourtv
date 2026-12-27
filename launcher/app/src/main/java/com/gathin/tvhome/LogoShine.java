package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The light that passes once over each new app's logo, as over polished glass: the very same for every app, always from
 * the top left to the bottom right, white and soft. The logo lights up where it passes and spills a little of that light
 * over its edges (LogoLight); the empty part of the card stays still. It belongs to the artwork: when the next app pushes
 * this one out, its light goes on and leaves with it.
 */
final class LogoShine {
    /** The way it goes, in degrees below the horizontal. */
    private static final float ANGLE = 28f;
    /** Across the light: it comes up and goes down softly. */
    private static final int[] BLOOM = {0x00FFFFFF, 0x1AFFFFFF, 0x80FFFFFF, 0xF2FFFFFF, 0xFFFFFFFF, 0xF2FFFFFF,
            0x80FFFFFF, 0x1AFFFFFF, 0x00FFFFFF};
    private static final float DX = (float) Math.cos(Math.toRadians(ANGLE)), DY = (float) Math.sin(Math.toRadians(ANGLE));

    private final int logoW, logoH;
    private final Shader logo, bloom;
    private final float width;
    private final Matrix matrix = new Matrix();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** @param height the card's height, which sets how wide the light is */
    LogoShine(Bitmap lit, float height) {
        logoW = lit.getWidth();
        logoH = lit.getHeight();
        width = height * 0.95f;
        logo = new BitmapShader(lit, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        bloom = new LinearGradient(0, 0, width, 0, BLOOM, null, Shader.TileMode.CLAMP);
    }

    /** The light at t of its way (0 to 1) over the artwork, which stands dx, dy away from the card. */
    void draw(Canvas c, RectF card, float dx, float dy, float t) {
        if (t <= 0f || t >= 1f) return;
        float l = card.left + dx, top = card.top + dy, r = card.right + dx, b = card.bottom + dy;
        // Along its way, from just before the top left corner to just past the bottom right one.
        float from = l * DX + top * DY - width, x = from + t * (r * DX + b * DY - from);
        matrix.setScale(card.width() / logoW, card.height() / logoH);
        matrix.postTranslate(l, top);
        matrix.postRotate(-ANGLE);
        logo.setLocalMatrix(matrix);
        matrix.setTranslate(x, 0f);
        bloom.setLocalMatrix(matrix);
        // A new compose each frame, so the moved light is never a stale copy.
        paint.setShader(new ComposeShader(logo, bloom, PorterDuff.Mode.DST_IN));
        c.save();
        c.clipRect(card);
        c.rotate(ANGLE);
        c.drawRect(x, top * DX - r * DY, x + width, b * DX - l * DY, paint);
        c.restore();
    }
}
