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
 * The focused app on Home, between the clock and the dock: its name in large letters in line with the clock and, across
 * from it, its banner on a card that ends where the dock does. The colour around them is the screen's own (LightField).
 */
final class Band {
    /** The card with its shadow, which takes shadow pixels on each side. */
    private final Bitmap card;
    private final int shadow;
    private final String name;
    final int width, height;

    Band(Bitmap card, int shadow, String name, int width, int height) {
        this.card = card;
        this.shadow = shadow;
        this.name = name == null ? "" : name;
        this.width = width;
        this.height = height;
    }

    int kilobytes() {
        return card.getWidth() * card.getHeight() * 4 / 1024 + 1;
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

    /** Where the card itself (without its shadow) stands in the band. */
    RectF face(Type type) {
        float w = card.getWidth() - 2 * shadow, h = card.getHeight() - 2 * shadow, top = (height - h) / 2f - 5 * type.density;
        float left = type.rtl ? type.margin : width - type.margin - w;
        return new RectF(left, top, left + w, top + h);
    }

    /** A drawable of this band for one view. */
    Picture drawable(Type type) {
        return new Picture(type);
    }

    final class Picture extends Drawable {
        private final Type type;
        private final String title;
        private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF face;
        private final Paint cardPaint = new Paint();
        private float shift;

        /** How much of the card shows, 0 to 1. */
        void card(float alpha) {
            cardPaint.setAlpha(Math.round(255 * alpha));
            invalidateSelf();
        }

        /** How much of the name shows, and how far it is from its place, in pixels. */
        void name(float alpha, float shift) {
            big.setAlpha(Math.round(255 * alpha));
            this.shift = shift;
            invalidateSelf();
        }

        float nameAlpha() {
            return big.getAlpha() / 255f;
        }


        Picture(Type type) {
            this.type = type;
            face = face(type);
            float room = face.width() > 0 ? width - 2 * type.margin - face.width() - 40 * type.density : width;
            big.setTypeface(type.face);
            big.setColor(type.ink);
            big.setTextSize(62 * type.density);
            big.setLetterSpacing(-0.025f);
            float w = big.measureText(name);
            if (w > room) big.setTextSize(big.getTextSize() * Math.max(0.6f, room / w));
            title = android.text.TextUtils.ellipsize(name, big, room, android.text.TextUtils.TruncateAt.END).toString();
        }

        @Override
        public void draw(Canvas c) {
            float x0 = getBounds().left, y0 = getBounds().top;
            c.drawBitmap(card, Math.round(x0 + face.left - shadow), Math.round(y0 + face.top - shadow), cardPaint);
            float x = type.rtl ? x0 + width - type.margin - big.measureText(title) : x0 + type.margin;
            if (big.getAlpha() > 0) c.drawText(title, x + shift, y0 + face.centerY() - (big.ascent() + big.descent()) / 2f, big);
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
