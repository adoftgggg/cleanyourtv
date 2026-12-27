package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.Random;

/**
 * The season behind Home, over the tiles and beside the clock: a photo (SeasonPictures) that never moves, and over it what does, snow, leaves, petals, sparks, and
 * the photo's own bulbs and windows, which twinkle where they are. This view is the moving part. It covers only the screen
 * over the tiles, where the photo ends too, so a step redraws no more than that; every piece is the same small sprite placed by the clock alone, and
 * nothing is allocated while it runs. Some thirty steps a second, and none once nobody has touched the remote for ten
 * minutes: the pieces fade out and the photo stays.
 */
final class SeasonView extends View {
    /** All places are on a 960 by 540 screen; the pieces are gone before DEPTH, where the tiles begin. */
    private static final float WIDTH = 960f, DEPTH = 352f, GROUND = 344f;
    private static final long STEP_MS = 24, SLEEP_MS = 10 * 60_000L, FADE_MS = 1_800;
    private static final double TAU = 2 * Math.PI;

    /** The photo last shown, kept for the next Home: a rebuild has it at once. */
    private static int madeOf;
    private static Bitmap made;

    private final SeasonPictures of;
    private final boolean rtl;
    private final float unit;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Bitmap glow = dot();
    private Bitmap piece = glow;
    private int count;
    private float[] at, pace, side, size, sway, show;
    private int[] tint;
    private final ImageView photo;

    private boolean running;
    private long touched, last;
    /** The scene's own time, which stands still while it sleeps, and how much of the pieces shows, 0 to 1. */
    private long time = 20_000;
    private float level;

