package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/**
 * The light Home is bathed in: three pools of the focused app's colour that run into each other from one side of the
 * screen to the other and melt into the background towards the bottom, so no shape or edge shows anywhere. The pools
 * drift slowly round each other (drift), and from one app to the next only their colours change, in one continuous glide
 * that a new press can redirect at any moment. A small picture, recomputed only when something moves, stretched by the
 * GPU.
 */
final class LightField extends Drawable {
    static final int W = 112, H = 63, POOLS = 3, PLACES = 3;

    /**
     * The pools' places at three moments of their drift; between them they are mixed. For each pixel: the pools' shares
     * (they add up to 256), then the light's strength, 0 to 255.
     */
    private final short[][] weights = new short[PLACES][];
    private float phase;
    private final int[] from = new int[POOLS], to = new int[POOLS], now = new int[POOLS];
    private final int[] px = new int[W * H];
    private final Bitmap picture = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final boolean light;

    /** Worked out once for all screens (tens of thousands of exponentials), and only read after that. */
    private static final short[][][] MADE = new short[2][PLACES][];

    /** @param rtl the screen reads right to left, so its artwork, where the light is strongest, is on the left */
    LightField(boolean light, boolean rtl) {
        this.light = light;
        System.arraycopy(made(rtl), 0, weights, 0, PLACES);
    }

    /** Has them worked out beside the start of Home, which needs them for its first picture. */
    static void prepare(boolean rtl) {
        new Thread(() -> made(rtl), "light-field").start();
    }

    private static synchronized short[][] made(boolean rtl) {
        short[][] known = MADE[rtl ? 1 : 0];
        for (int i = 0; i < PLACES; i++) if (known[i] == null) known[i] = weights(rtl, i);
        return known;
    }

    static short[] weights(boolean rtl, int place) {
        // Centre and spread of each pool, as shares of the screen: behind the words, above, behind the artwork.
        float[][][] places = {
                {{-0.12f, 0.08f, 0.40f}, {0.34f, 0.55f, 0.34f}, {0.98f, 0.70f, 0.46f}},
                {{0.26f, 0.60f, 0.40f}, {0.66f, 0.00f, 0.36f}, {1.08f, 0.24f, 0.36f}},
                {{-0.02f, 0.85f, 0.44f}, {0.10f, 0.10f, 0.36f}, {0.70f, -0.08f, 0.44f}}};
        float[][] pool = places[place];
        float reach = new float[] {0.20f, 0.30f, 0.12f}[place];   // how far down the light holds its full strength
        short[] out = new short[W * H * (POOLS + 1)];
        float[] g = new float[POOLS];
        for (int y = 0; y < H; y++) {
            float v = (y + 0.5f) / H;
            float t = Math.max(0f, Math.min(1f, (v - reach) / (0.98f - reach)));
            float strength = 1f - t * t * (3f - 2f * t);
            for (int x = 0; x < W; x++) {
                float u = (x + 0.5f) / W, sum = 0f;
                if (rtl) u = 1f - u;
                for (int i = 0; i < POOLS; i++) {
                    float dx = (u - pool[i][0]) / pool[i][2], dy = (v - pool[i][1]) / (pool[i][2] * 1.3f);
                    g[i] = (float) Math.exp(-(dx * dx + dy * dy)) + 1e-4f;
                    sum += g[i];
                }
                int at = (y * W + x) * (POOLS + 1), left = 256;
                for (int i = 0; i < POOLS - 1; i++) {
                    int share = Math.round(256 * g[i] / sum);
                    out[at + i] = (short) share;
                    left -= share;
                }
                out[at + POOLS - 1] = (short) left;
                out[at + POOLS] = (short) Math.round(255 * strength);
            }
        }
        return out;
    }

    /**
     * The three pools' colours for an app: neighbouring hues, never one flat tint. Behind the words they stay deep in
     * dark and pale in light, so white or ink reads on them whatever the app; the artwork's side is the vivid one.
     */
    static int[] palette(int color, boolean light) {
        if (BandTone.neutral(color)) {
            return light ? new int[] {0xFFE6ECF6, 0xFFEFF3F9, 0xFFC6D2E4} : new int[] {0xFF242C3A, 0xFF1A202B, 0xFF3C4A60};
        }
        float[] k = BandTone.hsv(color);
        float before = (k[0] + 352f) % 360f, after = (k[0] + 4f) % 360f;
        if (light) {
            return new int[] {BandTone.rgb(before, k[1] * 0.32f, 1f), BandTone.rgb(k[0], k[1] * 0.11f, 1f),
                    BandTone.rgb(after, k[1] * 0.46f, 1f)};
        }
        float v = Math.max(0.5f, k[2]);
        return new int[] {BandTone.rgb(before, k[1] * 0.92f, v * 0.42f), BandTone.rgb(k[0], k[1] * 0.9f, v * 0.17f),
                BandTone.rgb(after, k[1] * 0.94f, v * 0.60f)};
    }

