package com.gathin.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The Update screen in Launcher settings: checks the latest Release, then downloads, verifies and opens Android's
 * installer when OK is pressed (Ota does the work). AutoUpdate does the same once a day without this screen.
 */
public final class UpdateActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView status;
    private TextView action;
    private ProgressBar progress;
    private Ota.Release release;
    /** Opened by "Install 3.6.2": OK was pressed already, so the download starts as soon as the check agrees. */
    static final String EXTRA_INSTALL = "com.gathin.tvhome.extra.INSTALL_UPDATE";
    private boolean installNow;
    private boolean waitingForInstallPermission;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        float dp = getResources().getDisplayMetrics().density;
        root.setPadding(Math.round(64 * dp), Math.round(36 * dp), Math.round(64 * dp), Math.round(36 * dp));
        root.setClipToPadding(false);
        LightField.behind(root, LauncherSettingsActivity.SETTINGS_COLOR);

        TextView title = label("Mise à jour CleanYourTV", 42, getColor(R.color.settings_title));
        root.addView(title);
        status = label("Vérification des mises à jour…", 18, getColor(R.color.settings_hint));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = Math.round(24 * dp);
        root.addView(status, statusParams);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.settings_accent)));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.settings_hint)));
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, -2);
        progressParams.topMargin = Math.round(20 * dp);
        root.addView(progress, progressParams);

        action = label("Rechercher à nouveau", 20, getColor(R.color.settings_row_text));
        action.setFocusable(true);
        action.setClickable(true);
        // The launcher settings' white focus pill: without it nothing on screen showed that OK would press this.
        action.setBackgroundResource(R.drawable.settings_choice_bg);
        action.setTextColor(getColorStateList(R.color.settings_choice_text));
        action.setPadding(Math.round(28 * dp), Math.round(18 * dp), Math.round(28 * dp), Math.round(18 * dp));
        action.setStateListAnimator(android.animation.AnimatorInflater.loadStateListAnimator(this, R.animator.settings_lift));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-2, -2);
        actionParams.topMargin = Math.round(28 * dp);
        root.addView(action, actionParams);
        action.setOnClickListener(v -> checkRelease());
        setContentView(root);
        // Android may stop the app while the permission is being given: go on from there, not from the start.
        waitingForInstallPermission = state != null && state.getBoolean(WAITING) && Ota.apkFile(this).isFile();
        installNow = state == null && getIntent().getBooleanExtra(EXTRA_INSTALL, false);
        if (!waitingForInstallPermission) checkRelease();
    }

    private static final String WAITING = "waiting_for_permission";

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(WAITING, waitingForInstallPermission);
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTypeface(UiFont.get(this, size > 18 ? R.string.font_medium : R.string.font_regular));
        view.setTextColor(color);
        return view;
    }

    /** The button ready for the remote again: enabled, focused (a disabled view loses focus), with this text. */
    private void ready(String text, View.OnClickListener onClick) {
        action.setText(text);
        action.setOnClickListener(onClick);
        action.setEnabled(true);
        action.requestFocus();
    }

    private void checkRelease() {
        action.setEnabled(false);
        status.setText("Recherche de la dernière version stable…");
        progress.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                Ota.Release found = AutoUpdate.look(this);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    release = found;
                    boolean install = installNow;
                    installNow = false;
                    long installed = Ota.installedVersionCode(this);
                    if (found.versionCode <= installed) {
                        status.setText("Aucune mise à jour disponible. Version installée : "
                                + Ota.installedVersionName(this) + " (" + installed + ").");
                        ready("Rechercher à nouveau", v -> checkRelease());
                    } else {
                        status.setText("Version disponible : " + AutoUpdate.plainName(found.name)
                                + "\nVersion installée : " + Ota.installedVersionName(this)
                                + (install ? "" : "\n\nAppuyer sur OK pour télécharger."));
                        ready("Télécharger et installer", v -> downloadAndInstall());
                        if (install) downloadAndInstall();
                    }
                });
            } catch (Exception e) {
                showError("Vérification impossible : " + e.getMessage());
            }
        });
    }

    private void downloadAndInstall() {
        final Ota.Release target = release;
        if (target == null) {
            checkRelease();
            return;
        }
        action.setEnabled(false);
        action.setText("Téléchargement…");
        progress.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                File apk = Ota.download(this, target, percent -> runOnUiThread(() -> progress.setProgress(percent)));
                runOnUiThread(() -> launchInstaller(apk));
            } catch (Exception e) {
                showError("Mise à jour interrompue : " + e.getMessage());
            }
        });
    }

    private void launchInstaller(File apk) {
        if (isDestroyed()) return;
        if (!resumed) {   // another app is in front: not over it
            later = apk;
            return;
        }
        try {
            if (!Ota.canInstall(this)) {
                openInstallPermissionSettings();
                return;
            }
            startActivity(Ota.installIntent(this, apk));
            status.setText("APK vérifié. Confirme l'installation dans l'installateur Android.");
            ready("Terminé", v -> finish());
        } catch (Exception e) {
            showError("Impossible d'ouvrir l'installateur : " + e.getMessage());
        }
    }

    private void openInstallPermissionSettings() {
        waitingForInstallPermission = true;
        status.setText("Autorise CleanYourTV à installer des applications. Active « Autoriser depuis cette source », puis reviens ici.");
        ready("Ouvrir les paramètres d'installation", v -> openInstallPermissionSettings());
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception fallbackError) {
                waitingForInstallPermission = false;
                showError("Impossible d'ouvrir les paramètres d'autorisation : " + fallbackError.getMessage());
            }
        }
    }

    /** The checked APK, if one is waiting; else an error that sends the person back to a fresh check. */
    private void installDownloaded() {
        File apk = Ota.apkFile(this);
        if (apk.isFile()) launchInstaller(apk);
        else showError("APK téléchargé introuvable. Relance la mise à jour.");
    }

    private void checkInstallPermissionAfterReturn() {
        // Some Android TV vendor settings screens update the install app-op just after onResume().
        // Recheck after a short delay instead of treating the first stale value as a denial.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (Ota.canInstall(this)) {
                installDownloaded();
            } else {
                status.setText("Android indique toujours que l'installation depuis cette source est désactivée. Active l'autorisation pour CleanYourTV, puis appuie sur le bouton ci-dessous.");
                ready("Vérifier à nouveau", v -> {
                    if (Ota.canInstall(this)) installDownloaded();
                    else openInstallPermissionSettings();
                });
            }
        }, 1000);
    }

    private void showError(String message) {
        runOnUiThread(() -> {
            if (isDestroyed()) return;
            status.setText(message);
            progress.setVisibility(View.GONE);
            ready("Réessayer", v -> checkRelease());
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private boolean resumed;
    /** Downloaded while another app was in front. */
    private File later;

    @Override protected void onPause() {
        super.onPause();
        resumed = false;
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (later != null) {
            File apk = later;
            later = null;
            launchInstaller(apk);
            return;
        }
        if (waitingForInstallPermission) {
            waitingForInstallPermission = false;
            checkInstallPermissionAfterReturn();
        }
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
