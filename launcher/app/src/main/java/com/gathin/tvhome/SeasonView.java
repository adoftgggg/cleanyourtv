package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LightingColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.Random;

/**
 * The season behind Home, over the tiles and beside the clock: a picture (SeasonPictures) that never moves, and over it what does: snow, petals, leaves,
 * foil, wings, fireworks, candle flames, and the picture's own bulbs, which twinkle where they are. This view is the moving part. It covers only the
 * screen over the tiles, where the picture ends too, so a step redraws no more than that; what falls was turned once round in 3D beforehand
 * (launcher/seasons/sprites.py), every place comes from the clock alone, and nothing is allocated while it runs. Some thirty steps a second, and none
 * once nobody has touched the remote for ten minutes: the pieces fade out, the picture and its flames stay.
 */
final class SeasonView extends View {
    /** All places are on a 960 by 540 screen; the pieces are gone before DEPTH, where the tiles begin. */
    private static final float WIDTH = 960f, DEPTH = 352f, GROUND = 344f;
    private static final long STEP_MS = 24, SLEEP_MS = 10 * 60_000L, FADE_MS = 1_800;
    private static final double TAU = 2 * Math.PI;

    /** The picture and the strips last shown, kept for the next Home: a rebuild has them at once. */
    private static SeasonPictures madeOf;
    private static Bitmap made, madeStrip, madeWings, madeFire;

    /** A strip is FRAMES tiles wide, one row for each kind, then the same rows again out of focus, for what passes close to the eye. */
    private static final int FRAMES = 16, TILE = 64, FLAME_W = 48, FLAME_H = 96;

