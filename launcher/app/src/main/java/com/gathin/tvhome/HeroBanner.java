package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.util.LruCache;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The focused app's TV banner for Home's backdrop, made off the main thread: loading another app's artwork and
 * painting its faded edges took up to 15 ms on the first focus of each app, a dropped frame on a 1 GB box. The
 * finished bitmaps are cached by size (BUDGET_KB); the app's own drawable is never kept once painted.
 *
 * <p>All methods but the worker's are called on the main thread, and results come back on it.
 */
final class HeroBanner {
    interface Listener {
        /** A banner is ready; bitmap is null when the app has no banner (an icon-only app). */
        void onBanner(String key, Bitmap bitmap);
    }

    /** About six banners at 1080p: the whole dock and a little more, never a growing pile. */
    private static final int BUDGET_KB = 8 * 1024;
    /** No banner is drawn more than this times its own pixel size: past it the upscale only shows blur. */
    private static final float MAX_UPSCALE = 2.5f;

    private final Context ctx;
    /** Hebrew (rtl_menu_bar): the banner sits on the left, so its right edge, towards the shelf's name, fades. */
    private final boolean mirrored;
    private final Handler main;
    private final Listener listener;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "hero-banner");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(BUDGET_KB) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount() / 1024;
        }
    };
    /** Apps known to ship no banner, so each is asked once. */
    private final Set<String> none = new HashSet<>();
    private final Set<String> inFlight = new HashSet<>();
    private int maxW, maxH;
    /** Bumped by clear(): a result painted before it is dropped, as its app may have new artwork. */
    private int generation;

    HeroBanner(Context ctx, Handler main, Listener listener, boolean mirrored) {
        this.ctx = ctx.getApplicationContext();
        this.mirrored = mirrored;
        this.main = main;
        this.listener = listener;
    }

    /**
     * The room the banner may fill, in pixels. A different room drops the cache, so the size is rounded to
     * 32 px and moving along the dock never repaints anything.
     */
    void setRoom(int w, int h) {
        w = Math.max(0, w / 32 * 32);
        h = Math.max(0, h / 32 * 32);
        if (w == maxW && h == maxH) return;
        maxW = w;
        maxH = h;
        clear();
    }

    /**
     * Reports the app's banner to the listener: at once when it is ready (or known to be missing), else once the
     * worker has made it. The listener shows it only if that app still has focus, so this also serves as a prefetch.
     */
    void request(String key, ComponentName component) {
        if (key == null || component == null || maxW <= 0 || maxH <= 0) return;
        Bitmap ready = cache.get(key);
        if (ready != null || none.contains(key)) {
            listener.onBanner(key, ready);
            return;
        }
        if (!inFlight.add(key)) return;   // already being made; its result reports it
        final int w = maxW, h = maxH, gen = generation;
        try {
            worker.execute(() -> {
                Bitmap bmp = paint(component, w, h);
                main.post(() -> {
                    if (gen != generation) return;
                    inFlight.remove(key);
                    if (bmp != null) cache.put(key, bmp);
                    else none.add(key);
                    listener.onBanner(key, bmp);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            inFlight.remove(key);   // shut down: Home is going away
        }
    }

    /** Drops every banner: apps changed, or memory is short. */
    void clear() {
        generation++;
        cache.evictAll();
        none.clear();
        inFlight.clear();
    }

    void shutdown() {
        clear();
        worker.shutdownNow();
    }

    // ---- worker thread ---------------------------------------------------------------------------

    /** The app's sharpest banner, fitted 16:9 into the room, its left, top and bottom edges faded out. */
    private Bitmap paint(ComponentName component, int roomW, int roomH) {
        Drawable d = load(component);
        if (d == null) return null;
        int nativeW = d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null
                ? ((BitmapDrawable) d).getBitmap().getWidth() : d.getIntrinsicWidth();
        int[] size = fit(roomW, roomH, nativeW);
        if (size == null) return null;
        int w = size[0], h = size[1];
        if (d instanceof BitmapDrawable) ((BitmapDrawable) d).setFilterBitmap(true);
        Bitmap out;
        try {
            out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            return null;
        }
        Canvas c = new Canvas(out);
        d.setBounds(0, 0, w, h);
        d.draw(c);
        Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        // A long fade on the side that faces the shelf's name, so a light banner never reads as a grey slab.
        mask.setShader(mirrored
                ? new LinearGradient(w, 0, w * 0.6f, 0, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP)
                : new LinearGradient(0, 0, w * 0.4f, 0, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, mask);
        mask.setShader(new LinearGradient(0, 0, 0, h, new int[] {0x00000000, 0xFF000000, 0xFF000000, 0x00000000},
                new float[] {0f, 0.35f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, mask);
        out.prepareToDraw();   // starts the GPU upload now, not on the frame that first shows it
        return out;
    }

    /**
     * The banner's size in pixels, {width, height}: the largest 16:9 box inside the room, never wider than MAX_UPSCALE
     * times the artwork (nativeW 0 or less: size unknown, no cap). Null when the room has no space.
     */
    static int[] fit(int roomW, int roomH, int nativeW) {
        int w = Math.min(roomW, Math.round(roomH * 16 / 9f));
        if (nativeW > 0) w = Math.min(w, Math.round(nativeW * MAX_UPSCALE));
        int h = Math.round(w * 9 / 16f);
        return w > 0 && h > 0 ? new int[] {w, h} : null;
    }

    /** The banner as the app ships it for the densest screens; null when it has none. */
    private Drawable load(ComponentName component) {
        PackageManager pm = ctx.getPackageManager();
        try {
            ActivityInfo info = pm.getActivityInfo(component, 0);
            int id = info.banner != 0 ? info.banner : info.applicationInfo.banner;
            if (id == 0) return null;
            Resources res = pm.getResourcesForApplication(info.applicationInfo);
            return res.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;   // the app went away, or its resources are broken: no banner, never a crash
        }
    }
}
