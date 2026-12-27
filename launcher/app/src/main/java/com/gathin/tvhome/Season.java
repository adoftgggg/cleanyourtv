package com.gathin.tvhome;

import java.time.LocalDate;

/**
 * Which scene Home's background shows on a day (season_scene "auto"): the season, or the event that falls on it. Plain
 * Java, so it is tested on the JVM. The family's own days come from celebrations.txt on the TV (Celebrations).
 */
final class Season {
    static final String NONE = "", AUTO = "auto";
    static final String WINTER = "winter", SPRING = "spring", SUMMER = "summer", AUTUMN = "autumn";
    static final String CHRISTMAS = "christmas", NEW_YEAR = "new-year", HEARTS = "hearts", EASTER = "easter",
            BASTILLE = "july-14", HALLOWEEN = "halloween", PARTY = "party", EPIPHANY = "epiphany", CARNIVAL = "carnival",
            MAY_DAY = "may-1", MOTHERS = "mothers-day";
    private static final String[] ALL = {WINTER, SPRING, SUMMER, AUTUMN, CHRISTMAS, NEW_YEAR, HEARTS, EASTER, BASTILLE,
            HALLOWEEN, PARTY, EPIPHANY, CARNIVAL, MAY_DAY, MOTHERS};

    private Season() {
    }

    /** The scene for season_scene's value: a scene's own name keeps that one, auto follows the date, the rest is none. */
    static String scene(String setting, LocalDate day, String yearly, String monthly) {
        String s = setting == null ? "" : setting.trim();
        if (AUTO.equals(s)) return on(day, yearly, monthly);
        for (String known : ALL) if (known.equals(s)) return known;
        return NONE;
    }

    /** @param yearly that day's own greeting (a birthday, a wedding) or null; @param monthly the couple's day, or null */
    static String on(LocalDate day, String yearly, String monthly) {
        if (yearly != null) {
            String y = yearly.toLowerCase(java.util.Locale.ROOT);
            return y.contains("mariage") || y.contains("wedding") ? HEARTS : PARTY;
        }
        String event = event(day);
        return !event.isEmpty() ? event : monthly != null ? HEARTS : season(day);
    }

    /** The calendar's own event that day, as France keeps it, or "". */
    static String event(LocalDate day) {
        int md = day.getMonthValue() * 100 + day.getDayOfMonth();
        if (md == 1231 || md == 101) return NEW_YEAR;
        if (md == 106) return EPIPHANY;
        if (md >= 1201 || md < 106) return CHRISTMAS;
        if (md >= 1018 && md <= 1101) return HALLOWEEN;
        if (md == 214) return HEARTS;
        if (md == 501) return MAY_DAY;
        if (md == 714) return BASTILLE;
        LocalDate easter = easter(day.getYear());
        if (day.equals(easter.minusDays(47))) return CARNIVAL;   // Shrove Tuesday
        if (!day.isBefore(easter.minusDays(2)) && !day.isAfter(easter.plusDays(1))) return EASTER;
        return day.equals(mothersDay(day.getYear())) ? MOTHERS : NONE;
    }

    /** The last Sunday of May, or the first of June when that one is Whit Sunday. */
    static LocalDate mothersDay(int year) {
        LocalDate last = LocalDate.of(year, 5, 31).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY));
        return last.equals(easter(year).plusDays(49)) ? last.plusDays(7) : last;
    }

    /** The plain season, also for an event that has no picture of its own. */
    static String season(LocalDate day) {
        int md = day.getMonthValue() * 100 + day.getDayOfMonth();
        if (md < 320 || md >= 1221) return WINTER;
        if (md < 621) return SPRING;
        if (md < 922) return SUMMER;
        return AUTUMN;
    }

    /** Easter Sunday (the anonymous Gregorian method). */
    static LocalDate easter(int year) {
        int a = year % 19, b = year / 100, c = year % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451, n = h + l - 7 * m + 114;
        return LocalDate.of(year, n / 31, n % 31 + 1);
    }
}
