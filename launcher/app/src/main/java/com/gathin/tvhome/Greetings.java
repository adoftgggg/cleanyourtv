package com.gathin.tvhome;

import android.content.res.Resources;

import java.time.LocalDate;
import java.time.Month;

/**
 * More than one way to say hello, for the languages this fork writes itself (French, English, Hebrew): each part of
 * the day has a few greetings (res/values*: greetings_morning, _afternoon, _evening, _night) and one is drawn on each
 * return to Home, then kept until the next. Christmas Eve and New Year's Eve evenings, Christmas Day and New Year's Day
 * have their own, and so have the calendar's other events. Any other language keeps the launcher's single greeting for the hour.
 */
final class Greetings {
    static final int NONE = 0, CHRISTMAS_EVE = 1, CHRISTMAS = 2, NEW_YEARS_EVE = 3, NEW_YEAR = 4;

    private Greetings() {
    }

    static boolean varied(String language) {
        return "fr".equals(language) || "en".equals(language) || "iw".equals(language) || "he".equals(language);
    }

    /** A day with its own greeting: the evenings (from 17:00) of 24 and 31 December, all of 25 December and 1 January. */
    static int special(LocalDate day, int hour) {
        if (day.getMonth() == Month.DECEMBER) {
            if (day.getDayOfMonth() == 24 && hour >= 17) return CHRISTMAS_EVE;
            if (day.getDayOfMonth() == 25) return CHRISTMAS;
            if (day.getDayOfMonth() == 31 && hour >= 17) return NEW_YEARS_EVE;
        } else if (day.getMonth() == Month.JANUARY && day.getDayOfMonth() == 1) {
            return NEW_YEAR;
        }
        return NONE;
    }

    /** The greeting of the calendar's event that day (Season), or 0; Christmas and New Year have theirs above. */
    static int event(LocalDate day) {
        switch (Season.event(day)) {
            case Season.EPIPHANY: return R.string.greeting_epiphany;
            case Season.HEARTS: return R.string.greeting_valentine;
            case Season.CARNIVAL: return R.string.greeting_carnival;
            case Season.EASTER: return R.string.greeting_easter;
            case Season.MAY_DAY: return R.string.greeting_may_day;
            case Season.MOTHERS: return R.string.greeting_mothers_day;
            case Season.BASTILLE: return R.string.greeting_july_14;
            case Season.HALLOWEEN: return day.getDayOfMonth() == 31 ? R.string.greeting_halloween : 0;
            default: return 0;
        }
    }

    /** One of the variants, by the draw made on the return to Home; the same draw keeps the same one all along. */
    static String pick(String[] variants, int draw) {
        return variants.length == 0 ? null : variants[Math.floorMod(draw, variants.length)];
    }

    /**
     * The greeting to show: a special day's, else a variant for the part of the day the launcher chose (its single
     * greeting res), else that single greeting.
     */
    static String word(Resources r, String language, int res, LocalDate day, int hour, int draw) {
        if (!varied(language)) return r.getString(res);
        switch (special(day, hour)) {
            case CHRISTMAS_EVE: return r.getString(R.string.greeting_christmas_eve);
            case CHRISTMAS: return r.getString(R.string.greeting_christmas);
            case NEW_YEARS_EVE: return r.getString(R.string.greeting_new_years_eve);
            case NEW_YEAR: return r.getString(R.string.greeting_new_year);
            default: break;
        }
        int event = event(day);
        if (event != 0) return r.getString(event);
        int array = res == R.string.good_afternoon ? R.array.greetings_afternoon
                : res == R.string.good_evening ? R.array.greetings_evening
                : res == R.string.good_night ? R.array.greetings_night
                : R.array.greetings_morning;
        String picked = pick(r.getStringArray(array), draw);
        return picked != null ? picked : r.getString(res);
    }
}
