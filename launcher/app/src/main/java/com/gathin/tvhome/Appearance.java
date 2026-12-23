package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Configuration;

/**
 * Light or dark, chosen in launcher settings (dark by default, as the launcher always was). It works the way Android
 * does it: every launcher activity's resources get the night or not-night UI mode (LauncherLocale.wrap), and the
 * colours that change live twice, res/values (dark) and res/values-notnight (light). Nothing is recoloured by
 * guessing at a view's colour, and tiles, artwork and wallpapers are never touched.
 */
final class Appearance {
    static final String KEY = "appearance";
    static final String LIGHT = "light";

    private Appearance() {
    }

    static boolean light(Context ctx) {
        return LIGHT.equals(ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getString(KEY, ""));
    }

    static void setLight(Context ctx, boolean light) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY, light ? LIGHT : "dark").apply();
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