    /** Heads for this app's colours from the ones on screen; glide(1) or show() gets there. */
    void aim(int color) {
        System.arraycopy(now, 0, from, 0, POOLS);
        System.arraycopy(palette(color, light), 0, to, 0, POOLS);
    }

    /** This app's colours at once. */
    void show(int color) {
        aim(color);
        glide(1f);
    }

    void glide(float t) {
        for (int i = 0; i < POOLS; i++) now[i] = mix(from[i], to[i], t);
        paint();
    }

    /** Moves the pools on by a share of their round (1 is all of it), at rest or in the middle of a glide. */
    void drift(float share) {
        phase = (phase + share) % 1f;
        paint();
    }

    private void paint() {
        fill(px, weights, phase, now);
        picture.setPixels(px, 0, W, 0, 0, W, H);
        invalidateSelf();
    }

    static int mix(int a, int b, float t) {
        if (t >= 1f) return b;
        int out = 0xFF000000;
        for (int s = 16; s >= 0; s -= 8) {
            int p = (a >> s) & 0xFF, q = (b >> s) & 0xFF;
            out |= Math.round(p + (q - p) * t) << s;
        }
        return out;
    }

    /** The picture: each pixel its pools' mix. The rounding is dithered, which breaks the rings of a slow gradient. */
    static void fill(int[] px, short[][] weights, float phase, int[] c) {
        int r0 = (c[0] >> 16) & 0xFF, g0 = (c[0] >> 8) & 0xFF, b0 = c[0] & 0xFF;
        int r1 = (c[1] >> 16) & 0xFF, g1 = (c[1] >> 8) & 0xFF, b1 = c[1] & 0xFF;
        int r2 = (c[2] >> 16) & 0xFF, g2 = (c[2] >> 8) & 0xFF, b2 = c[2] & 0xFF;
        int[] m = moment(phase);
        int m0 = m[0], m1 = m[1], m2 = m[2];
        short[] p = weights[0], q = weights[1], s = weights[2];
        int seed = 0x2545F491;   // the same grain every time: it must not shimmer while the light moves
        for (int i = 0, w = 0; i < px.length; i++, w += POOLS + 1) {
            seed ^= seed << 13;
            seed ^= seed >>> 17;
            seed ^= seed << 5;
            int n = seed & 0xFFFF;
            int a = p[w] * m0 + q[w] * m1 + s[w] * m2, b = p[w + 1] * m0 + q[w + 1] * m1 + s[w + 1] * m2, d = 65536 - a - b;
            px[i] = (p[w + 3] * m0 + q[w + 3] * m1 + s[w + 3] * m2 + (n >> 8)) >> 8 << 24
                    | (r0 * a + r1 * b + r2 * d + n) >> 16 << 16
                    | (g0 * a + g1 * b + g2 * d + n) >> 16 << 8
                    | (b0 * a + b1 * b + b2 * d + n) >> 16;
        }
    }

    /** How much each place counts at this point of the round; they add up to 256 and change without a corner. */
    static int[] moment(float phase) {
        int[] m = new int[PLACES];
        int left = 256;
        for (int i = 0; i < PLACES - 1; i++) {
            // Squared, so each place is nearly reached in its turn; the three squares always add up to 4.5.
            double c = 1 + Math.cos(2 * Math.PI * (phase - i / (double) PLACES));
            m[i] = (int) Math.round(256 * c * c / 4.5);
            left -= m[i];
        }
        m[PLACES - 1] = Math.max(0, left);
        return m;
    }

    /** Gives a screen other than Home this light, in one colour over the background it already has. */
    static LightField behind(android.view.View screen, int color) {
        LightField field = new LightField(Appearance.light(screen.getContext()),
                screen.getResources().getBoolean(R.bool.rtl_menu_bar));
        field.show(color);
        screen.setBackground(new android.graphics.drawable.LayerDrawable(new Drawable[] {
                new android.graphics.drawable.ColorDrawable(screen.getContext().getColor(R.color.settings_background)), field}));
        return field;
    }

    private Runnable drifting;

    /** Lets such a screen's light drift as Home's does: while it is on screen, the remote rests and somebody is there. */
    void keepDrifting(android.view.View screen, boolean on) {
        if (drifting != null) screen.removeCallbacks(drifting);
        drifting = null;
        if (!on) return;
        final long asleep = android.os.SystemClock.uptimeMillis() + 10 * 60_000L;
        drifting = new Runnable() {
            @Override
            public void run() {
                if (android.os.SystemClock.uptimeMillis() > asleep) return;
                drift(96 / 18_000f);
                screen.postDelayed(this, 96);
            }
        };
        screen.postDelayed(drifting, 900);
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawBitmap(picture, null, getBounds(), smooth);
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
