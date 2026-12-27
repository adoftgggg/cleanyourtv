package com.gathin.tvhome;

/** The colours of an app's band, from its banner's pixels: pure maths, so it runs in JVM tests. */
final class BandTone {
    private BandTone() {
    }

    /** {hue 0-360, saturation 0-1, value 0-1}. */
    static float[] hsv(int c) {
        float r = ((c >> 16) & 0xFF) / 255f, g = ((c >> 8) & 0xFF) / 255f, b = (c & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = d == 0f ? 0f : max == r ? 60f * (((g - b) / d + 6f) % 6f) : max == g ? 60f * ((b - r) / d + 2f)
                : 60f * ((r - g) / d + 4f);
        return new float[] {h, max == 0f ? 0f : d / max, max};
    }

    static int rgb(float h, float s, float v) {
        s = Math.max(0f, Math.min(1f, s));
        v = Math.max(0f, Math.min(1f, v));
        float c = v * s, x = c * (1f - Math.abs((h / 60f) % 2f - 1f)), m = v - c;
        int i = (int) (h / 60f) % 6;
        float r = i == 0 || i == 5 ? c : i == 1 || i == 4 ? x : 0f;
        float g = i == 1 || i == 2 ? c : i == 0 || i == 3 ? x : 0f;
        float b = i == 3 || i == 4 ? c : i == 2 || i == 5 ? x : 0f;
        return 0xFF000000 | Math.round((r + m) * 255) << 16 | Math.round((g + m) * 255) << 8 | Math.round((b + m) * 255);
    }

    /**
     * The banner's own colour: the vivid hue that covers most of it, when it covers at least a fortieth (Netflix's red,
     * not its white); a logo in several colours gives its main one, never their muddy average. Else the average.
     */
    static int base(int[] px) {
        int bins = 12;
        long[] n = new long[bins], sr = new long[bins], sg = new long[bins], sb = new long[bins];
        long ar = 0, ag = 0, ab = 0, an = 0;
        for (int c : px) {
            if ((c >>> 24) < 200) continue;
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            ar += r; ag += g; ab += b; an++;
            float[] k = hsv(c);
            if (k[1] < 0.45f || k[2] < 0.3f) continue;
            int i = Math.round(k[0] / 30f) % bins;
            n[i]++; sr[i] += r; sg[i] += g; sb[i] += b;
        }
        if (an == 0) return 0xFF20262E;
        int best = 0;
        for (int i = 1; i < bins; i++) if (n[i] > n[best]) best = i;
        if (n[best] * 40 >= an) {
            return 0xFF000000 | (int) (sr[best] / n[best]) << 16 | (int) (sg[best] / n[best]) << 8 | (int) (sb[best] / n[best]);
        }
        return 0xFF000000 | (int) (ar / an) << 16 | (int) (ag / an) << 8 | (int) (ab / an);
    }

    /** No hue worth the name: white, black and grey banners. */
    static boolean neutral(int color) {
        return hsv(color)[1] < 0.18f;
    }

    /**
     * The band's gradient {left, middle, right}. In dark the colour is deepened, so the band glows without dazzling in a
     * dark room and the white of its card stays the brightest thing; a neutral banner gets slate, or a pale mist in light.
     */
    static int[] gradient(int color, boolean light) {
        float[] k = hsv(color);
        if (neutral(color)) {
            if (!light) return new int[] {0xFF3A4452, 0xFF2B333F, 0xFF1B2029};
            return k[2] > 0.5f ? new int[] {0xFFFFFFFF, 0xFFE9EEF5, 0xFFD3DBE7} : new int[] {0xFF667284, 0xFF4B5666, 0xFF343D4A};
        }
        if (light) {
            float v = Math.max(0.6f, k[2]);
            return new int[] {rgb(k[0], k[1] * 0.86f, v * 1.06f), rgb(k[0], k[1], v), rgb(k[0], k[1], v * 0.72f)};
        }
        float v = Math.max(0.38f, Math.min(0.68f, k[2] * 0.8f)), s = k[1] * 0.94f;
        return new int[] {rgb(k[0], s * 0.92f, v * 1.14f), rgb(k[0], s, v), rgb(k[0], s, v * 0.46f)};
    }

    /**
     * How much of the light shows at a point of the band, 0 to 1: u and v run from -1 to 1 across it. Whole in the middle
     * and gone before every side, along a rounded shape with no line the eye could follow.
     */
    static float light(float u, float v) {
        double d = Math.pow(Math.pow(Math.abs(u), 2.4) + Math.pow(Math.abs(v), 2.4), 1 / 2.4);
        float t = (float) Math.max(0, Math.min(1, (0.985 - d) / 0.72));
        return t * t * (3f - 2f * t);
    }

    /**
     * The light's pixels (ARGB, w x h): the app's gradient, warmer on one side and cooler on the other by a few degrees
     * of hue, with a brighter pool above and a deeper one below, so it lives like light and not like paint.
     */
    static int[] field(int color, boolean lightAppearance, int w, int h) {
        int[] tone = gradient(color, lightAppearance);
        float[] k = hsv(tone[1]);
        float turn = neutral(color) ? 0f : 10f;
        int left = rgb((k[0] + 360f - turn) % 360f, k[1] * 0.9f, Math.min(1f, k[2] * 1.12f));
        int right = rgb((k[0] + turn) % 360f, k[1], k[2] * (lightAppearance ? 1f : 0.7f));
        java.util.Random noise = new java.util.Random(11);
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            float v = 2f * (y + 0.5f) / h - 1f;
            for (int x = 0; x < w; x++) {
                float u = 2f * (x + 0.5f) / w - 1f, a = light(u, v);
                if (a <= 0f) continue;
                float side = Math.max(0f, Math.min(1f, 0.5f + 0.62f * u + 0.16f * v));
                float up = Math.max(0f, 1f - (float) Math.hypot((u + 0.30f) / 0.75f, (v + 0.62f) / 0.95f));
                float down = Math.max(0f, 1f - (float) Math.hypot((u - 0.38f) / 0.8f, (v - 0.70f) / 0.95f));
                float n = noise.nextFloat() - 0.5f;
                int argb = Math.max(0, Math.min(255, Math.round(a * (lightAppearance ? 232 : 255) + n))) << 24;
                for (int s = 16; s >= 0; s -= 8) {
                    int l = (left >> s) & 0xFF, m = (tone[1] >> s) & 0xFF, r = (right >> s) & 0xFF;
                    float c = side < 0.5f ? l + (m - l) * side * 2f : m + (r - m) * (side - 0.5f) * 2f;
                    c += (255 - c) * up * (lightAppearance ? 0.22f : 0.12f);
                    c *= 1f - down * (lightAppearance ? 0f : 0.28f);
                    argb |= Math.max(0, Math.min(255, Math.round(c + n))) << s;
                }
                px[y * w + x] = argb;
            }
        }
        return px;
    }

    /** The light behind Home for an app of this colour: slate for a neutral one, whose grey would only look like haze. */
    static int glow(int color, boolean light) {
        if (neutral(color)) return light ? 0xFFDCE4F0 : 0xFF3B4A63;
        if (!light) return color;
        int r = (((color >> 16) & 0xFF) + 255) / 2, g = (((color >> 8) & 0xFF) + 255) / 2, b = ((color & 0xFF) + 255) / 2;
        return 0xFF000000 | r << 16 | g << 8 | b;   // halfway to white: a wash rather than a stain
    }

    /** The focus frame's colour in light, dark enough to show on the pale background; ink for a neutral app. */
    static int frame(int color) {
        if (neutral(color)) return 0xFF1B2430;
        float[] k = hsv(color);
        return rgb(k[0], Math.max(0.6f, k[1]), Math.min(0.82f, k[2]));
    }

    /** True when white text reads better than dark ink on this colour. */
    static boolean dark(int color) {
        return 0.2126 * ((color >> 16) & 0xFF) + 0.7152 * ((color >> 8) & 0xFF) + 0.0722 * (color & 0xFF) < 165;
    }
}
