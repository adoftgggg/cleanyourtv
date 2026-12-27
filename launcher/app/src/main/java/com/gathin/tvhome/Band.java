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
    /** The logo lit up (LogoLight), at half the card's size; null when it cannot be told apart. */
    final Bitmap logo;
    private final String name;
    final int width, height;

    Band(Plate plate, Bitmap art, Bitmap logo, String name, int width, int height) {
        this.plate = plate;
        this.art = art;
        this.logo = logo;
        this.name = name == null ? "" : name;
        this.width = width;
        this.height = height;
    }

    int kilobytes() {
        return art.getWidth() * art.getHeight() * (logo == null ? 4 : 5) / 1024 + 1;   // the logo is a quarter of the art
    }

    /** How long one app takes to give way to the next, then to the end of the light on its logo, in milliseconds. */
    static final int CHANGE_MS = 520, WHOLE_MS = 1680;
    private static final int LIGHT_FROM_MS = 330;
    /** How many apps on their way out are still drawn when somebody runs along the dock. */
    private static final int CHAIN = 3;
    /** How far the old artwork moves while it is pushed out. */
    private static final float DEPTH = 0.32f;
    private static final android.view.animation.Interpolator PUSH =
            new android.view.animation.PathInterpolator(0.3f, 0.3f, 0.2f, 1f);
    private static final android.view.animation.Interpolator LIGHT =
            new android.view.animation.PathInterpolator(0.4f, 0f, 0.35f, 1f);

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
        /** Nothing was on screen before it: it fades in. */
        private boolean first;
        /** The leaving name as it was when this one took over: how much of it showed, and how far from its place. */
        private float lastName, lastNameX, lastNameY;
        private float cardAlpha = 1f, pushed = 1f, nameIn = 1f, nameSlide = 1f, lastNameOut = 1f, lightAt = 1f;
        /** Where this picture is in its own time, and where the last one was in its when this one took over. */
        private float clock = WHOLE_MS, lastClock;
        private final LogoShine shine = logo == null ? null : new LogoShine(logo, plate.height);

        /**
         * Takes over from the band on screen (null for none), moving the way given: -1, 0 or 1 across and down. That one
         * may be in the middle of its own change: it goes on with it, light and all, while it is pushed out.
         */
        void replace(Picture before, int x, int y) {
            last = before;
            first = before == null;
            if (before != null) {
                lastClock = before.clock;
                lastName = before.nameIn;
                lastNameX = before.nameX();
                lastNameY = before.nameY();
                Picture oldest = before;
                for (int i = 1; i < CHAIN && oldest != null; i++) oldest = oldest.last;
                if (oldest != null) oldest.last = null;
            }
            wayX = x;
            wayY = x == 0 ? y : 0;
            if (wayX == 0 && wayY == 0) wayX = 1;
            step(0f);
        }

        /**
         * This picture ms milliseconds after it took over, up to WHOLE_MS. The card and its shadow never move: inside
         * it the new artwork pushes the old one out, which gives way more slowly, as if it lay deeper. The old name is
         * gone before the new one arrives; then the light passes over the logo.
         */
        void step(float ms) {
            clock = ms;
            cardAlpha = first ? span(ms, 0, 260) : 1f;
            pushed = PUSH.getInterpolation(span(ms, 0, 460));
            lastNameOut = span(ms, 0, 110);
            nameIn = span(ms, 100, 320);
            nameSlide = PUSH.getInterpolation(span(ms, 100, CHANGE_MS));
            lightAt = LIGHT.getInterpolation(span(ms, LIGHT_FROM_MS, WHOLE_MS));
            if (last != null) last.step(Math.min(WHOLE_MS, lastClock + ms));
            if (ms >= CHANGE_MS) last = null;
            invalidateSelf();
        }

        private float nameX() {
            return wayX * 44 * type.density * (1f - nameSlide);
        }

        private float nameY() {
            return wayY * 26 * type.density * (1f - nameSlide);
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
            inside(c, at, 0f, 0f);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(1.5f);
            rim.setColor(plate.rim);
            rim.setAlpha(Math.round((plate.rim >>> 24) * cardAlpha));
            c.drawRoundRect(at, plate.radius, plate.radius, rim);

            float y = at.centerY();
            if (last != null && lastNameOut < 1f) {
                last.words(c, y, lastName * (1f - lastNameOut), lastNameX - wayX * 14 * type.density * lastNameOut,
                        lastNameY - wayY * 10 * type.density * lastNameOut);
            }
            words(c, y, nameIn, nameX(), nameY());
        }

        /** What the card shows: this artwork, moved by ox, oy, and what it is pushing out, itself perhaps still arriving. */
        private void inside(Canvas c, RectF card, float ox, float oy) {
            if (last == null || pushed >= 1f) {
                art(c, card, ox, oy, cardAlpha);
                if (shine != null) shine.draw(c, card, ox, oy, lightAt);
                return;
            }
            float dx = wayX * card.width() * (1f - pushed), dy = wayY * card.height() * (1f - pushed);
            float l = card.left + ox, t = card.top + oy, r = card.right + ox, b = card.bottom + oy;
            // The old artwork, in the part of the card the new one has not reached yet.
            float seam = wayX > 0 ? l + dx : wayX < 0 ? r + dx : wayY > 0 ? t + dy : b + dy;
            c.save();
            c.clipRect(Math.round(wayX < 0 ? seam : l), Math.round(wayY < 0 ? seam : t), Math.round(wayX > 0 ? seam : r),
                    Math.round(wayY > 0 ? seam : b));
            last.inside(c, card, ox - wayX * card.width() * DEPTH * pushed, oy - wayY * card.height() * DEPTH * pushed);
            shade(c, card, seam);
            c.restore();
            c.save();
            c.clipRect(Math.round(wayX > 0 ? seam : l), Math.round(wayY > 0 ? seam : t), Math.round(wayX < 0 ? seam : r),
                    Math.round(wayY < 0 ? seam : b));
            art(c, card, ox + dx, oy + dy, 1f);
            if (shine != null) shine.draw(c, card, ox + dx, oy + dy, lightAt);
            c.restore();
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
        private void shade(Canvas c, RectF card, float line) {
            float reach = 34 * type.density;
            float x = wayX * reach, y = wayY * reach;
            edge.setShader(wayX != 0 ? new LinearGradient(line, 0, line - x, 0, 0x59000000, 0, Shader.TileMode.CLAMP)
                    : new LinearGradient(0, line, 0, line - y, 0x59000000, 0, Shader.TileMode.CLAMP));
            c.drawRoundRect(card, plate.radius, plate.radius, edge);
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
