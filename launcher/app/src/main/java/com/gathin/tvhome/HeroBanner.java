package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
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
 * The focused dock app's band on Home, between the clock and the app's name: its own artwork blurred to fill the whole
 * width under a veil, and in the middle its TV banner, sharp, on a rounded card with a soft shadow; an app without a
 * banner gets its icon there. Made off the main thread (loading another app's artwork took up to 15 ms on its first
 * focus), cached by size (BUDGET_KB), and the app's own drawable is never kept once painted. Each bitmap carries the
 * shadow around the band: Style.pad on every side. */
final class HeroBanner {
    interface Listener {
        /** A card is ready; bitmap is null when the app has no artwork at all. */
        void onBanner(String key, Bitmap bitmap);
    }

    /** How the card is drawn, in pixels and colours: one per appearance (light or dark). */
    static final class Style {
        final float radius, shadowBlur, shadowDy, innerRadius;
        final int pad, shadowColor, fill, rim, veil;

        /**
         * @param innerRadius the sharp banner's corners, in the middle of the band
         * @param veil        laid over the blurred backdrop so the sharp banner stands out (darker in dark, paler in light)
         */
        Style(float radius, int pad, float shadowBlur, float shadowDy, int shadowColor, int fill, int rim,
              float innerRadius, int veil) {
            this.radius = radius;
            this.pad = pad;
            this.shadowBlur = shadowBlur;
            this.shadowDy = shadowDy;
            this.shadowColor = shadowColor;
            this.fill = fill;
            this.rim = rim;
            this.innerRadius = innerRadius;
            this.veil = veil;
        }
    }

    /** About five bands at 1080p: the whole dock and one more, never a growing pile. */
    private static final int BUDGET_KB = 14 * 1024;
    /** No banner is drawn more than this times its own pixel size: past it the upscale only shows blur. */
    private static final float MAX_UPSCALE = 2.5f;
    /** Where the band is whole again on the left, as a share of its width: the name starts there. */
    private static final float SIDE_FADE = 0.06f;
    /** The edge mask is drawn and blurred at this fraction of the band's size. */
    private static final int MASK_DIVISOR = 4;
    /** How wide the soft edge is, in dp, on every side. */
    private static final float FEATHER_DP = 40f;
    /** The banner card's height, as a share of the band's. */
    private static final float CARD_SHARE = 0.56f;
    /** An icon band's icon, as a share of the band's height. */
    private static final float ICON_SHARE = 0.56f;
    /** The backdrop is blurred at this fraction of the band's size, then stretched back smoothly. */
    private static final int BLUR_DIVISOR = 8;
    /** The blur's radius at that size, and its passes: three box blurs make a near-Gaussian one. */
    private static final int BLUR_RADIUS = 9, BLUR_PASSES = 3;
    /** The artwork is zoomed this much past covering the band, so the blur shows its colours, not its letters. */
    private static final float BACKDROP_ZOOM = 1.6f;

    /** Box-blurs ARGB pixels in place, along rows then columns, `passes` times: a soft, near-Gaussian blur. */
    static void blur(int[] px, int w, int h, int radius, int passes) {
        int[] tmp = new int[px.length];
        for (int pass = 0; pass < passes; pass++) {
            boxBlur(px, tmp, w, h, radius, true);
            boxBlur(tmp, px, h, w, radius, false);
        }
    }

