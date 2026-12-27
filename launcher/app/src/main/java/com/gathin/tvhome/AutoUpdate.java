package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.widget.Toast;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Automatic updates, always on: when Home first shows after a start, then at most once a day, the
 * latest Release is checked; a newer one is downloaded and verified in the background exactly as the Update screen does (Ota),
 * then Android's installer opens over Home. Android 11 lets no ordinary app install without that one confirmation, so the
 * person presses OK once. It never opens over an app: a download that ends while something else is on screen waits for
 * the next return to Home. Nothing runs while Home is away. What a check
 * found is kept for Launcher settings, whose left pane offers it (available).
 */
final class AutoUpdate {
    private static final String CHECKED_KEY = "auto_update_checked_ms";
    private static final String TOLD_KEY = "auto_update_permission_told";
    private static final String FOUND_CODE_KEY = "update_found_code", FOUND_NAME_KEY = "update_found_name";
    private static final String OFFERED_KEY = "update_offered_name", OFFERED_MS_KEY = "update_offered_ms";
    static final long INTERVAL_MS = 24 * 60 * 60_000L;
    /** After a check that failed: often the first Home of the day, before Wi-Fi is back. */
    private static final long RETRY_MS = 30 * 60_000L;

    /** Whether this run of the launcher has had an answer from GitHub yet: Home's first showing asks, whatever the hour. */
    private static volatile boolean asked;
    /** When GitHub last answered, on the clock that never jumps; Launcher settings does not ask again right after. */
    private static volatile long answeredAt;

    private final Activity home;
    private final Handler main;
    private final SharedPreferences prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private boolean shown;
    private boolean busy, closed;
    /** A checked APK and its version name, waiting for Home to be on screen. */
    private File ready;
    private String readyName;

    AutoUpdate(Activity home, Handler main) {
        this.home = home;
        this.main = main;
        prefs = home.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
    }

    /** The latest Release, asked now (not on the main thread) and remembered. */
    static Ota.Release look(Context ctx) throws Exception {
        Ota.Release release = Ota.latest();
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit()
                .putLong(FOUND_CODE_KEY, release.versionCode).putString(FOUND_NAME_KEY, release.name).apply();
        asked = true;
        answeredAt = android.os.SystemClock.elapsedRealtime();
        return release;
    }

    /** GitHub answered in the last ten minutes. */
    static boolean fresh() {
        return asked && android.os.SystemClock.elapsedRealtime() - answeredAt < 10 * 60_000L;
    }

    /** The newer version the last check found ("3.6.2"), or "" when this one is the latest known. */
    static String available(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        return newer(prefs.getLong(FOUND_CODE_KEY, 0), prefs.getString(FOUND_NAME_KEY, ""), Ota.installedVersionCode(ctx));
    }

    static String newer(long foundCode, String foundName, long installedCode) {
        return foundCode > installedCode ? plainName(foundName) : "";
    }

    /** A Release's name without the tag's v: "v3.6.2" is 3.6.2. */
    static String plainName(String name) {
        return name.trim().replaceFirst("^[vV](?=\\d)", "");
    }

    /** The network or the right time arrived: the first check, if it failed for want of them, goes again at once. */
    void retryNow() {
        if (shown && !asked) onHomeShown();
    }

    /** A check is due: never done, a day has passed, or the clock went back past the last one. */
    static boolean due(long lastMs, long nowMs) {
        return lastMs <= 0 || nowMs < lastMs || nowMs - lastMs >= INTERVAL_MS;
    }

    /** Home is on screen: offer an APK that is ready, else check if a day has passed. */
    void onHomeShown() {
        shown = true;
        if (ready != null) {
            offer();
            return;
        }
        long now = System.currentTimeMillis();
        if (busy || asked && !due(prefs.getLong(CHECKED_KEY, 0), now)) return;
        // Stamped before the check, so a crash costs one try per start, never more.
        prefs.edit().putLong(CHECKED_KEY, now).apply();
        busy = true;
        Context app = home.getApplicationContext();
        try {
            io.execute(() -> {
                File apk = null;
                String name = null;
                boolean failed = false;
                try {
                    Ota.Release release = look(app);
                    // Turned down today already: Launcher settings has it, the installer does not come back at each start.
                    boolean told = release.name.equals(prefs.getString(OFFERED_KEY, ""))
                            && !due(prefs.getLong(OFFERED_MS_KEY, 0), now);
                    if (release.versionCode > Ota.installedVersionCode(app) && !told) {
                        apk = Ota.download(app, release, null);
                        name = release.name;
                    }
                } catch (java.io.IOException noNetwork) {
                    failed = true;   // again in a while
                } catch (Exception ignored) {
                    // GitHub refuses, or a Release that fails a check: nothing is installed; tomorrow again.
                    asked = true;
                }
                File checked = apk;
                String checkedName = name;
                boolean retry = failed;
                main.post(() -> {
                    busy = false;
                    if (closed) return;
                    if (retry) prefs.edit().putLong(CHECKED_KEY, System.currentTimeMillis() - INTERVAL_MS + RETRY_MS).apply();
                    if (checked == null) return;
                    // Not done until it is offered: if Home is rebuilt or killed first, the next one checks again.
                    prefs.edit().remove(CHECKED_KEY).apply();
                    ready = checked;
                    readyName = checkedName;
                    if (shown) offer();
                });
            });
        } catch (RejectedExecutionException shutDown) {
            busy = false;
        }
    }

    void onHomeHidden() {
        shown = false;
    }

    void shutdown() {
        shown = false;
        closed = true;
        if (busy) prefs.edit().remove(CHECKED_KEY).apply();
        io.shutdownNow();
    }

    /** Opens the installer on the checked APK, once; without the install permission, says where to allow it, once. */
    private void offer() {
        if (home.isFinishing() || home.isDestroyed()) return;
        File apk = ready;
        String name = readyName;
        long now = System.currentTimeMillis();
        prefs.edit().putLong(CHECKED_KEY, now).apply();
        if (apk == null || !apk.isFile()) {
            ready = null;
            return;
        }
        prefs.edit().putString(OFFERED_KEY, name).putLong(OFFERED_MS_KEY, now).apply();
        if (!Ota.canInstall(home)) {
            // Kept for the Update screen, which leads to the permission; said once per version, not on every Home.
            if (!name.equals(prefs.getString(TOLD_KEY, ""))) {
                prefs.edit().putString(TOLD_KEY, name).apply();
                Toast.makeText(home, home.getString(R.string.auto_update_permission, plainName(name)), Toast.LENGTH_LONG).show();
            }
            ready = null;
            return;
        }
        ready = null;
        try {
            Toast.makeText(home, home.getString(R.string.auto_update_ready, plainName(name)), Toast.LENGTH_LONG).show();
            home.startActivity(Ota.installIntent(home, apk));
        } catch (RuntimeException e) {
            // No installer answered: the Update screen still has the APK and its own way to the installer.
        }
    }
}