    /** Puts the scene behind Home's texts and tiles, right over the view under. */
    static SeasonView add(FrameLayout root, View under, SeasonPictures of, boolean rtl) {
        Context ctx = root.getContext();
        ImageView photo = new ImageView(ctx);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        photo.forceHasOverlappingRendering(false);
        if (rtl) photo.setScaleX(-1f);   // its subject is on the side away from the clock
        float unit = ctx.getResources().getDisplayMetrics().widthPixels / WIDTH;
        SeasonView moving = new SeasonView(ctx, photo, of, rtl, unit);
        int index = root.indexOfChild(under) + 1;
        root.addView(photo, index, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(DEPTH * unit)));
        root.addView(moving, index + 1, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(DEPTH * unit)));
        moving.load();
        return moving;
    }

    private SeasonView(Context ctx, ImageView photo, SeasonPictures of, boolean rtl, float unit) {
        super(ctx);
        this.photo = photo;
        this.of = of;
        this.rtl = rtl;
        this.unit = unit;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        forceHasOverlappingRendering(false);
        cast();
    }

    /** Decoded beside the main thread and straight into the GPU's memory, then faded in; at once if it is still here. */
    private void load() {
        synchronized (SeasonView.class) {
            if (madeOf == of.picture && made != null) {
                photo.setImageBitmap(made);
                return;
            }
        }
        photo.setAlpha(0f);
        new Thread(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = Bitmap.Config.HARDWARE;
            Bitmap b;
            try {
                b = BitmapFactory.decodeResource(getResources(), of.picture, o);
            } catch (OutOfMemoryError tight) {
                b = null;
            }
            if (b == null) return;   // Home on its plain background
            synchronized (SeasonView.class) {
                madeOf = of.picture;
                made = b;
            }
            Bitmap ready = b;
            photo.post(() -> {
                photo.setImageBitmap(ready);
                photo.animate().alpha(1f).setDuration(700).start();
            });
        }, "season-photo").start();
    }

    /** Another app needs the memory. */
    static synchronized void forget() {
        made = null;
        madeOf = 0;
    }

    // ---- When it runs -----------------------------------------------------------------------------------------------

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            long now = SystemClock.uptimeMillis(), dt = Math.min(100, now - last);
            last = now;
            boolean awake = now - touched < SLEEP_MS;
            level = Math.max(0f, Math.min(1f, level + (awake ? dt : -dt) / (float) FADE_MS));
            time += dt;
            invalidate();
            if (awake || level > 0f) postOnAnimationDelayed(this, STEP_MS);
            else running = false;
        }
    };

    /** Home is on screen, or somebody pressed a key. */
    void wake() {
        touched = SystemClock.uptimeMillis();
        if (running) return;
        running = true;
        last = touched;
        postOnAnimation(step);
    }

    void rest() {
        running = false;
        removeCallbacks(step);
    }

    /** Another scene takes over. */
    void leave() {
        rest();
        ViewGroup parent = (ViewGroup) getParent();
        if (parent == null) return;
        parent.removeView(photo);
        parent.removeView(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        rest();
    }

    // ---- The pieces -------------------------------------------------------------------------------------------------

    /** Chooses the pieces and gives each its own place, pace, sway, size, strength and colour. */
    private void cast() {
        int n = 0;
        int[] colors = {0xFFFFFFFF};
        float small = 1f, large = 2f, slow = 14f, fast = 30f, faint = 0.6f, strong = 0.95f;
        switch (of.moves) {
            case "snow":
                n = 78;
                small = 1.7f;
                large = 6.5f;
                slow = 15f;
                fast = 42f;
                faint = 0.9f;      // the near ones are out of focus: large, soft and pale
                strong = 0.4f;
                if (of.day) colors = new int[] {0xFFA9C0DA, 0xFF93AECC, 0xFFBDCFE3};   // white would not show by day
                break;
            case "leaves":
                n = 14;
                piece = leaf();
                small = 3.6f;
                large = 7.5f;
                slow = 17f;
                fast = 34f;
                colors = new int[] {0xFFC9792B, 0xFFB4481E, 0xFFD9A03C, 0xFF9C5A22};
                break;
            case "petals":
                n = 16;
                piece = petal();
                small = 2.6f;
                large = 5.4f;
                colors = new int[] {0xFFF6CBD6, 0xFFEFB0C2, 0xFFFBE6EA};
                break;
            case "roses":
                n = 14;
                piece = petal();
                small = 3.4f;
                large = 7f;
                colors = new int[] {0xFFB3203A, 0xFFD0405A, 0xFF8E1730};
                break;
            case "confetti":
                n = 34;
                piece = petal();
                small = 2f;
                large = 4f;
                slow = 20f;
                fast = 38f;
                colors = new int[] {0xFFF2C14E, 0xFFE2657F, 0xFF5FB0E8, 0xFFE9EEF5, 0xFF74C48E};
                break;
            case "motes":
                n = 26;
                small = 1.6f;
                large = 4.4f;
                slow = 3f;
                fast = 8f;
                colors = of.day ? new int[] {0xFFE3B34A, 0xFFEFCB78} : new int[] {0xFFFFF4CF, 0xFFFFE7A3};
                break;
            case "glints":
                n = 26;
                small = 1.6f;
                large = 3.4f;
                colors = new int[] {0xFFFFF8E2};
                break;
            default:
                break;
        }
        count = n;
        at = new float[n];
        pace = new float[n];
        side = new float[n];
        size = new float[n];
        sway = new float[n];
        show = new float[n];
        tint = new int[n];
        Random r = new Random(11);
        for (int i = 0; i < n; i++) {
            at[i] = (i + r.nextFloat()) / n;                                 // where on its way it starts
            side[i] = (i * 0.618034f + r.nextFloat() * 0.03f) % 1f;          // spread evenly, in no visible order
            float near = r.nextFloat();
            near *= near;                                                    // most of them are far away
            size[i] = small + (large - small) * near;
            pace[i] = slow + (fast - slow) * (0.75f * near + 0.25f * r.nextFloat());   // the near ones pass faster
            show[i] = faint + (strong - faint) * near;
            sway[i] = r.nextFloat();
            tint[i] = colors[i % colors.length];
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (level <= 0f) return;
        c.scale(unit, unit);
        if (rtl) c.scale(-1f, 1f, WIDTH / 2f, 0f);
        float s = time / 1000f;
        twinkle(c, s);
        flicker(c, s);
        switch (of.moves) {
            case "snow":
                fall(c, s, 5f, 0f);
                break;
            case "leaves":
                fall(c, s, -20f, 95f);
                break;
            case "petals":
            case "roses":
                fall(c, s, -14f, 70f);
                break;
            case "confetti":
                fall(c, s, 0f, 190f);
                break;
            case "motes":
                motes(c, s);
                break;
            case "glints":
                glints(c, s);
                break;
            default:
                break;
        }
    }

    private void sprite(Canvas c, Bitmap b, float x, float y, float w, float h, int color, float alpha) {
        int a = Math.round(255 * alpha * level);
        if (a <= 2) return;
        p.setColor(color);
        p.setAlpha(Math.min(255, a));
        box.set(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f);
        c.drawBitmap(b, null, box, p);
    }

    /** 0 at both ends of the way, 1 along most of it. */
    private static float ends(float t) {
        return Math.min(1f, Math.min(t, 1f - t) * 7f);
    }

    /** Quieter behind the clock and its lines. */
    private static float besideClock(float x) {
        return x < 380f ? 0.5f : x > 500f ? 1f : 0.5f + 0.5f * (x - 380f) / 120f;
    }

    /** Snow, or with a turn petals and leaves, carried sideways by a wind. */
    private void fall(Canvas c, float s, float wind, float turn) {
        float around = WIDTH + 80f;
        for (int i = 0; i < count; i++) {
            float way = at[i] + s * pace[i] / GROUND, times = (float) Math.floor(way), t = way - times;
            // Another place on each fall, so no path is drawn twice in a row.
            float x = side[i] * around + times * 211f + wind * t * GROUND / pace[i]
                    + 9f * (float) Math.sin(s * (0.35f + 0.4f * sway[i]) + sway[i] * TAU);
            x = (x % around + around) % around - 40f;
            float y = -8f + t * (GROUND + 8f), alpha = ends(t) * show[i] * besideClock(x);
            if (turn == 0f) {
                sprite(c, piece, x, y, size[i] * 2f, size[i] * 2f, tint[i], alpha);
                continue;
            }
            float flip = 0.3f + 0.7f * Math.abs((float) Math.sin(s * (0.7f + sway[i]) * turn / 80f + i));   // it tumbles
            c.save();
            c.rotate(sway[i] * 360f + s * turn * (0.3f + 0.6f * sway[i]) * (i % 2 == 0 ? 1f : -1f), x, y);
            sprite(c, piece, x, y, size[i] * 2.2f, size[i] * 1.5f * flip, tint[i], alpha);
            c.restore();
        }
    }

    /** The photo's own lamps: each glows up now and then, at its own pace. */
    private void twinkle(Canvas c, float s) {
        int[] l = of.lights;
        for (int i = 0; i < l.length; i += 3) {
            float own = (i * 0.2061f) % 1f, wave = (float) Math.sin(s * (0.7f + 1.1f * own) + i * 1.7f);
            if (wave <= 0f) continue;
            float r = 5f + 5f * wave;
            sprite(c, glow, l[i], l[i + 1], r * 2f, r * 2f, 0xFF000000 | l[i + 2], wave * wave * 0.85f);
        }
    }

    /** A flame's unsteady light: two waves that never fall in step. */
    private void flicker(Canvas c, float s) {
        int[] g = of.glow;
        for (int i = 0; i < g.length; i += 4) {
            float w = (of.day ? 0.4f : 1f) * (0.2f + 0.11f * (float) (Math.sin(s * 5.3 + i) * 0.6 + Math.sin(s * 8.9 + i * 1.7) * 0.4));
            sprite(c, glow, g[i], g[i + 1], g[i + 2] * 2f, g[i + 2] * 2f, 0xFF000000 | g[i + 3], w);
        }
    }

    /** Pollen and dust in the sun: they hover, and show only when the light catches them. */
    private void motes(Canvas c, float s) {
        for (int i = 0; i < count; i++) {
            float way = at[i] + s * pace[i] / GROUND, times = (float) Math.floor(way), t = way - times;
            float x = (side[i] + times * 0.37f) % 1f * WIDTH + 26f * (float) Math.sin(s * (0.12f + 0.16f * sway[i]) + sway[i] * TAU);
            float y = 40f + (1f - t) * (GROUND - 50f) + 8f * (float) Math.sin(s * 0.4f + i);
            float lit = 0.5f + 0.5f * (float) Math.sin(s * (0.5f + 0.5f * sway[i]) + i * 2.4f);
            sprite(c, glow, x, y, size[i] * 2f, size[i] * 2f, tint[i], ends(t) * show[i] * lit * besideClock(x));
        }
    }

    /** Sun on water: short sparks where the summer photo has its sea. */
    private void glints(Canvas c, float s) {
        for (int i = 0; i < count; i++) {
            float wave = (float) Math.sin(s * (0.7f + 0.9f * sway[i]) + sway[i] * TAU);
            if (wave <= 0f) continue;
            float down = at[i], x = 955f - side[i] * (60f + 50f * down);
            sprite(c, glow, x, 189f + down * 24f, size[i] * 5f, size[i] * 1.6f, tint[i], wave * wave * 0.8f);
        }
    }

    // ---- Sprites: shapes only, coloured as they are drawn -------------------------------------------------------------

    private static Bitmap shape(int w, int h) {
        return Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
    }

    private static Bitmap dot() {
        Bitmap b = shape(48, 48);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setShader(new RadialGradient(24f, 24f, 24f, new int[] {0xFFFFFFFF, 0xA6FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                new float[] {0f, 0.3f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        new Canvas(b).drawCircle(24f, 24f, 24f, q);
        return b;
    }

    private static Bitmap petal() {
        Bitmap b = shape(48, 32);
        Path o = new Path();
        o.moveTo(1f, 17f);
        o.cubicTo(10f, -4f, 38f, -3f, 47f, 12f);
        o.quadTo(43f, 16f, 46f, 21f);
        o.cubicTo(34f, 36f, 10f, 34f, 1f, 17f);
        new Canvas(b).drawPath(o, new Paint(Paint.ANTI_ALIAS_FLAG));
        return b;
    }

    /** A beech leaf: a pointed oval with its stalk, its veins let the light through. */
    private static Bitmap leaf() {
        Bitmap b = shape(64, 44);
        Canvas c = new Canvas(b);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path o = new Path();
        o.moveTo(9f, 22f);
        o.cubicTo(20f, -4f, 44f, 2f, 63f, 22f);
        o.cubicTo(44f, 42f, 20f, 48f, 9f, 22f);
        c.drawPath(o, q);
        q.setStrokeWidth(2f);
        c.drawLine(0f, 23f, 10f, 22f, q);
        q.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT));
        q.setAlpha(90);
        q.setStrokeWidth(1.6f);
        c.drawLine(10f, 22f, 60f, 22f, q);
        for (int i = 0; i < 4; i++) {
            c.drawLine(18f + i * 9f, 22f, 26f + i * 9f, 11f + i * 1.5f, q);
            c.drawLine(18f + i * 9f, 22f, 26f + i * 9f, 33f - i * 1.5f, q);
        }
        return b;
    }
}