    private final SeasonPictures of;
    private final boolean rtl;
    private final float unit;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect tile = new Rect();
    private final Bitmap glow = dot(), star = star();
    private Bitmap strip, wings, fire;
    private int count, rows, firstRow;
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
            if (madeOf == of && made != null) {
                photo.setImageBitmap(made);
                strip = madeStrip;
                wings = madeWings;
                fire = madeFire;
                return;
            }
        }
        photo.setAlpha(0f);
        new Thread(() -> {
            Bitmap picture = decode(of.picture);
            if (picture == null) return;   // Home on its plain background
            Bitmap falls = decode(of.strip), flies = decode(of.wings), burns = of.flames.length == 0 ? null : decode(R.drawable.season_flame);
            synchronized (SeasonView.class) {
                madeOf = of;
                made = picture;
                madeStrip = falls;
                madeWings = flies;
                madeFire = burns;
            }
            photo.post(() -> {
                strip = falls;
                wings = flies;
                fire = burns;
                photo.setImageBitmap(picture);
                photo.animate().alpha(1f).setDuration(700).start();
                invalidate();
            });
        }, "season-photo").start();
    }

    private Bitmap decode(int id) {
        if (id == 0) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        o.inPreferredConfig = Bitmap.Config.HARDWARE;
        try {
            return BitmapFactory.decodeResource(getResources(), id, o);
        } catch (OutOfMemoryError tight) {
            return null;
        }
    }

    /** While the tiles are reordered they stand all over the screen, dimmed: nothing may show through them. */
    void aside(boolean away, boolean fade) {
        for (View v : new View[]{photo, this}) {
            v.animate().cancel();
            if (!away) v.setVisibility(VISIBLE);
            if (fade) v.animate().alpha(away ? 0f : 1f).setDuration(180).withEndAction(away ? () -> v.setVisibility(INVISIBLE) : null).start();
            else {
                v.setAlpha(away ? 0f : 1f);
                if (away) v.setVisibility(INVISIBLE);
            }
        }
    }

    /** Another app needs the memory. */
    static synchronized void forget() {
        made = madeStrip = madeWings = madeFire = null;
        madeOf = null;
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
        rows = 1;
        switch (of.moves) {
            case "snow":
                n = 84;
                rows = 3;
                small = 1.8f;
                large = 14f;
                slow = 14f;
                fast = 52f;
                faint = 0.9f;
                strong = 0.55f;
                break;
            case "leaves":
                n = 18;
                rows = 4;
                small = 7f;
                large = 17f;
                slow = 18f;
                fast = 40f;
                faint = 0.95f;
                break;
            case "petals":
            case "roses":
                n = 22;
                rows = 3;
                small = 5f;
                large = 14f;
                slow = 13f;
                fast = 30f;
                faint = 0.95f;
                strong = 0.9f;
                break;
            case "confetti":
            case "tricolour":
            case "gold":
                n = of.moves.equals("confetti") ? 40 : 30;
                rows = of.moves.equals("confetti") ? 6 : 3;
                firstRow = of.moves.equals("tricolour") ? 1 : 0;
                small = 3.6f;
                large = 11f;
                slow = 20f;
                fast = 46f;
                faint = 0.95f;
                strong = 0.9f;
                break;
            case "motes":
                n = 30;
                small = 1.4f;
                large = 6f;
                slow = 3f;
                fast = 8f;
                strong = 0.4f;      // the near ones are out of focus: large and pale
                colors = of.day ? new int[] {0xFFE3B34A, 0xFFEFCB78} : new int[] {0xFFFFF4CF, 0xFFFFE0A0};
                break;
            case "fireflies":
                n = 22;
                small = 1.3f;
                large = 3.2f;
                colors = new int[] {0xFFE6FF8A, 0xFFFFF0A0};
                break;
            case "glints":
                n = 46;
                small = 2.2f;
                large = 6f;
                colors = of.day ? new int[] {0xFFFFFFFF} : new int[] {0xFFFFC98A, 0xFFFFE2B8};
                break;
            default:
                break;
        }
        // A strip is lit like noon: at night its pieces are dimmed, and by day snow takes the blue of its shade to show on a pale sky.
        if (of.moves.equals("snow")) p.setColorFilter(of.day ? new LightingColorFilter(0xFF9DB6D6, 0) : null);
        else if (!of.day && of.strip != 0) p.setColorFilter(new LightingColorFilter(0xFFC4BCC4, 0));
        dim = p.getColorFilter();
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
        if (of.moves.equals("fireworks")) spark(r);
    }

    private android.graphics.ColorFilter dim;

    @Override
    protected void onDraw(Canvas c) {
        c.scale(unit, unit);
        if (rtl) c.scale(-1f, 1f, WIDTH / 2f, 0f);
        float s = time / 1000f;
        p.setColorFilter(null);
        burn(c, s);
        if (level <= 0f) return;
        twinkle(c, s);
        flicker(c, s);
        p.setColorFilter(dim);
        switch (of.moves) {
            case "snow":
                fall(c, s, 9f, 0.35f);
                break;
            case "leaves":
                fall(c, s, -22f, 0.42f);
                break;
            case "petals":
            case "roses":
                fall(c, s, -15f, 0.34f);
                break;
            case "confetti":
            case "tricolour":
            case "gold":
                fall(c, s, 3f, 0.95f);
                break;
            case "motes":
                motes(c, s);
                break;
            case "fireflies":
                fireflies(c, s);
                break;
            case "glints":
                glints(c, s);
                break;
            case "fireworks":
                fireworks(c, s);
                break;
            default:
                break;
        }
        p.setColorFilter(null);
        if (wings == null) return;
        if (of.wings == R.drawable.season_strip_bat) bats(c, s);
        else butterflies(c, s);
    }

    private void sprite(Canvas c, Bitmap b, float x, float y, float w, float h, int color, float alpha) {
        int a = Math.round(255 * alpha * level);
        if (a <= 2) return;
        p.setColor(color);
        p.setAlpha(Math.min(255, a));
        box.set(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f);
        c.drawBitmap(b, null, box, p);
    }

    /** One picture of a strip; turn counts whole turns. */
    private void frame(Canvas c, Bitmap b, int row, float turn, float x, float y, float w, float alpha) {
        int a = Math.round(255 * alpha * level);
        if (a <= 2) return;
        int f = (int) ((turn - (float) Math.floor(turn)) * FRAMES) % FRAMES;
        tile.set(f * TILE, row * TILE, (f + 1) * TILE, (row + 1) * TILE);
        box.set(x - w / 2f, y - w / 2f, x + w / 2f, y + w / 2f);
        p.setAlpha(Math.min(255, a));
        c.drawBitmap(b, tile, box, p);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    /** 0 at both ends of the way, 1 along most of it. */
    private static float ends(float t) {
        return Math.min(1f, Math.min(t, 1f - t) * 7f);
    }

    /** Quieter behind the clock and its lines. */
    private static float besideClock(float x) {
        return x < 380f ? 0.35f : x > 500f ? 1f : 0.35f + 0.65f * (x - 380f) / 120f;
    }

    /** What falls turns as it goes, swings, and is carried by a wind that rises and drops. */
    private void fall(Canvas c, float s, float wind, float turns) {
        if (strip == null) return;
        float around = WIDTH + 80f, gust = 26f * sin(s * 0.17) + 11f * sin(s * 0.41 + 1);
        boolean snow = of.moves.equals("snow");
        int kinds = strip.getHeight() / TILE / 2;
        for (int i = 0; i < count; i++) {
            float way = at[i] + s * pace[i] / GROUND, times = (float) Math.floor(way), t = way - times, swing = sin(s * (0.55 + 0.5 * sway[i]) + sway[i] * TAU);
            // Another place on each fall, so no path is drawn twice in a row.
            float x = side[i] * around + times * 211f + wind * t * GROUND / pace[i] + gust * (0.4f + size[i] * 0.05f) + (6f + size[i]) * swing;
            x = (x % around + around) % around - 40f;
            float y = -12f + t * (GROUND + 12f) + 0.25f * size[i] * Math.abs(swing), alpha = ends(t) * show[i] * besideClock(x);
            if (snow && size[i] < 4.2f) {
                sprite(c, glow, x, y, size[i] * 2.2f, size[i] * 2.2f, 0xFFFFFFFF, alpha);
                continue;
            }
            int row = firstRow + i % rows;
            boolean near = size[i] > (snow ? 9f : of.strip == R.drawable.season_strip_leaves ? 14.5f : 12f) || size[i] > 9.6f && turns > 0.9f;
            frame(c, strip, near ? row + kinds : row, sway[i] + s * turns * (0.6f + 0.7f * sway[i]) * (i % 2 == 0 ? 1f : -1f), x, y, size[i] * 2f, near ? alpha * 0.8f : alpha);
        }
    }

    /** The picture's own lamps and the light caught in its gold: each flares now and then, at its own pace. */
    private void twinkle(Canvas c, float s) {
        int[] l = of.lights;
        for (int i = 0; i < l.length; i += 3) {
            float own = (i * 0.2061f) % 1f, wave = sin(s * (0.7f + 1.1f * own) + i * 1.7f);
            if (wave <= 0f) continue;
            float flare = wave * wave * wave, r = 4f + 5f * wave;
            sprite(c, glow, l[i], l[i + 1], r * 2f, r * 2f, 0xFF000000 | l[i + 2], wave * wave * 0.7f);
            if (i % 2 == 0) sprite(c, star, l[i], l[i + 1], 9f + 21f * flare, 9f + 21f * flare, 0xFFFFFFFF, flare * 0.95f);
        }
    }

    /** A flame's unsteady light on what stands around it: waves that never fall in step. */
    private void flicker(Canvas c, float s) {
        int[] g = of.glow;
        for (int i = 0; i < g.length; i += 4) {
            float w = (of.day ? 0.4f : 1f) * (0.20f + 0.07f * sin(s * 5.3 + i) + 0.05f * sin(s * 8.9 + i * 1.7) + 0.03f * sin(s * 13.7 + i));
            sprite(c, glow, g[i], g[i + 1], g[i + 2] * 2f, g[i + 2] * 2f, 0xFF000000 | g[i + 3], w);
        }
    }

    /** The candles' own fire, in tenths of a dp: foot x, foot y, height. It never goes out: when the scene sleeps, it stands still. */
    private void burn(Canvas c, float s) {
        int[] g = of.flames;
        if (fire == null) return;
        for (int i = 0; i < g.length; i += 3) {
            float x = g[i] / 10f, y = g[i + 1] / 10f, h = g[i + 2] / 10f, turn = s * 0.92f + i * 0.217f;
            float beat = 0.5f + 0.5f * sin(s * 6.1 + i * 2.1);
            p.setColor(0xFFFFB45A);
            p.setAlpha(of.day ? 40 : Math.round(74 + 26 * beat));
            float r = h * (of.day ? 1.5f : 3.1f);
            box.set(x - r, y - h * 0.5f - r, x + r, y - h * 0.5f + r);
            c.drawBitmap(glow, null, box, p);
            int f = (int) ((turn - (float) Math.floor(turn)) * FRAMES) % FRAMES;
            tile.set(f * FLAME_W, 0, (f + 1) * FLAME_W, FLAME_H);
            float tall = h * 1.55f;
            box.set(x - tall / 4f, y + h * 0.14f - tall, x + tall / 4f, y + h * 0.14f);
            p.setAlpha(255);
            c.drawBitmap(fire, tile, box, p);
        }
    }

    /** Pollen and dust in the sun: they hover, and show only when the light catches them. */
    private void motes(Canvas c, float s) {
        for (int i = 0; i < count; i++) {
            float way = at[i] + s * pace[i] / GROUND, times = (float) Math.floor(way), t = way - times;
            float x = (side[i] + times * 0.37f) % 1f * WIDTH + 26f * sin(s * (0.12f + 0.16f * sway[i]) + sway[i] * TAU);
            float y = 40f + (1f - t) * (GROUND - 50f) + 8f * sin(s * 0.4f + i);
            float lit = 0.5f + 0.5f * sin(s * (0.5f + 0.5f * sway[i]) + i * 2.4f);
            sprite(c, glow, x, y, size[i] * 2f, size[i] * 2f, tint[i], ends(t) * show[i] * lit * besideClock(x));
        }
    }

    /** They wander low over the grass and light up one after the other, quickly, and go out slowly. */
    private void fireflies(Canvas c, float s) {
        for (int i = 0; i < count; i++) {
            float x = side[i] * WIDTH + 34f * sin(s * (0.21 + 0.13 * sway[i]) + i) + 13f * sin(s * 0.73 + i * 2.3);
            float y = 178f + 138f * at[i] + 15f * sin(s * (0.33 + 0.2 * sway[i]) + i * 1.9) + 6f * sin(s * 1.1 + i);
            float beat = (s * (0.17f + 0.12f * sway[i]) + sway[i] * 7f) % 1f, lit = beat < 0.12f ? beat / 0.12f : Math.max(0f, 1f - (beat - 0.12f) / 0.5f);
            if (lit <= 0f) continue;
            lit *= lit * besideClock(x);
            sprite(c, glow, x, y, size[i] * 11f, size[i] * 11f, 0xFFA8D94A, lit * 0.35f);
            sprite(c, glow, x, y, size[i] * 2.6f, size[i] * 2.6f, tint[i], lit);
        }
    }

    /** Sun on water: sparks all over the bay by day, along the sun's own path at dusk. */
    private void glints(Canvas c, float s) {
        for (int i = 0; i < count; i++) {
            float speed = 0.9f + 1.3f * sway[i], turn = s * speed + sway[i] * (float) TAU, wave = sin(turn);
            if (wave <= 0f) continue;
            int times = (int) (turn / TAU);
            float down = (at[i] + times * 0.381966f) % 1f, spread = (side[i] + times * 0.618034f) % 1f;
            down *= down;
            float x = of.day ? 395f + spread * 565f : 665f + (spread - 0.5f) * (34f + 90f * down), y = 122f + (of.day ? 112f : 118f) * down;
            float big = (0.45f + 0.75f * down) * size[i], flare = wave * wave;
            sprite(c, glow, x, y, big * 3.4f, big * 0.9f, tint[i], flare * 0.85f);
            if (i % 3 == 0) sprite(c, star, x, y, big * 4.6f * flare, big * 4.6f * flare, tint[i], flare);
        }
    }

    // ---- Wings ------------------------------------------------------------------------------------------------------

    /** Butterflies: a few beats, a short glide, from flower to flower, never in a straight line. */
    private void butterflies(Canvas c, float s) {
        for (int i = 0; i < 4; i++) {
            double a = s * (0.13 + 0.021 * i) + i * 1.7;
            float x = 690f + 230f * sin(a) + 42f * sin(s * 0.47 + i * 2) + 9f * sin(s * 1.9 + i);
            float y = 186f + 58f * sin(a * 1.63 + i) + 17f * sin(s * 0.83 + i) + 5f * sin(s * 2.7 + i * 3);
            float heading = (float) (Math.cos(a) * 26 + Math.cos(s * 0.47 + i * 2) * 14), glide = sin(s * 0.9 + i * 1.3);
            float beat = s * 3.4f + 0.55f * glide;
            c.save();
            c.rotate(heading, x, y);
            frame(c, wings, i % 3, beat, x, y - 2.5f * sin(beat * TAU), 21f + 4f * (i % 3), 1f);
            c.restore();
        }
    }

    /** Bats come out of the dark one by one, cross in front of the moon and are gone. */
    private void bats(Canvas c, float s) {
        for (int i = 0; i < 6; i++) {
            float turn = s / (9.5f + 1.7f * i) + i * 0.37f, t = turn - (float) Math.floor(turn), way = i % 2 == 0 ? t : 1f - t;
            float x = 1000f - way * 560f, near = (i * 0.37f) % 1f;
            float y = 104f + 15f * i % 47f - 62f * sin(Math.PI * t) * (0.35f + 0.4f * near) + 7f * sin(s * 2.3 + i) + 30f * near;
            c.save();
            c.rotate((i % 2 == 0 ? -1f : 1f) * 13f * (float) Math.cos(Math.PI * t) + 6f * sin(s * 1.7 + i), x, y);
            frame(c, wings, 0, s * (3.1f - 0.8f * near) + i * 0.31f, x, y, 15f + 21f * near, Math.min(1f, Math.min(t, 1f - t) * 9f));
            c.restore();
        }
    }

    // ---- Fireworks --------------------------------------------------------------------------------------------------

    private static final int SPARKS = 108, CROWN = 72, TRAIL = 4;
    private static final int[] TRICOLOUR = {0xFF4F8CFF, 0xFFF4F7FF, 0xFFFF3B4E}, FESTIVE = {0xFFFFC65A, 0xFFFF7AC0, 0xFF6FD6FF, 0xFFFFE9B8, 0xFFB08CFF, 0xFF7BE8A0};
    /** Where shells open, x and largest radius: in the free sky, never over the tower or the bottle. */
    private static final int[] OVER_PARIS = {868, 78, 556, 80, 768, 72, 470, 58, 912, 46}, OVER_THE_BAR = {880, 66, 520, 60, 908, 44, 452, 52, 850, 42};
    /** A shell is one mesh: for each spark a ribbon of TRAIL pieces that thins and fades backwards, and a round head. */
    private static final int CORNERS = (TRAIL + 1) * 2 + 4, EDGES = TRAIL * 6 + 6;
    private float[] dirX, dirY, reach, mesh, cloth;
    private int[] shade;
    private short[] order;
    private final Paint sparkle = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** Where the sparks of a shell go: evenly over a ball seen from the ground, a wide crown and a small one in its heart. */
    private void spark(Random r) {
        dirX = new float[SPARKS];
        dirY = new float[SPARKS];
        reach = new float[SPARKS];
        mesh = new float[SPARKS * CORNERS * 2];
        cloth = new float[SPARKS * CORNERS * 2];
        shade = new int[SPARKS * CORNERS];
        order = new short[SPARKS * EDGES];
        int o = 0;
        for (int i = 0; i < SPARKS; i++) {
            int v = i * CORNERS, head = v + (TRAIL + 1) * 2;
            for (int j = 0; j <= TRAIL; j++) {
                cloth[(v + j * 2) * 2] = cloth[(v + j * 2 + 1) * 2] = 16f;
                cloth[(v + j * 2 + 1) * 2 + 1] = 32f;
                if (j < TRAIL) o = quad(o, v + j * 2, v + j * 2 + 1, v + j * 2 + 2, v + j * 2 + 3);
            }
            for (int q = 0; q < 4; q++) {
                cloth[(head + q) * 2] = q < 2 ? 33f : 63f;
                cloth[(head + q) * 2 + 1] = q % 2 == 0 ? 1f : 31f;
            }
            o = quad(o, head, head + 1, head + 2, head + 3);
        }
        sparkle.setShader(new BitmapShader(fibre(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        for (int i = 0; i < SPARKS; i++) {
            boolean crown = i < CROWN;
            int k = crown ? i : i - CROWN, all = crown ? CROWN : SPARKS - CROWN;
            float z = 1f - 2f * (k + 0.5f) / all, q = (float) Math.sqrt(1f - z * z);
            double turn = k * 2.399963 + r.nextFloat() * 0.25;
            dirX[i] = q * (float) Math.cos(turn);
            dirY[i] = q * (float) Math.sin(turn);
            reach[i] = crown ? 0.86f + 0.18f * r.nextFloat() : 0.42f + 0.14f * r.nextFloat();
        }
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStyle(Paint.Style.STROKE);
    }

    private int quad(int o, int a, int b, int c, int d) {
        order[o++] = (short) a;
        order[o++] = (short) b;
        order[o++] = (short) c;
        order[o++] = (short) b;
        order[o++] = (short) d;
        order[o++] = (short) c;
        return o;
    }

    /** What a shell is woven of: on the left the soft profile of a trail, on the right a spark's bright head. */
    private static Bitmap fibre() {
        Bitmap b = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                float v = (y - 15.5f) / 15.5f, u = x < 32 ? 0f : (x - 47.5f) / 14.5f, d = (float) Math.sqrt(u * u + v * v);
                float core = Math.max(0f, 1f - d / 0.42f), halo = Math.max(0f, 1f - d);
                b.setPixel(x, y, Math.round(255 * Math.min(1f, core * 1.6f + 0.34f * halo * halo)) << 24 | 0xFFFFFF);
            }
        }
        return b;
    }

    private static float chance(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / 2147483648f;
    }

    /** How far a spark is out, 0 to 1: flung, then held by the air. */
    private static float flung(float t) {
        return t <= 0f ? 0f : 1f - (float) Math.pow(1f - t, 3.1);
    }

    /** Shells rise, burst, open, hang and rain down crackling. A shell is one mesh and one call to the GPU. */
    private void fireworks(Canvas c, float s) {
        boolean paris = of.scene.equals("july-14");
        int[] palette = paris ? TRICOLOUR : FESTIVE, where = paris ? OVER_PARIS : OVER_THE_BAR;
        for (int k = 0; k < where.length / 2; k++) {
            float every = 5.6f + 0.11f * k, turn = s / every + k * 0.4f + 0.2f * (k / 3);
            int shot = (int) Math.floor(turn), seed = shot * 7 + k * 131;
            float t = (turn - shot) * every, rise = 1.05f, radius = where[k * 2 + 1] * (0.82f + 0.18f * chance(seed + 1));
            float x = where[k * 2] + 14f * (chance(seed) - 0.5f), y = 78f + radius + 34f * chance(seed + 2);
            int first = (int) (chance(seed + 3) * palette.length), color = palette[first], heart = palette[(first + 1 + (int) (chance(seed + 4) * (palette.length - 1))) % palette.length], pale = pale(color), paleHeart = pale(heart);
            if (t < rise) {
                float u = t / rise, up = 1f - (1f - u) * (1f - u), low = 262f;
                for (int j = 0; j < 3; j++) {
                    stroke(0xFFFFDFA6, (0.18f + 0.28f * j) * (0.35f + 0.65f * u), 0.8f + 0.35f * j);
                    float from = Math.max(0f, up - 0.21f + 0.07f * j), to = Math.max(0f, up - 0.14f + 0.07f * j);
                    c.drawLine(x + 2.2f * sin(from * 11), low + (y - low) * from, x + 2.2f * sin(to * 11), low + (y - low) * to, line);
                }
                continue;
            }
            t = (t - rise) / 2.9f;
            if (t >= 1f) continue;
            float fade = t < 0.5f ? 1f : (1f - t) / 0.5f;
            fade *= fade > 0.5f ? 1f : 0.5f + fade;
            if (t < 0.10f) sprite(c, glow, x, y, radius * 2.1f, radius * 2.1f, pale, (0.10f - t) / 0.10f * 0.55f);
            sprite(c, glow, x, y + 14f * t, radius * 3.3f, radius * 3.3f, color, 0.17f * fade);
            int moment = (int) (s * 18);
            boolean dying = t > 0.46f;
            for (int j = 0; j <= TRAIL; j++) {
                float then = Math.max(0f, t - 0.052f * (1f + 0.9f * t) * (TRAIL - j)), out = radius * flung(then), drop = 30f * then * then, along = (float) j / TRAIL;
                // Its speed gives the ribbon its direction, so its width lies across it.
                float speed = radius * 3.1f * (float) Math.pow(1f - then, 2.1), pull = 60f * then, half = 0.9f + 1.5f * along;
                int outer = faded(color, fade * along * along), inner = faded(heart, fade * along * along);
                for (int i = 0; i < SPARKS; i++) {
                    float dx = dirX[i] * reach[i], dy = dirY[i] * reach[i], px = x + dx * out, py = y + dy * out + drop, vx = dx * speed, vy = dy * speed + pull;
                    float across = half / (float) Math.sqrt(vx * vx + vy * vy + 0.01f), nx = -vy * across, ny = vx * across;
                    int v = i * CORNERS + j * 2;
                    mesh[v * 2] = px + nx;
                    mesh[v * 2 + 1] = py + ny;
                    mesh[v * 2 + 2] = px - nx;
                    mesh[v * 2 + 3] = py - ny;
                    shade[v] = shade[v + 1] = i < CROWN ? outer : inner;
                    if (j < TRAIL) continue;
                    boolean flash = dying && chance(moment * 97 + i * 13 + k) < 0.2f;   // it crackles as it dies, other sparks each moment
                    float big = flash ? 5.2f : 3.3f;
                    int light = faded(flash ? 0xFFFFFFFF : i < CROWN ? pale : paleHeart, flash ? Math.min(1f, fade * 2f) : fade);
                    for (int q = 0; q < 4; q++) {
                        int h = i * CORNERS + (TRAIL + 1) * 2 + q;
                        mesh[h * 2] = px + (q < 2 ? -big : big);
                        mesh[h * 2 + 1] = py + (q % 2 == 0 ? -big : big);
                        shade[h] = light;
                    }
                }
            }
            c.drawVertices(Canvas.VertexMode.TRIANGLES, mesh.length, mesh, 0, cloth, 0, shade, 0, order, 0, order.length, sparkle);
        }
    }

    private int faded(int color, float alpha) {
        return Math.round(255 * Math.max(0f, Math.min(1f, alpha * level))) << 24 | color & 0xFFFFFF;
    }

    /** Nearly white, with a breath of the colour. */
    private static int pale(int color) {
        return 0xFF000000 | (255 + 255 + (color >> 16 & 255)) / 3 << 16 | (255 + 255 + (color >> 8 & 255)) / 3 << 8 | (255 + 255 + (color & 255)) / 3;
    }

    private void stroke(int color, float alpha, float width) {
        line.setColor(color);
        line.setAlpha(Math.round(255 * Math.max(0f, Math.min(1f, alpha * level))));
        line.setStrokeWidth(width);
    }

    // ---- Shapes only, coloured as they are drawn ----------------------------------------------------------------------

    private static Bitmap dot() {
        Bitmap b = Bitmap.createBitmap(48, 48, Bitmap.Config.ALPHA_8);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setShader(new RadialGradient(24f, 24f, 24f, new int[] {0xFFFFFFFF, 0xA6FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                new float[] {0f, 0.3f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        new Canvas(b).drawCircle(24f, 24f, 24f, q);
        return b;
    }

    /** The cross a small bright light draws in the eye: two long rays, two short ones, a core. */
    private static Bitmap star() {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(b);
        Bitmap ray = dot();
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float[][] arms = {{48f, 1.7f, 0f}, {48f, 1.7f, 90f}, {19f, 1.4f, 45f}, {19f, 1.4f, 135f}, {9f, 9f, 0f}};
        for (float[] a : arms) {
            c.save();
            c.rotate(a[2], 48f, 48f);
            c.drawBitmap(ray, null, new RectF(48f - a[0], 48f - a[1], 48f + a[0], 48f + a[1]), q);
            c.restore();
        }
        return b;
    }
}
