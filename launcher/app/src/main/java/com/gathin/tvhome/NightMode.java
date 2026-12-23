package com.gathin.tvhome;

/**
 * Night mode's arithmetic (config.xml night_mode, night_start_hour, night_end_hour, night_dim): whether an hour falls in
 * the night, which may run past midnight, and how dark the veil over Home is then. Plain Java, so it is tested on the JVM.
 */
final class NightMode {
    /** The veil never goes past this: Home must stay readable, the remote still works through it. */
    static final int MAX_DIM = 90;

    private NightMode() {
    }

    /** True from start (included) to end (excluded), local hours 0 to 23; 22 to 7 runs over midnight. Equal: never. */
    static boolean isNight(int hour, int start, int end) {
        if (start == end) return false;
        return start < end ? hour >= start && hour < end : hour >= start || hour < end;
    }

    /** The veil's opacity, 0 to MAX_DIM percent as 0..0.9: 0 when night mode is off or it is day. */
    static float shadeAlpha(boolean on, int hour, int start, int end, int dimPercent) {
        if (!on || !isNight(hour, start, end)) return 0f;
        return Math.max(0, Math.min(MAX_DIM, dimPercent)) / 100f;
    }
}
