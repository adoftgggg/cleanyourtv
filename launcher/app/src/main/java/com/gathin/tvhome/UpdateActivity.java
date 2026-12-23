package com.gathin.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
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

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class UpdateActivity extends Activity {
    private static final String RELEASE_API =
            "https://api.github.com/repos/adoftgggg/cleanyourtv/releases/latest";
    private static final String EXPECTED_CERT =
            "87641a43f3840a667fae1f5fa5ff7a45b25a159886cad429b0416085c5630771";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView status;
    private TextView action;
    private ProgressBar progress;
    private String apkUrl;
    private String checksumUrl;
    private long remoteVersionCode;
    private String remoteVersionName;
    private boolean waitingForInstallPermission;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(64, 36, 64, 36);
        root.setBackgroundColor(0xFF101419);

        TextView title = label("Mise à jour CleanYourTV", 30, 0xFFFFFFFF);
        root.addView(title);
        status = label("Vérification des mises à jour…", 18, 0xFFACB8C1);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = 24;
        root.addView(status, statusParams);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, -2);
        progressParams.topMargin = 20;
        root.addView(progress, progressParams);

        action = label("Rechercher à nouveau", 20, 0xFFFFFFFF);
        action.setFocusable(true);
        action.setClickable(true);
        // The launcher settings' white focus pill: without it nothing on screen showed that OK would press this.
        action.setBackgroundResource(R.drawable.settings_choice_bg);
        action.setTextColor(getColorStateList(R.color.settings_choice_text));
        action.setPadding(28, 18, 28, 18);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-2, -2);
        actionParams.topMargin = 28;
        root.addView(action, actionParams);
        action.setOnClickListener(v -> checkRelease());
        setContentView(root);
        checkRelease();
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private void checkRelease() {
        action.setEnabled(false);
        status.setText("Recherche de la dernière version stable…");
        progress.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                JSONObject release = new JSONObject(request(RELEASE_API));
                if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false))
                    throw new Exception("La dernière Release n'est pas une version stable.");
                JSONArray assets = release.getJSONArray("assets");
                String foundApk = null, foundChecksum = null;
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.getJSONObject(i);
                    String name = asset.getString("name").toLowerCase(Locale.ROOT);
                    if (name.endsWith(".apk")) foundApk = asset.getString("browser_download_url");
                    if (name.endsWith(".apk.sha256") || name.equals("sha256.txt"))
                        foundChecksum = asset.getString("browser_download_url");
                }
                if (foundApk == null || foundChecksum == null)
                    throw new Exception("Release incomplète : APK ou fichier SHA-256 absent.");
                long code = releaseVersionCode(release.optString("body", ""));
                if (code < 0) {
                    throw new Exception("Cette Release n'indique pas son numéro de version : sa description doit "
                            + "contenir une ligne « versionCode: N ». Rien n'a été téléchargé.");
                }
                String name = release.optString("name", release.getString("tag_name"));
                apkUrl = foundApk;
                checksumUrl = foundChecksum;
                remoteVersionCode = code;
                remoteVersionName = name;
                runOnUiThread(() -> {
                    action.setEnabled(true);
                    action.requestFocus();   // a disabled view loses focus; give it back to the remote
                    if (remoteVersionCode <= installedVersionCode()) {
                        status.setText("Aucune mise à jour disponible. Version installée : "
                                + installedVersionName() + " (" + installedVersionCode() + ").");
                        action.setText("Rechercher à nouveau");
                    } else {
                        status.setText("Version disponible : " + remoteVersionName
                                + "\nVersion installée : " + installedVersionName()
                                + "\n\nAppuyer sur OK pour télécharger.");
                        action.setText("Télécharger et installer");
                        action.setOnClickListener(v -> downloadAndInstall());
                    }
                });
            } catch (Exception e) {
                showError("Vérification impossible : " + e.getMessage());
            }
        });
    }

    /**
     * The versionCode a Release states in its description: "versionCode: 21", "versionCode=21" or "versionCode 21" (the
     * separator is optional, since a release once shipped with a space only and every box refused it); -1 when absent.
     */
    static long releaseVersionCode(String body) {
        Matcher m = VERSION_CODE.matcher(body == null ? "" : body);
        if (!m.find()) return -1;
        try {
            return Long.parseLong(m.group(1));
        } catch (NumberFormatException tooLong) {
            return -1;
        }
    }

    private static final Pattern VERSION_CODE = Pattern.compile("(?i)\\bversionCode\\s*[:=]?\\s*(\\d+)\\b");

    /** The lower-case hash at the start of a .sha256 file ("<hash>  app-release.apk"), or null if it is not one. */
    static String parseChecksum(String file) {
        if (file == null) return null;
        String first = file.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        return first.matches("[0-9a-f]{64}") ? first : null;
    }

    private long installedVersionCode() {
        try {
            PackageInfo p = getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
        } catch (Exception e) { return 0; }
    }

    private String installedVersionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    private void downloadAndInstall() {
        action.setEnabled(false);
        action.setText("Téléchargement…");
        progress.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            File apk = null;
            try {
                String checksum = parseChecksum(request(checksumUrl));
                if (checksum == null) throw new Exception("Format SHA-256 invalide.");
                File dir = new File(getCacheDir(), "ota");
                if (!dir.exists() && !dir.mkdirs()) throw new Exception("Impossible de créer le cache OTA.");
                apk = new File(dir, "cleanyourtv-update.apk");
                HttpURLConnection c = (HttpURLConnection) new URL(apkUrl).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setInstanceFollowRedirects(true);
                c.setRequestProperty("User-Agent", "CleanYourTV-OTA");
                int response = c.getResponseCode();
                if (response != 200) throw new Exception("Téléchargement HTTP " + response);
                int total = c.getContentLength();
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = new BufferedInputStream(c.getInputStream());
                     FileOutputStream out = new FileOutputStream(apk)) {
                    byte[] buffer = new byte[32768];
                    int count, done = 0;
                    while ((count = in.read(buffer)) != -1) {
                        digest.update(buffer, 0, count);
                        out.write(buffer, 0, count);
                        done += count;
                        final int percent = total > 0 ? (int) (done * 100L / total) : 0;
                        runOnUiThread(() -> progress.setProgress(percent));
                    }
                } finally { c.disconnect(); }
                String actual = toHex(digest.digest());
                if (!actual.equals(checksum)) throw new Exception("Échec de vérification SHA-256.");
                verifyApkCertificate(apk);
                File finalApk = apk;
                runOnUiThread(() -> launchInstaller(finalApk));
            } catch (Exception e) {
                if (apk != null) apk.delete();
                showError("Mise à jour interrompue : " + e.getMessage());
            }
        });
    }

    private void verifyApkCertificate(File apk) throws Exception {
        if (Build.VERSION.SDK_INT < 28) {
            throw new Exception("Vérification de signature non prise en charge sur Android antérieur à 9.");
        }
        PackageInfo downloaded = getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),
                PackageManager.GET_SIGNING_CERTIFICATES);
        if (downloaded == null || downloaded.signingInfo == null) throw new Exception("Signature APK illisible.");
        // Exactly one signer, with this fork's certificate: an APK signed by anyone else, or by several, is refused.
        android.content.pm.Signature[] signers = downloaded.signingInfo.getApkContentsSigners();
        if (signers == null || signers.length != 1
                || !EXPECTED_CERT.equals(toHex(MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray()))))
            throw new Exception("Certificat de signature non reconnu.");
        if (!getPackageName().equals(downloaded.packageName))
            throw new Exception("Identifiant d'application incorrect.");
        long code = Build.VERSION.SDK_INT >= 28 ? downloaded.getLongVersionCode() : downloaded.versionCode;
        if (code <= installedVersionCode()) throw new Exception("Le numéro de version n'est pas supérieur à la version installée.");
    }

    private void launchInstaller(File apk) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                openInstallPermissionSettings();
                return;
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".ota.provider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
            status.setText("APK vérifié. Confirme l'installation dans l'installateur Android.");
            action.setText("Terminé");
            action.setEnabled(true);
            action.requestFocus();   // a disabled view loses focus; give it back to the remote
        } catch (Exception e) {
            showError("Impossible d'ouvrir l'installateur : " + e.getMessage());
        }
    }

    private void openInstallPermissionSettings() {
        waitingForInstallPermission = true;
        status.setText("Autorise CleanYourTV à installer des applications. Active « Autoriser depuis cette source », puis reviens ici.");
        action.setText("Ouvrir les paramètres d'installation");
        action.setEnabled(true);
        action.requestFocus();   // a disabled view loses focus; give it back to the remote
        action.setOnClickListener(v -> openInstallPermissionSettings());
        try {
            Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
            startActivity(settings);
        } catch (Exception e) {
            try {
                Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(details);
            } catch (Exception fallbackError) {
                waitingForInstallPermission = false;
                showError("Impossible d'ouvrir les paramètres d'autorisation : "
                        + fallbackError.getMessage());
            }
        }
    }

    private void checkInstallPermissionAfterReturn() {
        // Some Android TV vendor settings screens update the install app-op just after onResume().
        // Recheck after a short delay instead of treating the first stale value as a denial.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()) {
                File apk = new File(new File(getCacheDir(), "ota"), "cleanyourtv-update.apk");
                if (apk.isFile()) launchInstaller(apk);
                else showError("APK téléchargé introuvable. Relance la mise à jour.");
            } else {
                status.setText("Android indique toujours que l'installation depuis cette source est désactivée. Active l'autorisation pour CleanYourTV, puis appuie sur le bouton ci-dessous.");
                action.setText("Vérifier à nouveau");
                action.setEnabled(true);
                action.requestFocus();   // a disabled view loses focus; give it back to the remote
                action.setOnClickListener(v -> {
                    if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()) {
                        File apk = new File(new File(getCacheDir(), "ota"), "cleanyourtv-update.apk");
                        if (apk.isFile()) launchInstaller(apk);
                        else showError("APK téléchargé introuvable. Relance la mise à jour.");
                    } else {
                        openInstallPermissionSettings();
                    }
                });
            }
        }, 1000);
    }

    private String request(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        c.setRequestProperty("User-Agent", "CleanYourTV-OTA");
        try {
            int code = c.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            if (stream == null) throw new Exception("GitHub HTTP " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = stream.read(buffer)) != -1) out.write(buffer, 0, n);
            if (code < 200 || code >= 300) throw new Exception("GitHub HTTP " + code);
            return out.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    private String toHex(byte[] bytes) {
        StringBuilder s = new StringBuilder();
        for (byte b : bytes) s.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return s.toString();
    }

    private void showError(String message) {
        runOnUiThread(() -> {
            status.setText(message);
            action.setEnabled(true);
            action.requestFocus();   // a disabled view loses focus; give it back to the remote
            action.setText("Réessayer");
            action.setOnClickListener(v -> checkRelease());
            progress.setVisibility(View.GONE);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    @Override protected void onResume() {
        super.onResume();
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
