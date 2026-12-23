package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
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
 * The focused dock app's card on Home, above the dock: its own TV banner, sharp, with rounded corners, a soft shadow
 * and a thin rim, the way a poster sits on a shelf; an app without a banner gets its icon on a plain card. Made off the
 * main thread (loading another app's artwork took up to 15 ms on its first focus), cached by size (BUDGET_KB), and the
 * app's own drawable is never kept once painted. Each bitmap carries the shadow around the card: Style.pad on every side.
 *
 * <p>All methods but the worker's are called on the main thread, and results come back on it.
 */
final class HeroBanner {
    interface Listener {
        /** A card is ready; bitmap is null when the app has no artwork at all. */
        void onBanner(String key, Bitmap bitmap);
    }

    /** How the card is drawn, in pixels and colours: one per appearance (light or dark). */
    static final class Style {
        final float radius, shadowBlur, shadowDy;
        final int pad, shadowColor, fill, rim;

        Style(float radius, int pad, float shadowBlur, float shadowDy, int shadowColor, int fill, int rim) {
            this.radius = radius;
            this.pad = pad;
            this.shadowBlur = shadowBlur;
            this.shadowDy = shadowDy;
            this.shadowColor = shadowColor;
            this.fill = fill;
            this.rim = rim;
        }
    }

    /** About seven cards at 1080p: the whole dock and a little more, never a growing pile. */
    private static final int BUDGET_KB = 8 * 1024;
    /** No banner is drawn more than this times its own pixel size: past it the upscale only shows blur. */
    private static final float MAX_UPSCALE = 2.5f;
    /** An icon card's icon, as a share of the card's height. */
    private static final float ICON_SHARE = 0.52f;

    private final Context ctx;
    private final Style style;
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
    /** Apps with no artwork at all, so each is asked once. */
    private final Set<String> none = new HashSet<>();
    private final Set<String> inFlight = new HashSet<>();
    private int maxW, maxH;
    /** Bumped by clear(): a result painted before it is dropped, as its app may have new artwork. */
    private int generation;

    HeroBanner(Context ctx, Handler main, Listener listener, Style style) {
        this.ctx = ctx.getApplicationContext();
        this.style = style;
        this.main = main;
        this.listener = listener;
    }

    Style style() {
        return style;
    }

    /**
     * The largest card allowed, in pixels, without its shadow. A different size drops the cache, so it is rounded to
     * 16 px and moving along the dock never repaints anything.
     */
    void setRoom(int w, int h) {
        w = Math.max(0, w / 16 * 16);
        h = Math.max(0, h / 16 * 16);
        if (w == maxW && h == maxH) return;
        maxW = w;
        maxH = h;
        clear();
    }

    /**
     * Reports the app's card to the listener: at once when it is ready (or known to be missing), else once the worker
     * has made it. The listener shows it only if that app still has focus, so this also serves as a prefetch.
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

    /** Drops every card: apps changed, or memory is short. */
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

    /**
     * The card's size in pixels, {width, height}: the largest 16:9 box inside the room, never wider than MAX_UPSCALE
     * times the artwork (nativeW 0 or less: size unknown, no cap). Null when the room has no space.
     */
    static int[] fit(int roomW, int roomH, int nativeW) {
        int w = Math.min(roomW, Math.round(roomH * 16 / 9f));
        if (nativeW > 0) w = Math.min(w, Math.round(nativeW * MAX_UPSCALE));
        int h = Math.round(w * 9 / 16f);
        return w > 0 && h > 0 ? new int[] {w, h} : null;
    }

    // ---- worker thread ---------------------------------------------------------------------------

    /** The app's card: its banner filling a rounded 16:9 card, or its icon centred on one; with shadow and rim. */
    private Bitmap paint(ComponentName component, int roomW, int roomH) {
        PackageManager pm = ctx.getPackageManager();
        Drawable banner = loadBanner(pm, component);
        Drawable icon = banner == null ? loadIcon(pm, component) : null;
        if (banner == null && icon == null) return null;
        int nativeW = banner instanceof BitmapDrawable && ((BitmapDrawable) banner).getBitmap() != null
                ? ((BitmapDrawable) banner).getBitmap().getWidth() : banner != null ? banner.getIntrinsicWidth() : 0;
        int[] size = fit(roomW, roomH, nativeW);
        if (size == null) return null;
        int w = size[0], h = size[1], p = style.pad;
        Bitmap content, out;
        try {
            content = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            out = Bitmap.createBitmap(w + 2 * p, h + 2 * p, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            return null;
        }
        Canvas cc = new Canvas(content);
        cc.drawColor(style.fill);
        if (banner != null) {
            if (banner instanceof BitmapDrawable) ((BitmapDrawable) banner).setFilterBitmap(true);
            banner.setBounds(0, 0, w, h);
            banner.draw(cc);
        } else {
            int s = Math.round(h * ICON_SHARE);
            int left = (w - s) / 2, top = (h - s) / 2;
            icon.setBounds(left, top, left + s, top + s);
            icon.draw(cc);
        }

        Canvas c = new Canvas(out);
        RectF card = new RectF(p, p, p + w, p + h);
        // The shadow under an opaque card of the same shape, then the artwork through a rounded, anti-aliased shader.
        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(style.fill);
        shadow.setShadowLayer(style.shadowBlur, 0, style.shadowDy, style.shadowColor);
        c.drawRoundRect(card, style.radius, style.radius, shadow);
        Paint art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader shader = new BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix at = new Matrix();
        at.setTranslate(p, p);
        shader.setLocalMatrix(at);
        art.setShader(shader);
        c.drawRoundRect(card, style.radius, style.radius, art);
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, style.radius / 16f));
        rim.setColor(style.rim);
        float inset = rim.getStrokeWidth() / 2f;
        c.drawRoundRect(new RectF(card.left + inset, card.top + inset, card.right - inset, card.bottom - inset),
                style.radius - inset, style.radius - inset, rim);
        content.recycle();
        out.prepareToDraw();   // starts the GPU upload now, not on the frame that first shows it
        return out;
    }

    /** The banner as the app ships it for the densest screens; null when it has none. */
    private static Drawable loadBanner(PackageManager pm, ComponentName component) {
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

    /** The activity's icon, for an app that ships no banner; null when even that fails. */
    private static Drawable loadIcon(PackageManager pm, ComponentName component) {
        try {
            return pm.getActivityIcon(component);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }
}
