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

    /** Light now: the light mode, or auto while the sun is up. */
    static boolean light(Context ctx) {
        String m = mode(ctx);
        if (!AUTO.equals(m)) return LIGHT.equals(m);
        int[] sun = sun(ctx, LocalDate.now());
        LocalTime now = LocalTime.now();
        return isDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]);
    }

    /** Today's {sunrise, sunset} in local minutes, at the weather city, else config.xml's place, else the defaults. */
    static int[] sun(Context ctx, LocalDate day) {
        double[] place = HomeWeather.place(ctx);
        String lat = place != null ? Double.toString(place[0]) : ctx.getString(R.string.latitude);
        String lon = place != null ? Double.toString(place[1]) : ctx.getString(R.string.longitude);
        return WallpaperMood.sun(day, lat, lon, ZoneId.systemDefault());
    }

    /** Day from sunrise (included) to sunset (excluded), in minutes of the day. */
    static boolean isDay(int minute, int sunrise, int sunset) {
        return minute >= sunrise && minute < sunset;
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
    static void apply(Context ctx, Configuration c) {
        int night = light(ctx) ? Configuration.UI_MODE_NIGHT_NO : Configuration.UI_MODE_NIGHT_YES;
        c.uiMode = (c.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
    }
}
