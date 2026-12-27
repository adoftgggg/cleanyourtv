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

    /**
     * The logo lit up, as a white mask (its alpha the light): the logo itself and the light it spills over its edges,
     * close and strong, then wide and faint. One rule for every app: white strokes light up fully, coloured and dark
     * ones a little less, so they can still be read. Null when the banner has no logo to tell apart.
     */
    static int[] find(int[] px, int w, int h) {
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
        float[] light = new float[w * h], most = new float[w * h];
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
                light[y * w + x] = 255 * a * (0.6f + 0.4f * pale);
                most[y * w + x] = 255 * (1f - 0.26f * a * (1f - pale));
            }
        }
        double share = covered / (w * h);
        if (share > MOST || share < LEAST) return null;
        float[] near = blur(light, w, h, Math.max(1, w / 130)), wide = blur(light, w, h, Math.max(2, w / 38));
        int[] out = new int[w * h];
        for (int i = 0; i < out.length; i++) {
            float limit = most[i] == 0f ? 255f : most[i];
            out[i] = Math.round(Math.min(limit, Math.max(near[i] * 1.8f, wide[i] * 1.6f))) << 24 | 0xFFFFFF;
        }
        return out;
    }

    /** Three box blurs, which together are as smooth as a Gaussian. */
    private static float[] blur(float[] in, int w, int h, int r) {
        float[] a = in.clone(), b = new float[in.length];
        for (int pass = 0; pass < 3; pass++) {
            box(a, b, h, w, w, 1, r);
            box(b, a, w, h, 1, w, r);
        }
        return a;
    }

    /** Averages each pixel with its r neighbours on both sides along lines of n pixels, step apart; outside is empty. */
    private static void box(float[] in, float[] out, int lines, int n, int next, int step, int r) {
        for (int l = 0; l < lines; l++) {
            int at = l * next;
            float sum = 0f;
            for (int i = 0; i < Math.min(r, n); i++) sum += in[at + i * step];
            for (int i = 0; i < n; i++) {
                if (i + r < n) sum += in[at + (i + r) * step];
                if (i - r - 1 >= 0) sum -= in[at + (i - r - 1) * step];
                out[at + i * step] = Math.max(0f, sum / (2 * r + 1));
            }
        }
    }

    private static int part(int argb, int c) {
        return (argb >> (8 * c)) & 0xFF;
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }
}
