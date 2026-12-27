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
 * Automatic updates (Launcher settings, on by default): at most once a day, when Home comes to the front, the latest
 * Release is checked; a newer one is downloaded and verified in the background exactly as the Update screen does (Ota),
 * then Android's installer opens over Home. Android 11 lets no ordinary app install without that one confirmation, so the
 * person presses OK once. It never opens over an app: a download that ends while something else is on screen waits for
 * the next return to Home. Nothing runs while Home is away, and nothing at all when it is switched off.
 */
final class AutoUpdate {
    static final String KEY = "auto_update";
    private static final String CHECKED_KEY = "auto_update_checked_ms";
    private static final String TOLD_KEY = "auto_update_permission_told";
    static final long INTERVAL_MS = 24 * 60 * 60_000L;
    /** After a check that failed: often the first Home of the day, before Wi-Fi is back. */
    private static final long RETRY_MS = 30 * 60_000L;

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

    static boolean enabled(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getBoolean(KEY, true);
    }

    /** Switching it on checks at the next return to Home, rather than up to a day after the last check. */
    static void setEnabled(Context ctx, boolean on) {
        SharedPreferences.Editor edit = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY, on);
        if (on) edit.remove(CHECKED_KEY);
        edit.apply();
    }

    /** A check is due: never done, a day has passed, or the clock went back past the last one. */
    static boolean due(long lastMs, long nowMs) {
        return lastMs <= 0 || nowMs < lastMs || nowMs - lastMs >= INTERVAL_MS;
    }

    /** Home is on screen: offer an APK that is ready, else check if a day has passed. */
    void onHomeShown() {
        shown = true;
        if (!enabled(home)) return;
        if (ready != null) {
            offer();
            return;
        }
        long now = System.currentTimeMillis();
        if (busy || !due(prefs.getLong(CHECKED_KEY, 0), now)) return;
        // Stamped before the check, so a crash costs one try a day, never a loop.
        prefs.edit().putLong(CHECKED_KEY, now).apply();
        busy = true;
        Context app = home.getApplicationContext();
        try {
            io.execute(() -> {
                File apk = null;
                String name = null;
                boolean failed = false;
                try {
                    Ota.Release release = Ota.latest();
                    if (release.versionCode > Ota.installedVersionCode(app)) {
                        apk = Ota.download(app, release, null);
                        name = release.name;
                    }
                } catch (java.io.IOException noNetwork) {
                    failed = true;   // again in a while
                } catch (Exception ignored) {
                    // GitHub refuses, or a Release that fails a check: nothing is installed; tomorrow again.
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
        if (home.isFinishing() || home.isDestroyed() || !enabled(home)) return;
        prefs.edit().putLong(CHECKED_KEY, System.currentTimeMillis()).apply();
        File apk = ready;
        String name = readyName;
        if (apk == null || !apk.isFile()) {
            ready = null;
            return;
        }
        if (!Ota.canInstall(home)) {
            // Kept for the Update screen, which leads to the permission; said once per version, not on every Home.
            if (!name.equals(prefs.getString(TOLD_KEY, ""))) {
                prefs.edit().putString(TOLD_KEY, name).apply();
                Toast.makeText(home, home.getString(R.string.auto_update_permission, name), Toast.LENGTH_LONG).show();
            }
            ready = null;
            return;
        }
        ready = null;
        try {
            Toast.makeText(home, home.getString(R.string.auto_update_ready, name), Toast.LENGTH_LONG).show();
            home.startActivity(Ota.installIntent(home, apk));
        } catch (RuntimeException e) {
            // No installer answered: the Update screen still has the APK and its own way to the installer.
        }
    }
}
