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
