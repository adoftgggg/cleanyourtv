package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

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

/**
 * This fork's updates, shared by the Update screen (UpdateActivity) and the daily check (AutoUpdate): the latest stable
 * GitHub Release, its APK downloaded and checked against the Release's SHA-256, then its signer (this fork's certificate
 * only), its package and its versionCode before Android's installer is opened. Every network call blocks: call them off
 * the main thread. Errors are exceptions whose message is shown as is, in French like the rest of this screen.
 */
final class Ota {
    static final String RELEASE_API = "https://api.github.com/repos/adoftgggg/cleanyourtv/releases/latest";
    static final String EXPECTED_CERT = "87641a43f3840a667fae1f5fa5ff7a45b25a159886cad429b0416085c5630771";
    private static final Pattern VERSION_CODE = Pattern.compile("(?i)\\bversionCode\\s*[:=]?\\s*(\\d+)\\b");

    private Ota() {
    }

    /** A stable Release with an APK and its SHA-256 file. */
    static final class Release {
        final String name, apkUrl, checksumUrl;
        final long versionCode;

        Release(String name, String apkUrl, String checksumUrl, long versionCode) {
            this.name = name;
            this.apkUrl = apkUrl;
            this.checksumUrl = checksumUrl;
            this.versionCode = versionCode;
        }
    }

    interface Progress {
        void percent(int value);
    }

    /** The latest stable Release; throws when it is a draft or prerelease, lacks a file, or states no versionCode. */
    static Release latest() throws Exception {
        JSONObject release = new JSONObject(request(RELEASE_API));
        if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false))
            throw new Exception("La dernière Release n'est pas une version stable.");
        JSONArray assets = release.getJSONArray("assets");
        String apk = null, checksum = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            String name = asset.getString("name").toLowerCase(Locale.ROOT);
            if (name.endsWith(".apk")) apk = asset.getString("browser_download_url");
            if (name.endsWith(".apk.sha256") || name.equals("sha256.txt")) checksum = asset.getString("browser_download_url");
        }
        if (apk == null || checksum == null) throw new Exception("Release incomplète : APK ou fichier SHA-256 absent.");
        long code = releaseVersionCode(release.optString("body", ""));
        if (code < 0) {
            throw new Exception("Cette Release n'indique pas son numéro de version : sa description doit "
                    + "contenir une ligne « versionCode: N ». Rien n'a été téléchargé.");
        }
        return new Release(release.optString("name", release.getString("tag_name")), apk, checksum, code);
    }

    /**
     * Downloads the Release's APK into the app's cache and checks it (SHA-256, signer, package, versionCode); returns the
     * checked file, or throws and leaves nothing behind. One at a time, and the file only gets its name once it is
     * checked: the daily check and the Update screen may both ask.
     */
    static synchronized File download(Context ctx, Release release, Progress progress) throws Exception {
        // Said before anything is fetched: an older Android could never pass verify().
        if (Build.VERSION.SDK_INT < 28) throw new Exception("Vérification de signature non prise en charge sur Android antérieur à 9.");
        File part = null;
        try {
            String checksum = parseChecksum(request(release.checksumUrl));
            if (checksum == null) throw new Exception("Format SHA-256 invalide.");
            File apk = apkFile(ctx), dir = apk.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) throw new Exception("Impossible de créer le cache OTA.");
            if (apk.isFile() && checksum.equals(sha256(apk))) {   // fetched before, by a Home rebuilt since
                verify(ctx, apk);
                return apk;
            }
            part = new File(dir, "download.part");
            HttpURLConnection c = (HttpURLConnection) new URL(release.apkUrl).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "CleanYourTV-OTA");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try {
                int response = c.getResponseCode();
                if (response != 200) throw new Exception("Téléchargement HTTP " + response);
                int total = c.getContentLength();
                try (InputStream in = new BufferedInputStream(c.getInputStream());
                     FileOutputStream out = new FileOutputStream(part)) {
                    byte[] buffer = new byte[32768];
                    long done = 0;
                    int lastPercent = -1;
                    for (int count; (count = in.read(buffer)) != -1; ) {
                        digest.update(buffer, 0, count);
                        out.write(buffer, 0, count);
                        done += count;
                        int percent = total > 0 ? (int) (done * 100 / total) : 0;
                        if (progress != null && percent != lastPercent) progress.percent(lastPercent = percent);
                    }
                }
            } finally {
                c.disconnect();
            }
            if (!toHex(digest.digest()).equals(checksum)) throw new Exception("Échec de vérification SHA-256.");
            verify(ctx, part);
            if (!part.renameTo(apk)) throw new Exception("Impossible d'enregistrer l'APK.");
            return apk;
        } catch (Exception e) {
            if (part != null) part.delete();
            throw e;
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[32768];
            for (int n; (n = in.read(buffer)) != -1; ) digest.update(buffer, 0, n);
        }
        return toHex(digest.digest());
    }

    /** Exactly one signer with this fork's certificate, this package, and a versionCode above the installed one. */
    static void verify(Context ctx, File apk) throws Exception {
        if (Build.VERSION.SDK_INT < 28) {
            throw new Exception("Vérification de signature non prise en charge sur Android antérieur à 9.");
        }
        PackageInfo downloaded = ctx.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),
                PackageManager.GET_SIGNING_CERTIFICATES);
        if (downloaded == null || downloaded.signingInfo == null) throw new Exception("Signature APK illisible.");
        // An APK signed by anyone else, or by several signers, is refused.
        android.content.pm.Signature[] signers = downloaded.signingInfo.getApkContentsSigners();
        if (signers == null || signers.length != 1
                || !EXPECTED_CERT.equals(toHex(MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray()))))
            throw new Exception("Certificat de signature non reconnu.");
        if (!ctx.getPackageName().equals(downloaded.packageName))
            throw new Exception("Identifiant d'application incorrect.");
        if (downloaded.getLongVersionCode() <= installedVersionCode(ctx))
            throw new Exception("Le numéro de version n'est pas supérieur à la version installée.");
    }

    /** Where the downloaded APK lives, in the app's cache (FileProvider path ota/, xml/ota_file_paths). */
    static File apkFile(Context ctx) {
        return new File(new File(ctx.getCacheDir(), "ota"), "cleanyourtv-update.apk");
    }

    /** False while Android forbids this app to install apps ("Install unknown apps"). */
    static boolean canInstall(Context ctx) {
        return ctx.getPackageManager().canRequestPackageInstalls();
    }

    /** Opens Android's installer on the checked APK; the person confirms there. */
    static Intent installIntent(Context ctx, File apk) {
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".ota.provider", apk);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        // CLEAR_TASK: an installer left on "App installed" would come back as it was, and the new version would never be offered.
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return intent;
    }

    static long installedVersionCode(Context ctx) {
        try {
            PackageInfo p = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    static String installedVersionName(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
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

    /** The lower-case hash at the start of a .sha256 file ("<hash>  app-release.apk"), or null if it is not one. */
    static String parseChecksum(String file) {
        if (file == null) return null;
        String first = file.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        return first.matches("[0-9a-f]{64}") ? first : null;
    }

    private static String request(String address) throws Exception {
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
            try (InputStream in = stream) {
                for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
            }
            if (code < 200 || code >= 300) throw new Exception("GitHub HTTP " + code);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    static String toHex(byte[] bytes) {
        StringBuilder s = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) s.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        return s.toString();
    }
}