    /** One box blur along rows (src w x h row-major), written transposed so the next call blurs the columns. */
    private static void boxBlur(int[] src, int[] dst, int w, int h, int r, boolean rowsFirst) {
        int div = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int a = 0, rr = 0, g = 0, b = 0, row = y * w;
            for (int i = -r; i <= r; i++) {
                int c = src[row + Math.min(w - 1, Math.max(0, i))];
                a += c >>> 24; rr += (c >> 16) & 0xFF; g += (c >> 8) & 0xFF; b += c & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                dst[x * h + y] = (a / div) << 24 | (rr / div) << 16 | (g / div) << 8 | (b / div);
                int out = src[row + Math.max(0, x - r)], in = src[row + Math.min(w - 1, x + r + 1)];
                a += (in >>> 24) - (out >>> 24);
                rr += ((in >> 16) & 0xFF) - ((out >> 16) & 0xFF);
                g += ((in >> 8) & 0xFF) - ((out >> 8) & 0xFF);
                b += (in & 0xFF) - (out & 0xFF);
            }
        }
    }

    private final Context ctx;
    private final Style style;
    private final Handler main;
    private final Listener listener;
    /** The app's name in the band, in Home's own light face. */
    private final android.graphics.Typeface nameFace;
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
        this.nameFace = UiFont.get(ctx, R.string.font_light);
    }

    Style style() {
        return style;
    }

    /** How far inside the band's bitmap its soft oval shows whole: the light effects stay within it. */
    int shapeInset() {
        return Math.round(FEATHER_DP * ctx.getResources().getDisplayMetrics().density * 0.55f);
    }

    /** The oval's corner radius for a band this many pixels high, inside shapeInset (as the mask draws it). */
    float shapeRadius(int bandH) {
        return Math.max(0f, bandH * 0.42f - shapeInset());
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
        Bitmap ready = cache.get(key);
        if (ready != null || none.contains(key)) {
            listener.onBanner(key, ready);
            return;
        }
        if (!inFlight.add(key)) return;   // already being made; its result reports it
        final int w = maxW, h = maxH, gen = generation;
        try {
            worker.execute(() -> {
                Bitmap bmp = paint(component, label, w, h);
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

    /** The band's colour: the banner's most vivid colour, else its background (the average of its edges). */
    static int bandColor(int[] px) {
        long er = 0, eg = 0, eb = 0, en = 0, vr = 0, vg = 0, vb = 0, vn = 0;
        float[] hsv = new float[3];
        for (int c : px) {
            if ((c >>> 24) < 200) continue;
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            android.graphics.Color.RGBToHSV(r, g, b, hsv);
            if (hsv[1] > 0.45f && hsv[2] > 0.3f) {
                vr += r; vg += g; vb += b; vn++;
            }
            er += r; eg += g; eb += b; en++;
        }
        // A colour that covers at least a twentieth of the banner is its colour (Netflix's red, not its white).
        if (vn > 0 && vn * 20 >= en) return 0xFF000000 | (int) (vr / vn) << 16 | (int) (vg / vn) << 8 | (int) (vb / vn);
        if (en == 0) return 0xFF20262E;
        return 0xFF000000 | (int) (er / en) << 16 | (int) (eg / en) << 8 | (int) (eb / en);
    }

    /** The colour moved towards white (amount > 0) or black (amount < 0). */
    static int shade(int color, float amount) {
        int target = amount > 0 ? 255 : 0;
        float t = Math.abs(amount);
        int r = Math.round(((color >> 16) & 0xFF) + (target - ((color >> 16) & 0xFF)) * t);
        int g = Math.round(((color >> 8) & 0xFF) + (target - ((color >> 8) & 0xFF)) * t);
        int b = Math.round((color & 0xFF) + (target - (color & 0xFF)) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** True when white text reads better than dark on this colour. */
    static boolean dark(int color) {
        double l = 0.2126 * ((color >> 16) & 0xFF) + 0.7152 * ((color >> 8) & 0xFF) + 0.0722 * (color & 0xFF);
        return l < 165;
    }

    /**
     * The app's band, the whole room wide and high: a clean gradient of the banner's own colour, a soft light behind
     * the middle, the banner there as a rounded card lifted by its shadow (or the app's icon), and the app's name large
     * at the bottom left; the band rounded, with its own shadow and a thin rim.
     */
    private Bitmap paint(ComponentName component, String label, int roomW, int roomH) {
        PackageManager pm = ctx.getPackageManager();
        Drawable banner = loadBanner(pm, component);
        Drawable icon = banner == null ? loadIcon(pm, component) : null;
        Drawable art = banner != null ? banner : icon;
        if (art == null || roomW <= 0 || roomH <= 0) return null;
        if (art instanceof BitmapDrawable) ((BitmapDrawable) art).setFilterBitmap(true);
        int w = roomW, h = roomH;
        float feather = FEATHER_DP * ctx.getResources().getDisplayMetrics().density;
        int aw = Math.max(1, art.getIntrinsicWidth() > 0 ? art.getIntrinsicWidth() : 16);
        int ah = Math.max(1, art.getIntrinsicHeight() > 0 ? art.getIntrinsicHeight() : 9);
        int ih = Math.round(h * (banner != null ? CARD_SHARE : ICON_SHARE));
        int iw = banner != null ? Math.min(Math.round(w * 0.5f), Math.round(ih * aw / (float) ah)) : ih;
        if (banner != null) ih = Math.round(iw * ah / (float) aw);
        Bitmap content, sharp;
        try {
            content = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            sharp = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            return null;
        }
        Canvas ic = new Canvas(sharp);
        if (banner != null) ic.drawColor(style.fill);
        art.setBounds(0, 0, iw, ih);
        art.draw(ic);
        // The colour, read from a small copy of the artwork.
        Bitmap probe = Bitmap.createScaledBitmap(sharp, Math.max(1, Math.min(64, iw)), Math.max(1, Math.min(36, ih)), true);
        int[] px = new int[probe.getWidth() * probe.getHeight()];
        probe.getPixels(px, 0, probe.getWidth(), 0, 0, probe.getWidth(), probe.getHeight());
        if (probe != sharp) probe.recycle();
        int base = bandColor(px);

        Canvas cc = new Canvas(content);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, 0, w, h, new int[] {shade(base, 0.10f), base, shade(base, -0.38f)},
                new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        cc.drawRect(0, 0, w, h, fill);
        // A soft light behind the card, and a sheen along the top edge: depth without blur.
        Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
        light.setShader(new android.graphics.RadialGradient(w / 2f, h * 0.45f, Math.max(1f, h * 1.1f),
                new int[] {0x33FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        cc.drawRect(0, 0, w, h, light);
        Paint sheen = new Paint();
        sheen.setShader(new LinearGradient(0, 0, 0, h * 0.5f, new int[] {0x1FFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        cc.drawRect(0, 0, w, h * 0.5f, sheen);

        // The card in the middle.
        float il = (w - iw) / 2f, it = (h - ih) / 2f - h * 0.04f;
        RectF inner = new RectF(il, it, il + iw, it + ih);
        float r = banner != null ? style.innerRadius : 0f;
        if (banner != null) {
            Paint lift = new Paint(Paint.ANTI_ALIAS_FLAG);
            lift.setColor(style.fill);
            lift.setShadowLayer(style.shadowBlur, 0, style.shadowDy, 0x66000000);
            cc.drawRoundRect(inner, r, r, lift);
        }
        Paint pic = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader bs = new BitmapShader(sharp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setTranslate(il, it);
        bs.setLocalMatrix(m);
        pic.setShader(bs);
        cc.drawRoundRect(inner, r, r, pic);
        if (banner != null) {
            Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(Math.max(1f, h / 260f));
            edge.setColor(0x33FFFFFF);
            cc.drawRoundRect(inner, r, r, edge);
        }
        sharp.recycle();

        // A soft edge all round instead of a frame: the band is masked by a rounded rectangle blurred at a small size,
        // so it melts into Home over FEATHER at every side and its corners stay round, never a blurred box.
        // (No shadow of its own: a blurred shadow this size cost the box's CPU tens of milliseconds per band.)
        int mw = Math.max(8, w / MASK_DIVISOR), mh = Math.max(8, h / MASK_DIVISOR);
        Bitmap mask = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(mask);
        // Three box blurs of radius r spread an edge over 3r each way: the shape sits 3r inside the mask so nothing
        // reaches the bitmap's own border (which drew a faint straight line), and the fade runs over the feather.
        int r3 = Math.max(1, Math.round(feather / MASK_DIVISOR / 6f));
        float inset = 3 * r3 + 1;
        Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
        solid.setColor(0xFF000000);
        mc.drawRoundRect(new RectF(inset, inset, mw - inset, mh - inset), mh * 0.42f, mh * 0.42f, solid);
        int[] mp = new int[mw * mh];
        mask.getPixels(mp, 0, mw, 0, 0, mw, mh);
        blur(mp, mw, mh, r3, 3);
        mask.setPixels(mp, 0, mw, 0, 0, mw, mh);
        Paint fade = new Paint(Paint.FILTER_BITMAP_FLAG);
        fade.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
        cc.drawBitmap(mask, null, new RectF(0, 0, w, h), fade);
        mask.recycle();
        // The name, large, at the bottom left, drawn after the fades so it is never faded itself: it starts where the
        // band is whole again, above the bottom fade, in the colour that reads on the band.
        if (label != null && !label.isEmpty()) {
            Paint name = new Paint(Paint.ANTI_ALIAS_FLAG);
            name.setTypeface(nameFace);
            name.setTextSize(h * 0.15f);
            name.setLetterSpacing(-0.01f);
            boolean light2 = dark(base);
            name.setColor(light2 ? 0xFFFFFFFF : 0xFF121821);
            name.setShadowLayer(h * 0.02f, 0, h * 0.006f, light2 ? 0x55000000 : 0x33FFFFFF);
            float x = Math.max(w * SIDE_FADE, h * 0.42f * 0.6f + feather);   // clear of the round end
            float y = h - feather - h * 0.08f;   // above the soft bottom edge
            String text = android.text.TextUtils.ellipsize(label, new android.text.TextPaint(name), il - x - h * 0.08f,
                    android.text.TextUtils.TruncateAt.END).toString();
            if (!text.isEmpty()) cc.drawText(text, x, y, name);
        }

        Bitmap out = content;
        out.prepareToDraw();   // starts the GPU upload now, not on the frame that first shows it
        return out;
    }

    /** A thin line just inside a rounded rectangle, so its edge holds against any backdrop. */
    private void drawRim(Canvas c, RectF r, float radius) {
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, style.radius / 16f));
        rim.setColor(style.rim);
        float inset = rim.getStrokeWidth() / 2f;
        c.drawRoundRect(new RectF(r.left + inset, r.top + inset, r.right - inset, r.bottom - inset),
                radius - inset, radius - inset, rim);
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
