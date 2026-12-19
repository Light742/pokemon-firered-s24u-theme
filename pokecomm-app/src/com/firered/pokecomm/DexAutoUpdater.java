package com.firered.pokecomm;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.ProgressBar;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Built-in DEX-OS Auto-Update Engine for Pokemon_FireRed_S24Ultra_AllInOne.apk.
 *
 * Host a simple update.json (auto-generated alongside every APK build) on GitHub Raw,
 * GitHub Pages, or any HTTPS server:
 *   {
 *     "versionCode": 8,
 *     "versionName": "3.2-DexOS-FireRed",
 *     "apkUrl": "https://.../Pokemon_FireRed_S24Ultra_AllInOne.apk",
 *     "releaseNotes": "• What's new...",
 *     "mandatory": false,
 *     "sha256": "..."
 *   }
 *
 * Automatically checks on app launch (with a 12-hour cooldown) and on demand,
 * notifies the user, downloads the APK with live progress, verifies SHA-256,
 * and launches Samsung / Android's native Package Installer to update in place!
 */
public final class DexAutoUpdater {

    // Live GitHub OTA Update Feed (Light742/pokemon-firered-s24u-theme)
    public static final String DEFAULT_UPDATE_JSON_URL =
        "https://raw.githubusercontent.com/Light742/pokemon-firered-s24u-theme/main/update.json";

    private static final long AUTO_CHECK_INTERVAL_MS = 12L * 3600L * 1000L;
    private static final String UPDATE_CHANNEL_ID = "pokecomm_dex_updates";
    private static final int UPDATE_NOTIF_ID = 7799;

