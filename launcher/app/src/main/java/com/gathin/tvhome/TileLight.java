package com.gathin.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * What Home takes from a tile's own picture: its colour, for the light behind the screen, and its logo, over which a
 * light passes when the tile gets the focus (LogoShine). The tile is read as it is drawn, banner or icon, so the light
 * falls exactly on what is seen. Main thread, but for the search for the logo.
 */
final class TileLight {
    /** The light waits for the tile to have risen, then takes this long, in milliseconds. */
    private static final int WAIT_MS = 240, PASS_MS = 1350, OUT_MS = 130;
    /** Tiles whose logo is kept, in GPU memory: about 280 KB each at 1080p. */
    private static final int KEPT = 24;
    private static final Interpolator PASS = new PathInterpolator(0.4f, 0f, 0.35f, 1f);

    private final Handler main;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tile-light");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private final Map<String, Integer> colors = new HashMap<>();
    private final LruCache<String, Bitmap> logos = new LruCache<>(KEPT);
    /** Tiles being searched, and those with no logo to tell apart. */
    private final Set<String> searching = new HashSet<>(), none = new HashSet<>();
    /** Bumped by clear(): a logo found before it may be an old picture's. */
    private int generation;
    /** The focused tile, while its logo is still being looked for. */
    private String waitingKey;
    private View waitingCard;

    TileLight(Handler main) {
        this.main = main;
    }

    /** The tile's own colour, or fallback until it has been read. */
    int color(String key, int fallback) {
        Integer c = key == null ? null : colors.get(key);
        return c == null ? fallback : c;
    }

    /** Reads a tile once: its colour at once (about 2 ms), its logo in the background. */
    void read(String key, View card) {
        if (key == null || card.getWidth() < 16 || card.getHeight() < 16) return;
        if (colors.containsKey(key) && (logos.get(key) != null || none.contains(key) || searching.contains(key))) return;
        final int w = card.getWidth(), h = card.getHeight();
        final int[] px = new int[w * h];
        View banner = card.findViewById(R.id.banner);
        View veil = card.findViewById(R.id.veil);
        float zoom = banner.getScaleX(), dark = veil.getAlpha();
        veil.setAlpha(0f);
        banner.setScaleX(1f);   // the zoom of a tile that already has the focus is put back when the light is drawn
        banner.setScaleY(1f);
        try {
            Bitmap picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            card.draw(new Canvas(picture));
            picture.getPixels(px, 0, w, 0, 0, w, h);
            Bitmap small = Bitmap.createScaledBitmap(picture, 64, 36, true);
            int[] few = new int[64 * 36];
            small.getPixels(few, 0, 64, 0, 0, 64, 36);
            colors.put(key, BandTone.base(few));
            small.recycle();
            picture.recycle();
        } catch (RuntimeException | OutOfMemoryError e) {
            none.add(key);   // a picture only the GPU can draw: the tile keeps its plain colour and gets no light
            return;
        } finally {
            banner.setScaleX(zoom);
            banner.setScaleY(zoom);
            veil.setAlpha(dark);
        }
        searching.add(key);
        final int gen = generation;
        try {
            worker.execute(() -> {
                Bitmap found = logo(px, w, h);
                main.post(() -> {
                    if (gen != generation) return;
                    searching.remove(key);
                    if (found == null) none.add(key);
                    else logos.put(key, found);
                    if (key.equals(waitingKey)) {
                        View tile = waitingCard;
                        waitingKey = null;
                        waitingCard = null;
                        if (found != null && tile.isFocused()) pass(tile, found);
                    }
                });
            });
        } catch (RejectedExecutionException ignored) {
            searching.remove(key);   // shut down: Home is going away
        }
    }

    private static Bitmap logo(int[] px, int w, int h) {
        try {
            int[] lit = LogoLight.find(px, w, h);
            if (lit == null) return null;
            Bitmap b = Bitmap.createBitmap(lit, w, h, Bitmap.Config.ARGB_8888);
            Bitmap gpu = b.copy(Bitmap.Config.HARDWARE, false);
            if (gpu == null) return b;
            b.recycle();
            return gpu;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    /** The tile has just taken the focus: the light passes over its logo, as soon as that is known. */
    void focused(String key, View card) {
        waitingKey = null;
        waitingCard = null;
        if (key == null) return;
        Bitmap logo = logos.get(key);
        if (logo != null) {
            pass(card, logo);
        } else if (searching.contains(key)) {
            waitingKey = key;
            waitingCard = card;
        }
    }

    /** The light belongs to the focused tile: it goes out softly as soon as the focus moves on. */
    private static void pass(View card, Bitmap logo) {
        final Light light = new Light(new LogoShine(logo, card.getHeight()), card.findViewById(R.id.banner));
        card.setForeground(light);
        ValueAnimator pass = ValueAnimator.ofFloat(0f, 1f);
        pass.setStartDelay(WAIT_MS);
        pass.setDuration(PASS_MS);
        pass.setInterpolator(PASS);
        pass.addUpdateListener(a -> {
            // Another picture took this view, or a newer light: this one is over.
            if (card.getForeground() != light || !light.at((float) a.getAnimatedValue(), card.isFocused())) a.cancel();
        });
        pass.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (card.getForeground() == light) card.setForeground(null);
            }
        });
        pass.start();
    }

    /** Forgets every tile: apps changed, or memory is short. */
    void clear() {
        generation++;
        colors.clear();
        logos.evictAll();
        searching.clear();
        none.clear();
        waitingKey = null;
        waitingCard = null;
    }

    void shutdown() {
        clear();
        worker.shutdownNow();
    }

    private static final class Light extends Drawable {
        private final LogoShine shine;
        private final View banner;
        private final RectF tile = new RectF();
        private float t, strength = 1f;
        private long leftAt;

        Light(LogoShine shine, View banner) {
            this.shine = shine;
            this.banner = banner;
        }

        /** The light at t of its way; false once it has gone out on a tile without the focus. */
        boolean at(float t, boolean focused) {
            this.t = t;
            long now = SystemClock.uptimeMillis();
            if (focused) leftAt = 0;
            else if (leftAt == 0) leftAt = now;
            strength = leftAt == 0 ? 1f : 1f - (now - leftAt) / (float) OUT_MS;
            invalidateSelf();
            return strength > 0f && (t > 0f || focused);
        }

        @Override
        public void draw(Canvas c) {
            if (t <= 0f || t >= 1f || strength <= 0f) return;
            tile.set(getBounds());
            c.save();
            // advanced_effects zooms the banner a little more than its tile.
            if (banner.getVisibility() == View.VISIBLE) c.scale(banner.getScaleX(), banner.getScaleY(), tile.centerX(), tile.centerY());
            shine.draw(c, tile, t, strength);
            c.restore();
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
}
