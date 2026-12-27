package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Configuration;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * locale: the language the launcher shows itself in, instead of the TV's. A China-market Xiaomi offers Chinese and
 * English only, so a Vietnamese owner saw the launcher in Chinese although it is translated into Vietnamese.
 * Each activity wraps its base context here; an empty or malformed tag leaves the TV's language.
 */
final class LauncherLocale {
    // Subtags after the language, so "sr-Latn" and "ar-EG-u-nu-latn" (Arabic with Western digits) pass too.
    private static final Pattern TAG = Pattern.compile("[a-z]{2,3}(-[A-Za-z0-9]{1,8})*");

    private LauncherLocale() {
    }

    /** The Locale for a config tag such as "vi", "pt-BR" or "ar-EG-u-nu-latn", or null for "" or anything that is not a plain tag. */
    static Locale parse(String tag) {
        if (tag == null || !TAG.matcher(tag.trim()).matches()) return null;
        return Locale.forLanguageTag(tag.trim());
    }

    /** base with the configured language (when locale is set) and the light or dark appearance (Appearance). */
    static Context wrap(Context base) {
        return wrap(base, false);
    }

    /** @param home for Home itself, whose season's photo may ask for the dark appearance (Appearance.homeLight) */
    static Context wrap(Context base, boolean home) {
        Config config = Config.load(base);
        Locale locale = parse(config.locale);
        Appearance.darkOnly = Appearance.madeForDark(config.backgroundColor, config.cinematicHome);
        Configuration c = new Configuration(base.getResources().getConfiguration());
        if (locale != null) {
            // Formatters that take no Context (the clock's date, the lunar line) follow the default locale.
            Locale.setDefault(locale);
            c.setLocale(locale);
        }
        if (home) Appearance.scenery = config.hasScenery() ? config.seasonScene : "";
        Appearance.apply(c, home ? Appearance.homeLight(base) : Appearance.light(base));
        return base.createConfigurationContext(c);
    }
}
