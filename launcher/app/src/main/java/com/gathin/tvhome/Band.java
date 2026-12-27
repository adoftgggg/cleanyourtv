package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;

/**
 * The focused app on Home, between the clock and the dock: a light of its colour with no outline, that dissolves into
 * the screen on every side, and standing sharp in it its banner on a card, and its name in line with the clock. The light is a tiny picture the GPU stretches (it has nothing sharp to lose)
 * and only the card is kept at full size, so an app costs about 1 MB instead of 4 and all of them stay ready.
 */
final class Band {
    /** The light, a fraction of the band's size; its alpha is the light's exact shape (HeroMotion plays through it). */
    final Bitmap light;
    private final Bitmap card;
    private final String name;
    final int width, height;

    Band(Bitmap light, Bitmap card, String name, int width, int height) {
        this.light = light;
        this.card = card;
        this.name = name == null ? "" : name;
        this.width = width;
        this.height = height;
    }

    int kilobytes() {
        return (light.getWidth() * light.getHeight() + card.getWidth() * card.getHeight()) * 4 / 1024 + 1;
    }

    /** The name's look: Home's own face and ink, the side margin, the screen's density and whether it reads right to left. */
    static final class Type {
        final Typeface face;
        final int ink;
        final float margin, density;
        final boolean rtl;

        Type(Typeface face, int ink, float margin, float density, boolean rtl) {
            this.face = face;
            this.ink = ink;
            this.margin = margin;
            this.density = density;
            this.rtl = rtl;
        }
    }

    /** A drawable of this band for one view. */
    Drawable drawable(Type type) {
        return new Picture(type);
    }

    private final class Picture extends Drawable {
        private final Type type;
        private final String title;
        private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF whole = new RectF();

        Picture(Type type) {
            this.type = type;
            float room = (width - card.getWidth()) / 2f - type.margin;   // between the margin and the card's shadow
            big.setTypeface(type.face);
            big.setColor(type.ink);
            big.setTextSize(48 * type.density);
            big.setLetterSpacing(-0.015f);
            float w = big.measureText(name);
            if (w > room) big.setTextSize(big.getTextSize() * Math.max(0.6f, room / w));
            title = android.text.TextUtils.ellipsize(name, big, room, android.text.TextUtils.TruncateAt.END).toString();
        }

        @Override
        public void draw(Canvas c) {
            whole.set(getBounds());
            c.drawBitmap(light, null, whole, smooth);
            float cx = whole.centerX(), cy = whole.centerY();
            c.drawBitmap(card, Math.round(cx - card.getWidth() / 2f), Math.round(cy - card.getHeight() / 2f), null);
            float x = type.rtl ? whole.right - type.margin - big.measureText(title) : whole.left + type.margin;
            c.drawText(title, x, cy - (big.ascent() + big.descent()) / 2f, big);
        }

        @Override
        public int getIntrinsicWidth() {
            return width;
        }

        @Override
        public int getIntrinsicHeight() {
            return height;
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
}
