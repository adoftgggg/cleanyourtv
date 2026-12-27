package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The family's names and own days, said by the greeting: birthdays, a wedding anniversary, a day of every month. They are kept
 * on the TV only, in celebrations.txt in the theme folder (Config.dir, pushed with adb), never in this repository: the
 * names and dates of real people do not belong in a public tree. One day per line, a tab or " | " before its greeting:
 *
 * <pre>
 * 14/03 | Joyeux anniversaire Ann
 * 07/09 | Joyeux anniversaire de mariage, Ann &amp; Bob
 * 12    | Joyeux mois-anniversaire, Ann &amp; Bob      (a day alone: that day of every month)
 * names | Ann &amp; Bob                                 (who the everyday greeting is for)
 * </pre>
 *
 * A yearly day wins over Christmas or New Year; a monthly one gives way to them. Lines starting with # are notes.
 */
final class Celebrations {
    static final String FILE = "celebrations.txt";

    static final class Day {
        final int day, month;   // month 0: every month
        final String greeting;

        Day(int day, int month, String greeting) {
            this.day = day;
            this.month = month;
            this.greeting = greeting;
        }
    }

    private Celebrations() {
    }

    /** The days in the theme folder's file; none when it is missing or unreadable. */
    static List<Day> load(File dir) {
        if (dir == null) return Collections.emptyList();
        File file = new File(dir, FILE);
        if (!file.isFile() || file.length() > 16_384) return Collections.emptyList();
        try {
            return parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private static final String NAMES_KEY = "family_names";

    /**
     * Who the greeting is for: the file's "names" line, else what greeting_name says. A copy stays in the app's own
     * settings, on the TV as well, for a start before the storage is mounted.
     */
    static String names(Context ctx, String configured) {
        SharedPreferences own = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String kept = own.getString(NAMES_KEY, "");
        String names = kept;
        if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            File dir = Config.dir(ctx), file = dir == null ? null : new File(dir, FILE);
            try {
                names = file == null || !file.isFile() || file.length() > 16_384 ? ""
                        : names(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
            } catch (Exception unreadable) {
                // the copy
            }
            if (!names.equals(kept)) own.edit().putString(NAMES_KEY, names).apply();
        }
        return names.isEmpty() ? configured : names;
    }

    /** The "names | Ann & Bob" line's names, or "". */
    static String names(String text) {
        for (String line : text.split("\r?\n")) {
            java.util.regex.Matcher m = NAMES.matcher(line);
            if (m.matches()) return m.group(1).trim();
        }
        return "";
    }

    private static final java.util.regex.Pattern NAMES = java.util.regex.Pattern.compile("\\s*names\\s*[|\t](.*)");

    static List<Day> parse(String text) {
        List<Day> out = new ArrayList<>();
        for (String raw : text.split("\r?\n")) {
            String line = raw.trim();
            if (!line.isEmpty() && line.charAt(0) == 0xFEFF) line = line.substring(1).trim();   // a BOM
            if (line.isEmpty() || line.startsWith("#")) continue;
            int cut = line.indexOf('\t');
            if (cut < 0) {
                cut = line.indexOf('|');
            }
            if (cut <= 0) continue;
            String when = line.substring(0, cut).trim(), greeting = line.substring(cut + 1).trim();
            if (greeting.isEmpty()) continue;
            String[] dm = when.split("/");
            try {
                int day = Integer.parseInt(dm[0].trim());
                int month = dm.length > 1 ? Integer.parseInt(dm[1].trim()) : 0;
                if (day < 1 || day > 31 || month < 0 || month > 12) continue;
                out.add(new Day(day, month, greeting));
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                // not a date: skipped
            }
        }
        return out;
    }

    /** That day of the month; the last one stands in for a day the month does not have (29 February, the 31st). */
    private static boolean on(int day, LocalDate date) {
        return day == date.getDayOfMonth() || day > date.lengthOfMonth() && date.getDayOfMonth() == date.lengthOfMonth();
    }

    /** This day's yearly greeting, or null. */
    static String yearly(List<Day> days, LocalDate date) {
        for (Day d : days) {
            if (d.month == date.getMonthValue() && on(d.day, date)) return d.greeting;
        }
        return null;
    }

    /** This day's monthly greeting, or null. */
    static String monthly(List<Day> days, LocalDate date) {
        for (Day d : days) {
            if (d.month == 0 && on(d.day, date)) return d.greeting;
        }
        return null;
    }
}
