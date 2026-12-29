package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Configuration;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * Light, dark or auto, chosen in launcher settings (dark by default, as the launcher always was). It works the way
 * Android does it: every launcher activity's resources get the night or not-night UI mode (LauncherLocale.wrap), and
 * the colours that change live twice, res/values (dark) and res/values-notnight (light). Nothing is recoloured by
 * guessing at a view's colour, and tiles, artwork and wallpapers are never touched.
 *
 * <p>Auto is light from sunrise to sunset, computed offline (Sun) at the weather city's position, else at config.xml's
 * latitude and longitude, else 07:00 to 18:30. Home checks it every minute and on each return, and rebuilds itself
 * when the sun has crossed the horizon.
 */
final class Appearance {
    static final String KEY = "appearance";
    static final String DARK = "dark", LIGHT = "light", AUTO = "auto";

    private Appearance() {
    }

    /** dark, light or auto, as saved; dark when nothing is. */
    static String mode(Context ctx) {
        String m = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getString(KEY, DARK);
        return LIGHT.equals(m) || AUTO.equals(m) ? m : DARK;
    }

    static void setMode(Context ctx, String mode) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit().putString(KEY, mode).apply();
    }

    /** The mode after this one, in the settings row's order: dark, light, auto. */
    static String next(String mode) {
        return DARK.equals(mode) ? LIGHT : LIGHT.equals(mode) ? AUTO : DARK;
    }

    /** The latest wall clock seen while it was right, and the appearance Home had then. */
    private static final String CLOCK_KEY = "clock_seen_ms", LAST_KEY = "appearance_last_light";
    /** Past this uptime the clock is taken as it is: a TV that is offline never gets network time. */
    private static final long CLOCK_WAIT_MS = 2 * 60_000L;

    /**
     * Whether the wall clock can be believed. A box without a clock battery that was unplugged starts every time at the
     * same old date (18 November, 07:11 on the Xiaomi TV Box S) until network time arrives, a few seconds after Home:
     * just after a start, a clock behind one already seen is that old date.
     */
    static boolean clockTrusted(long nowMs, long seenMs, long uptimeMs) {
        return nowMs >= seenMs || uptimeMs >= CLOCK_WAIT_MS;
    }

    static boolean clockTrusted(Context ctx) {
        return clockTrusted(System.currentTimeMillis(), ctx.getSharedPreferences(Config.SETTINGS_NAME,
                Context.MODE_PRIVATE).getLong(CLOCK_KEY, 0), android.os.SystemClock.elapsedRealtime());
    }

    /** Today; while the clock still shows its old date, the last day it was right. */
    static LocalDate today(Context ctx) {
        if (clockTrusted(ctx)) return LocalDate.now();
        long seen = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getLong(CLOCK_KEY, 0);
        return java.time.Instant.ofEpochMilli(seen).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /** Home shows in this appearance with a clock that is right: the next start can tell an old date by it. */
    static void clockSeen(Context ctx, boolean light) {
        if (!clockTrusted(ctx)) return;
        android.content.SharedPreferences seen = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        long before = seen.getLong(CLOCK_KEY, 0), now = System.currentTimeMillis();
        // Called every minute: to the nearest ten is plenty, and spares the whole file being written to flash each time.
        if (now >= before && now - before < 10 * 60_000L && seen.getBoolean(LAST_KEY, !light) == light) return;
        seen.edit().putLong(CLOCK_KEY, now).putBoolean(LAST_KEY, light).apply();
    }

    /** A theme made for dark: its own dark background, or the cinematic shelf's. Ink would not read on it. */
    static volatile boolean darkOnly;

    static boolean madeForDark(int background, boolean cinematic) {
        return cinematic || background != DEFAULT_BACKGROUND && 0.299 * ((background >> 16) & 0xFF)
                + 0.587 * ((background >> 8) & 0xFF) + 0.114 * (background & 0xFF) < 128;
    }

    /** Home's season_scene when a photo is behind it, else "". */
    static volatile String scenery = "";

    /** Light for Home: as everywhere, but dark all day when that day's scene exists by night only (fireworks). */
    static boolean homeLight(Context ctx) {
        if (!light(ctx)) return false;
        LocalDate today = LocalDate.now();
        return scenery.isEmpty() || SeasonPictures.of(Season.scene(scenery, today, null, null), true, 0) != null;
    }

    /** Light now: the light mode, or auto while the sun is up (as last time while the clock is not right yet). */
    static boolean light(Context ctx) {
        if (darkOnly) return false;
        String m = mode(ctx);
        if (!AUTO.equals(m)) return LIGHT.equals(m);
        if (!clockTrusted(ctx)) {
            return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getBoolean(LAST_KEY, false);
        }
        int[] sun = sun(ctx, LocalDate.now());
        LocalTime now = LocalTime.now();
        return isDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]);
    }

    /** Today's {sunrise, sunset} in local minutes, at the weather city, else config.xml's place, else the defaults. */
    static int[] sun(Context ctx, LocalDate day) {
        double[] place = HomeWeather.place(ctx);
        String lat = place != null ? Double.toString(place[0]) : ctx.getString(R.string.latitude);
        String lon = place != null ? Double.toString(place[1]) : ctx.getString(R.string.longitude);
        int[] sun = WallpaperMood.sun(day, lat, lon, ZoneId.systemDefault());
        // A city far from the TV's time zone has them before midnight or after the next one.
        return new int[] {Math.floorMod(sun[0], 24 * 60), Math.floorMod(sun[1], 24 * 60)};
    }

    /** Day from sunrise (included) to sunset (excluded), in minutes of the day; a day may run past midnight. */
    static boolean isDay(int minute, int sunrise, int sunset) {
        return sunrise <= sunset ? minute >= sunrise && minute < sunset : minute >= sunrise || minute < sunset;
    }

    /** Config's background_color when no theme sets one: plain black, which the light appearance replaces. */
    static final int DEFAULT_BACKGROUND = 0xFF000000;

    /**
     * Home's background: a theme's background_color as it is; the default black becomes the appearance's own
     * home_background (black in dark, pale in light), so light Home is not dark under its dark text.
     */
    static int background(Context ctx, int configured) {
        return configured == DEFAULT_BACKGROUND ? ctx.getColor(R.color.home_background) : configured;
    }

    /** The configuration's UI mode set to night (dark) or not night (light). */
    static void apply(Configuration c, boolean light) {
        int night = light ? Configuration.UI_MODE_NIGHT_NO : Configuration.UI_MODE_NIGHT_YES;
        c.uiMode = (c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
    }
}
