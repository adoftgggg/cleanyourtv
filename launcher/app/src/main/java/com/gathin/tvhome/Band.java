package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;

/**
 * The focused app on Home, between the clock and the dock: its name in large letters in line with the clock and, across
 * from it, its banner on a card that ends where the dock does. The colour around them is the screen's own (LightField).
 */
final class Band {
    /** What every app's card shares, so it can stay still while the artwork in it changes: its shadow, corners and edge. */
    static final class Plate {
        /** The empty card with its shadow, which takes pad pixels on each side. */
        final Bitmap shadow;
        final int pad, width, height, rim;
        final float radius;

        Plate(Bitmap shadow, int pad, int width, int height, float radius, int rim) {
            this.shadow = shadow;
            this.pad = pad;
            this.width = width;
            this.height = height;
            this.radius = radius;
            this.rim = rim;
        }
    }

    private final Plate plate;
    /** The artwork, as large as the card and with square corners: the card rounds them. */
    private final Bitmap art;
    /** The logo alone (LogoLight), at half the card's size; null when it cannot be told apart. */
    final LogoLight.Logo<Bitmap> logo;
    private final String name;
    final int width, height;

    Band(Plate plate, Bitmap art, LogoLight.Logo<Bitmap> logo, String name, int width, int height) {
        this.plate = plate;
        this.art = art;
        this.logo = logo;
        this.name = name == null ? "" : name;
        this.width = width;
        this.height = height;
    }

    int kilobytes() {
        int masks = logo == null ? 0 : (logo.strokes == null ? 0 : 1) + (logo.whites == null ? 0 : 1);   // a quarter each
        return art.getWidth() * art.getHeight() * (4 + masks) / 1024 + 1;
    }

    /** How long one app takes to give way to the next, in milliseconds, and how far the old artwork moves meanwhile. */
    static final int CHANGE_MS = 520;
    private static final float DEPTH = 0.32f;
    private static final android.view.animation.Interpolator PUSH =
            new android.view.animation.PathInterpolator(0.3f, 0.3f, 0.2f, 1f);

    /** Where ms lies between two moments, 0 to 1. */
    static float span(float ms, float start, float end) {
        return Math.max(0f, Math.min(1f, (ms - start) / (end - start)));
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
        float w = plate.width, h = plate.height, top = (height - h) / 2f - 5 * type.density;
        float left = type.rtl ? type.margin : width - type.margin - w;
        left = Math.round(left);
        top = Math.round(top);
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
        private final Paint plain = new Paint(), artPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final BitmapShader artShader = new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        private final Matrix matrix = new Matrix();
        private final RectF at = new RectF();
        /** The app this one takes over from, until the change is done. */
        private Picture last;
        private int wayX, wayY;
        private float lastName;
        private float cardAlpha = 1f, pushed = 1f, nameIn = 1f, nameSlide = 1f, lastNameOut = 1f;

        /** Takes over from the band on screen (null for none), moving the way given: -1, 0 or 1 across and down. */
        void replace(Picture before, int x, int y) {
            last = before;
            lastName = before == null ? 0f : before.nameIn;
            wayX = x;
            wayY = x == 0 ? y : 0;
            if (wayX == 0 && wayY == 0) wayX = 1;
            step(0f);
        }

        /**
         * The change after ms milliseconds, over CHANGE_MS. The card and its shadow never move: inside it the new
         * artwork pushes the old one out, which gives way more slowly, as if it lay deeper. The old name is gone before
         * the new one arrives.
         */
        void step(float ms) {
            cardAlpha = last == null ? span(ms, 0, 260) : 1f;
            pushed = last == null ? 1f : PUSH.getInterpolation(span(ms, 0, 460));
            lastNameOut = span(ms, 0, 110);
            nameIn = span(ms, 100, 320);
            nameSlide = PUSH.getInterpolation(span(ms, 100, CHANGE_MS));
            if (ms >= CHANGE_MS) last = null;
            invalidateSelf();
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
            at.set(face);
            at.offset(getBounds().left, getBounds().top);
            plain.setAlpha(Math.round(255 * cardAlpha));
            c.drawBitmap(plate.shadow, at.left - plate.pad, at.top - plate.pad, plain);
            if (last != null && pushed < 1f) {
                float dx = wayX * at.width() * (1f - pushed), dy = wayY * at.height() * (1f - pushed);
                // The old artwork, in the part of the card the new one has not reached yet.
                float l = at.left, t = at.top, r = at.right, b = at.bottom;
                if (wayX > 0) r = at.left + dx; else if (wayX < 0) l = at.right + dx;
                if (wayY > 0) b = at.top + dy; else if (wayY < 0) t = at.bottom + dy;
                c.save();
                c.clipRect(Math.round(l), Math.round(t), Math.round(r), Math.round(b));
                last.art(c, at, -wayX * at.width() * DEPTH * pushed, -wayY * at.height() * DEPTH * pushed, 1f);
                shade(c, wayX > 0 ? r : wayX < 0 ? l : wayY > 0 ? b : t);
                c.restore();
                c.save();
                c.clipRect(Math.round(at.left + Math.max(0, dx)), Math.round(at.top + Math.max(0, dy)),
                        Math.round(at.right + Math.min(0, dx)), Math.round(at.bottom + Math.min(0, dy)));
                art(c, at, dx, dy, 1f);
                c.restore();
            } else {
                art(c, at, 0f, 0f, cardAlpha);
            }
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(1.5f);
            rim.setColor(plate.rim);
            rim.setAlpha(Math.round((plate.rim >>> 24) * cardAlpha));
            c.drawRoundRect(at, plate.radius, plate.radius, rim);

            float y = at.centerY();
            if (last != null && lastNameOut < 1f) {
                last.words(c, y, lastName * (1f - lastNameOut), -wayX * 14 * type.density * lastNameOut,
                        -wayY * 10 * type.density * lastNameOut);
            }
            words(c, y, nameIn, wayX * 44 * type.density * (1f - nameSlide), wayY * 26 * type.density * (1f - nameSlide));
        }

        /** This app's artwork moved by dx, dy, seen through the card's round corners. */
        private void art(Canvas c, RectF card, float dx, float dy, float alpha) {
            matrix.setTranslate(card.left + dx, card.top + dy);
            artShader.setLocalMatrix(matrix);
            artPaint.setShader(artShader);
            artPaint.setAlpha(Math.round(255 * alpha));
            c.drawRoundRect(card, plate.radius, plate.radius, artPaint);
        }

        /** The new artwork's soft shadow on the old one, along the line where they meet. */
        private void shade(Canvas c, float line) {
            float reach = 34 * type.density;
            float x = wayX * reach, y = wayY * reach;
            edge.setShader(wayX != 0 ? new LinearGradient(line, 0, line - x, 0, 0x59000000, 0, Shader.TileMode.CLAMP)
                    : new LinearGradient(0, line, 0, line - y, 0x59000000, 0, Shader.TileMode.CLAMP));
            c.drawRoundRect(at, plate.radius, plate.radius, edge);
        }

        private void words(Canvas c, float centerY, float alpha, float dx, float dy) {
            if (alpha <= 0f) return;
            big.setAlpha(Math.round(255 * alpha));
            float x = type.rtl ? getBounds().left + width - type.margin - big.measureText(title) : getBounds().left + type.margin;
            c.drawText(title, x + dx, centerY + dy - (big.ascent() + big.descent()) / 2f, big);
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