    private static final ExecutorService NET_EXEC = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());

    public static final class UpdateInfo {
        public int versionCode;
        public String versionName;
        public String apkUrl;
        public String releaseNotes;
        public boolean mandatory;
        public String sha256;
    }

    public static long getCurrentVersionCode(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return pi.getLongVersionCode();
            }
            return pi.versionCode;
        } catch (Throwable ignored) {
            return 1L;
        }
    }

    public static String getCurrentVersionName(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName == null ? "3.1" : pi.versionName;
        } catch (Throwable ignored) {
            return "3.1";
        }
    }

    public static String getConfiguredUrl(Context ctx) {
        String saved = GbaPrefs.getUpdateJsonUrl(ctx);
        if (!TextUtils.isEmpty(saved)) return saved.trim();
        return DEFAULT_UPDATE_JSON_URL;
    }

    /**
     * Silent automatic check triggered when users open the app (throttled to once every 12h).
     */
    public static void checkAutomaticallyIfDue(final Activity activity) {
        String url = getConfiguredUrl(activity);
        if (TextUtils.isEmpty(url)) return;
        long now = System.currentTimeMillis();
        long last = GbaPrefs.getLastUpdateCheckMs(activity);
        if ((now - last) < AUTO_CHECK_INTERVAL_MS) return;
        GbaPrefs.setLastUpdateCheckMs(activity, now);
        checkForUpdate(activity, false);
    }

    /**
     * Checks the configured update.json URL and prompts the user if a newer versionCode exists.
     */
    public static void checkForUpdate(final Activity activity, final boolean userInitiated) {
        final String feedUrl = getConfiguredUrl(activity);
        if (TextUtils.isEmpty(feedUrl)) {
            if (userInitiated) {
                Toast.makeText(activity,
                    "Set your HTTPS update.json URL first (tap 'SET UPDATE URL') to enable live over-the-air updates!",
                    Toast.LENGTH_LONG).show();
            }
            return;
        }

        if (userInitiated) {
            Toast.makeText(activity, "Checking DEX-OS update server...", Toast.LENGTH_SHORT).show();
        }

        NET_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    String sep = feedUrl.contains("?") ? "&" : "?";
                    URL url = new URL(feedUrl + sep + "t=" + System.currentTimeMillis());
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(12000);
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("Accept", "application/json");
                    conn.setRequestProperty("Cache-Control", "no-cache");

                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 300) {
                        throw new Exception("HTTP " + code);
                    }

                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    br.close();

                    String rawJson = sb.toString().trim();
                    if (rawJson.startsWith("\uFEFF")) rawJson = rawJson.substring(1);
                    JSONObject json = new JSONObject(rawJson);
                    final UpdateInfo info = new UpdateInfo();
                    info.versionCode  = json.optInt("versionCode", 0);
                    info.versionName  = json.optString("versionName", "New Update");
                    info.apkUrl       = json.optString("apkUrl", "");
                    info.releaseNotes = json.optString("releaseNotes", "New Pokémon FireRed icons, theme improvements, and fixes!");
                    info.mandatory    = json.optBoolean("mandatory", false);
                    info.sha256       = json.optString("sha256", "").trim();

                    final long localCode = getCurrentVersionCode(activity);
                    GbaPrefs.setLastUpdateCheckMs(activity, System.currentTimeMillis());

                    UI.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activity.isFinishing()) return;
                            if (info.versionCode > localCode && !TextUtils.isEmpty(info.apkUrl)) {
                                postUpdateNotification(activity, info);
                                showUpdatePromptDialog(activity, info, false);
                            } else if (userInitiated) {
                                GbaSoundEngine.playMenuSelect(activity);
                                Toast.makeText(activity,
                                    "You're up to date! (v" + getCurrentVersionName(activity) + " • Build #" + localCode + ")",
                                    Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                } catch (final Throwable e) {
                    if (userInitiated) {
                        UI.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!activity.isFinishing()) {
                                    Toast.makeText(activity, "Update check failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        });
    }

    /**
     * Shows a live demo preview of the exact Update Request dialog your users will see.
     */
    public static void showDemoUpdatePrompt(Activity activity) {
        UpdateInfo demo = new UpdateInfo();
        demo.versionCode = (int) getCurrentVersionCode(activity) + 1;
        demo.versionName = "3.2-DexOS-FireRed (Preview)";
        demo.apkUrl = "";
        demo.releaseNotes = "• New Gen 1 Pokémon Icons & Quick Panel Tiles\n• Improved Charmander Status Bar Battery\n• DEX-OS v5.2 Messenger & Contacts Upgrades\n\n(This is a live preview of what your users see when you publish a newer update.json!)";
        demo.mandatory = false;
        showUpdatePromptDialog(activity, demo, true);
    }

    public static void showUpdatePromptDialog(final Activity activity, final UpdateInfo info, final boolean isPreview) {
        GbaSoundEngine.playReceiveChime(activity);
        String msg = "Installed: v" + getCurrentVersionName(activity) + " (Build #" + getCurrentVersionCode(activity) + ")\n"
            + "Available: v" + info.versionName + " (Build #" + info.versionCode + ")\n\n"
            + "WHAT'S NEW:\n" + info.releaseNotes;

        AlertDialog.Builder b = new AlertDialog.Builder(activity)
            .setTitle("⚡ DEX-OS UPDATE AVAILABLE")
            .setMessage(msg)
            .setCancelable(!info.mandatory)
            .setPositiveButton("DOWNLOAD & INSTALL", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    GbaSoundEngine.playMenuSelect(activity);
                    if (isPreview) {
                        Toast.makeText(activity, "Preview confirmed! Host update.json + APK on GitHub Releases and paste the URL in Step 6.", Toast.LENGTH_LONG).show();
                    } else {
                        downloadAndInstall(activity, info);
                    }
                }
            });

        if (!info.mandatory) {
            b.setNegativeButton("LATER", null);
        }
        b.show();
    }

    private static void downloadAndInstall(final Activity activity, final UpdateInfo info) {
        // Ensure user has allowed this app to launch the Android Package Installer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(activity,
                "Allow 'Install unknown apps' for Pokédex Messenger, then tap Download & Install again!",
                Toast.LENGTH_LONG).show();
            Intent perm = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(perm);
            return;
        }

        int pad = Math.round(20f * activity.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        final TextView statusTv = new TextView(activity);
        statusTv.setText("Connecting to DEX-OS server...");
        box.addView(statusTv);

        final ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setIndeterminate(true);
        box.addView(pb);

        final AlertDialog progressDlg = new AlertDialog.Builder(activity)
            .setTitle("DOWNLOADING v" + info.versionName)
            .setView(box)
            .setCancelable(false)
            .create();
        progressDlg.show();

        NET_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(info.apkUrl);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(30000);
                    conn.setInstanceFollowRedirects(true);
                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 300) throw new Exception("HTTP " + code);

                    final long total = conn.getContentLengthLong();
                    File outFile = ApkFileProvider.getUpdateApkFile(activity);
                    if (outFile.exists()) outFile.delete();

                    MessageDigest sha = MessageDigest.getInstance("SHA-256");
                    InputStream is = conn.getInputStream();
                    FileOutputStream fos = new FileOutputStream(outFile);

                    byte[] buf = new byte[16384];
                    long downloaded = 0;
                    int n;
                    while ((n = is.read(buf)) != -1) {
                        fos.write(buf, 0, n);
                        sha.update(buf, 0, n);
                        downloaded += n;
                        final long dNow = downloaded;
                        UI.post(new Runnable() {
                            @Override
                            public void run() {
                                if (total > 0) {
                                    int pct = (int) Math.min(100, (dNow * 100L) / total);
                                    pb.setIndeterminate(false);
                                    pb.setProgress(pct);
                                    statusTv.setText(String.format(Locale.US, "Downloading update... %d%% (%.2f MB)", pct, dNow / (1024f * 1024f)));
                                } else {
                                    statusTv.setText(String.format(Locale.US, "Downloading update... %.2f MB", dNow / (1024f * 1024f)));
                                }
                            }
                        });
                    }
                    fos.flush();
                    fos.close();
                    is.close();

                    // Optional SHA-256 verification
                    if (!TextUtils.isEmpty(info.sha256)) {
                        byte[] digest = sha.digest();
                        StringBuilder hex = new StringBuilder();
                        for (byte b : digest) hex.append(String.format(Locale.US, "%02x", b & 0xFF));
                        if (!hex.toString().equalsIgnoreCase(info.sha256)) {
                            outFile.delete();
                            throw new SecurityException("SHA-256 checksum mismatch! Update aborted for safety.");
                        }
                    }

                    UI.post(new Runnable() {
                        @Override
                        public void run() {
                            progressDlg.dismiss();
                            launchApkInstaller(activity);
                        }
                    });
                } catch (final Throwable e) {
                    UI.post(new Runnable() {
                        @Override
                        public void run() {
                            progressDlg.dismiss();
                            Toast.makeText(activity, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        });
    }

    private static void launchApkInstaller(Activity activity) {
        try {
            Uri apkUri = ApkFileProvider.getUpdateApkUri();
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(apkUri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(install);
        } catch (Throwable e) {
            Toast.makeText(activity, "Installer launch failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static void postUpdateNotification(Context ctx, UpdateInfo info) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    "DEX-OS App Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                );
                ch.setDescription("Notifies when a new Pokémon FireRed Theme Pack APK update is ready");
                nm.createNotificationChannel(ch);
            }

            Intent open = new Intent(ctx, ThemeSetupActivity.class);
            open.putExtra("trigger_update_check", true);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(ctx, UPDATE_NOTIF_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder nb = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(ctx, UPDATE_CHANNEL_ID)
                : new Notification.Builder(ctx);

            nb.setSmallIcon(R.drawable.spr_pokeball)
              .setContentTitle("FireRed Theme Update Available: v" + info.versionName)
              .setContentText("Tap to download & install the latest DEX-OS update")
              .setAutoCancel(true)
              .setContentIntent(pi);

            nm.notify(UPDATE_NOTIF_ID, nb.build());
        } catch (Throwable ignored) {
        }
    }
}
