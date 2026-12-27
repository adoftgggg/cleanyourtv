package com.gathin.tvhome;

/**
 * Finds an app's logo in its banner, so the light can run over the letters and drawings alone and leave the empty part
 * of the card still. The background is worked out from the banner's four edges, carried across it (which follows a
 * gradient as well as a flat colour); what differs from it is the logo. Pure maths, so it runs in JVM tests.
 */
final class LogoLight {
    /** How far from the background a pixel starts to count as logo, and from where it wholly does (0 to 255). */
    private static final float FAR = 22f, WHOLE = 72f;
    /** More of the banner than this is a picture, not a logo on a background; less than the other is nothing. */
    private static final float MOST = 0.62f, LEAST = 0.004f;

    private LogoLight() {
    }

    /** A logo in two parts, each null when it has none: its coloured and dark strokes, and its white ones. */
    static final class Logo<T> {
        final T strokes, whites;

        Logo(T strokes, T whites) {
            this.strokes = strokes;
            this.whites = whites;
        }
    }

    /** The logo's shape as masks, white for the strokes to brighten and black for the white ones to dim (their alpha is the shape), or null when the banner has no logo to tell apart. */
    static Logo<int[]> find(int[] px, int w, int h) {
        if (w < 8 || h < 8) return null;
        float[][] left = new float[3][h], right = new float[3][h], top = new float[3][w], bottom = new float[3][w];
        for (int y = 0; y < h; y++) {
            for (int c = 0; c < 3; c++) {
                left[c][y] = (part(px[y * w + 1], c) + part(px[y * w + 2], c) + part(px[y * w + 3], c)) / 3f;
                right[c][y] = (part(px[y * w + w - 2], c) + part(px[y * w + w - 3], c) + part(px[y * w + w - 4], c)) / 3f;
            }
        }
        for (int x = 0; x < w; x++) {
            for (int c = 0; c < 3; c++) {
                top[c][x] = (part(px[w + x], c) + part(px[2 * w + x], c) + part(px[3 * w + x], c)) / 3f;
                bottom[c][x] = (part(px[(h - 2) * w + x], c) + part(px[(h - 3) * w + x], c) + part(px[(h - 4) * w + x], c)) / 3f;
            }
        }
        int[] strokes = new int[w * h], whites = new int[w * h];
        boolean anyStroke = false, anyWhite = false;
        double covered = 0;
        for (int y = 0; y < h; y++) {
            float v = y / (float) (h - 1);
            for (int x = 0; x < w; x++) {
                float u = x / (float) (w - 1), far = 0f;
                int p = px[y * w + x], least = 255;
                for (int c = 0; c < 3; c++) {
                    float corners = (1 - v) * ((1 - u) * (top[c][0] + left[c][0]) + u * (top[c][w - 1] + right[c][0])) / 2f
                            + v * ((1 - u) * (bottom[c][0] + left[c][h - 1]) + u * (bottom[c][w - 1] + right[c][h - 1])) / 2f;
                    float ground = (1 - u) * left[c][y] + u * right[c][y] + (1 - v) * top[c][x] + v * bottom[c][x] - corners;
                    int part = part(p, c);
                    far = Math.max(far, Math.abs(part - Math.max(0f, Math.min(255f, ground))));
                    least = Math.min(least, part);
                }
                float a = smooth((far - FAR) / (WHOLE - FAR));
                if (a <= 0f) continue;
                covered += a;
                float pale = smooth((least - 130f) / 80f);
                int white = Math.round(255 * a * pale), stroke = Math.round(255 * a * (1f - pale));
                strokes[y * w + x] = stroke << 24 | 0xFFFFFF;
                whites[y * w + x] = white << 24;
                anyStroke |= stroke > 127;
                anyWhite |= white > 127;
            }
        }
        double share = covered / (w * h);
        if (share > MOST || share < LEAST) return null;
        return new Logo<>(anyStroke ? strokes : null, anyWhite ? whites : null);
    }

    private static int part(int argb, int c) {
        return (argb >> (8 * c)) & 0xFF;
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }
}
