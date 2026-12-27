package com.gathin.tvhome;

import android.content.SharedPreferences;

/**
 * This fork fixes Home's layout in config.xml (four apps per row, no grid under the dock, no band around the dock, animations on,
 * advanced effects off, no wallpaper, 24-hour clocks, automatic updates) and launcher settings no longer offers to change it. Choices an older version
 * saved on the TV would still win over config.xml in Config.load, so they are dropped once, before it reads them.
 */
final class FixedLayout {
    static final String[] RETIRED = {"columns", Config.ROWS_BELOW_DOCK_KEY, Config.DOCK_OPACITY_KEY, "animations",
            "advanced_effects", Config.WALLPAPER_CHOICE_KEY, Config.CLOCK_FORMAT_KEY, "auto_update"};

    private FixedLayout() {
    }

    static void retire(SharedPreferences choices) {
        SharedPreferences.Editor edit = null;
        for (String key : RETIRED) {
            if (!choices.contains(key)) continue;
            if (edit == null) edit = choices.edit();
            edit.remove(key);
        }
        if (edit != null) edit.commit();   // before Config.load reads the same file below
    }
}
