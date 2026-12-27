package com.gathin.tvhome;

import android.graphics.Bitmap;

/**
 * The light behind Home: one wide, soft ellipse centred on the app's band, so the band looks like what lights the
 * screen (it used to be a round stain off to the left, unrelated to the band). A small white mask, tinted with the app's
 * colour and stretched by the GPU; a little noise in it breaks the rings that 8-bit colour draws in a slow gradient.
 */
final class AmbientGlow {
    static final int W = 240, H = 135;
    /** The band's centre, as shares of the screen. */
    private static final float CX = 0.5f, CY = 0.42f;

    private AmbientGlow() {
    }

    /** The mask's strength (0 to 1) at a point given as shares of the screen: 1 at the band's centre, 0 far away. */
    static float strength(float x, float y) {
        float dx = (x - CX) / 0.72f, dy = (y - CY) / 0.80f;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d >= 1f) return 0f;
        float t = 1f - d;
        return t * t * (3f - 2f * t);   // smooth at the centre and at the edge: no visible border
    }

    /** @param peak the alpha at the centre, 0 to 255 */
    static Bitmap mask(int peak) {
        int[] px = new int[W * H];
        java.util.Random noise = new java.util.Random(7);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                float a = strength((x + 0.5f) / W, (y + 0.5f) / H) * peak;
                int v = a <= 0f ? 0 : Math.max(0, Math.min(255, (int) (a + noise.nextFloat())));
                px[y * W + x] = v << 24 | 0xFFFFFF;
            }
        }
        return Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888);
    }
}
