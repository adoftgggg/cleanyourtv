package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** An on/off switch at the end of a settings row: only a picture, the row itself takes the press. */
final class SwitchMark extends Drawable {
    private final boolean on;
    private final int onColor;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    SwitchMark(boolean on, int onColor, float density) {
        this.on = on;
        this.onColor = onColor;
        this.density = density;
        setBounds(0, 0, getIntrinsicWidth(), getIntrinsicHeight());
    }

    @Override
    public void draw(Canvas c) {
        float l = getBounds().left, t = getBounds().top, w = getIntrinsicWidth(), h = getIntrinsicHeight(), r = h / 2f;
        paint.setColor(on ? onColor : 0x668A94A3);
        c.drawRoundRect(l, t, l + w, t + h, r, r, paint);
        float x = on ? l + w - r : l + r;
        paint.setColor(0x26000000);
        c.drawCircle(x, t + r + density, r - 2f * density, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(x, t + r, r - 2.5f * density, paint);
    }

    @Override
    public int getIntrinsicWidth() {
        return Math.round(50 * density);
    }

    @Override
    public int getIntrinsicHeight() {
        return Math.round(30 * density);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
