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
 * Makes the focused app's Band (its light and its card) off the main thread: loading another app's artwork took up to
 * 15 ms on its first focus. Bands are cached by size (BUDGET_KB), and the app's own drawable is never kept.
 */
final class HeroBanner {
    interface Listener {
        /** A card is ready; band is null when the app has no artwork at all. */
        void onBanner(String key, Band band);
    }

    /** How the card is drawn, in pixels and colours: one per appearance (light or dark). */
    static final class Style {
        final float radius, shadowBlur, shadowDy, innerRadius;
        final int pad, shadowColor, fill, rim;
        final boolean light;

        /**
         * @param innerRadius the sharp banner's corners, in the middle of the band
         * @param light       the light appearance: brighter bands (BandTone)
         */
        Style(float radius, int pad, float shadowBlur, float shadowDy, int shadowColor, int fill, int rim,
              float innerRadius, boolean light) {
            this.radius = radius;
            this.pad = pad;
            this.shadowBlur = shadowBlur;
            this.shadowDy = shadowDy;
            this.shadowColor = shadowColor;
            this.fill = fill;
            this.rim = rim;
            this.innerRadius = innerRadius;
            this.light = light;
        }
    }

    /** About eighteen apps at 1080p, in GPU memory only. */
    private static final int BUDGET_KB = 18 * 1024;
    /** No banner is drawn more than this times its own pixel size: past it the upscale only shows blur. */
    private static final float MAX_UPSCALE = 2.5f;
    /** The card's height, as a share of the band's; an icon's, on its card. */
    private static final float CARD_SHARE = 0.60f, ICON_SHARE = 0.56f;
    /** The light is painted at this fraction of the band's size. */
    private static final int LIGHT_DIVISOR = 8;

    private final Context ctx;
    private final Style style;
    private final Handler main;
    private final Listener listener;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "hero-banner");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private final LruCache<String, Band> cache = new LruCache<String, Band>(BUDGET_KB) {
        @Override
        protected int sizeOf(String key, Band value) {
            return value.kilobytes();
        }
    };
    /** Each painted app's own colour, for the light behind the band and the focus frame; written by the worker. */
    private final java.util.concurrent.ConcurrentHashMap<String, Integer> colors =
            new java.util.concurrent.ConcurrentHashMap<>();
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

    /** The app's own colour as its band uses it, or fallback until the band has been painted once. */
    int color(String key, int fallback) {
        Integer c = key == null ? null : colors.get(key);
        return c == null ? fallback : c;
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
    void request(String key, ComponentName component, String label) {
        if (key == null || component == null || maxW <= 0 || maxH <= 0) return;
        Band ready = cache.get(key);
        if (ready != null || none.contains(key)) {
            listener.onBanner(key, ready);
            return;
        }
        if (!inFlight.add(key)) return;   // already being made; its result reports it
        final int w = maxW, h = maxH, gen = generation;
        try {
            worker.execute(() -> {
                Band bmp = paint(key, component, label, w, h);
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

    /** The app's light and its card: the banner filling it, or the icon centred on it, with round corners and a shadow. */
    private Band paint(String key, ComponentName component, String label, int w, int h) {
        PackageManager pm = ctx.getPackageManager();
        Drawable banner = loadBanner(pm, component);
        Drawable icon = banner == null ? loadIcon(pm, component) : null;
        Drawable art = banner != null ? banner : icon;
        if (art == null || w <= 0 || h <= 0) return null;
        if (art instanceof BitmapDrawable) ((BitmapDrawable) art).setFilterBitmap(true);
        int ih = Math.round(h * CARD_SHARE), iw = Math.round(ih * 16 / 9f), pad = Math.round(style.shadowBlur * 1.6f);
        try {
            Bitmap face = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888);
            Canvas fc = new Canvas(face);
            fc.drawColor(style.fill);
            if (banner != null) {
                // Covers the card whatever its shape: a banner is 16:9 or close to it.
                int aw = Math.max(1, art.getIntrinsicWidth()), ah = Math.max(1, art.getIntrinsicHeight());
                float k = Math.max(iw / (float) aw, ih / (float) ah);
                int dw = Math.round(aw * k), dh = Math.round(ah * k);
                art.setBounds((iw - dw) / 2, (ih - dh) / 2, (iw + dw) / 2, (ih + dh) / 2);
            } else {
                int s = Math.round(ih * ICON_SHARE);
                art.setBounds((iw - s) / 2, (ih - s) / 2, (iw + s) / 2, (ih + s) / 2);
            }
            art.draw(fc);
            // The colour, read from a small copy of the artwork.
            Bitmap probe = Bitmap.createScaledBitmap(face, 64, 36, true);
            int[] px = new int[64 * 36];
            probe.getPixels(px, 0, 64, 0, 0, 64, 36);
            probe.recycle();
            int base = BandTone.base(px);
            colors.put(key, base);

            Bitmap card = Bitmap.createBitmap(iw + 2 * pad, ih + 2 * pad, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(card);
            RectF edge = new RectF(pad, pad, pad + iw, pad + ih);
            float r = style.innerRadius;
            Paint lift = new Paint(Paint.ANTI_ALIAS_FLAG);
            lift.setColor(style.fill);
            lift.setShadowLayer(style.shadowBlur, 0, style.shadowDy, style.shadowColor);
            c.drawRoundRect(edge, r, r, lift);
            Paint pic = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            BitmapShader bs = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setTranslate(pad, pad);
            bs.setLocalMatrix(m);
            pic.setShader(bs);
            c.drawRoundRect(edge, r, r, pic);
            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(1.5f);
            rim.setColor(style.rim);
            c.drawRoundRect(edge, r, r, rim);
            face.recycle();

            int lw = Math.max(8, w / LIGHT_DIVISOR), lh = Math.max(8, h / LIGHT_DIVISOR);
            Bitmap light = Bitmap.createBitmap(BandTone.field(base, style.light, lw, lh), lw, lh, Bitmap.Config.ARGB_8888);
            return new Band(gpu(light), gpu(card), label, w, h);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    /**
     * Handed to the GPU here, on the worker: the pixels are then held once instead of twice (in the app and in the GPU),
     * and no frame of the animation waits for the upload.
     */
    private static Bitmap gpu(Bitmap b) {
        Bitmap copy = b.copy(Bitmap.Config.HARDWARE, false);
        if (copy == null) return b;
        b.recycle();
        return copy;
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
