package com.firered.pokecomm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.widget.RemoteViews;

import java.util.Locale;

/**
 * Lightweight Foreground Service that keeps the live Charmander Horizontal Battery
 * directly in the Galaxy S24 Ultra top Notification Bar & Notification Shade.
 */
public class CharmanderBatteryService extends Service {

    public static final String CHANNEL_ID = "charmander_battery_bar";
    private static final int NOTIF_ID = 7704;

    private int lastLevel = -1;
    private boolean lastCharging = false;
    private int lastStyle = -1;
    private boolean receiverRegistered = false;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = (level >= 0 && scale > 0) ? Math.max(0, Math.min(100, (level * 100) / scale)) : CharmanderBatteryRenderer.getLiveBatteryLevel(context);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean charging = (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
            float tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) / 10f;
            int style = GbaPrefs.getNotifBatteryStyle(context);

            if (pct != lastLevel || charging != lastCharging || style != lastStyle) {
                lastLevel = pct;
                lastCharging = charging;
                lastStyle = style;
                postNotification(pct, charging, tempC, style);
            }
        }
    };

    public static void start(Context ctx) {
        GbaPrefs.setNotifBatteryEnabled(ctx, true);
        Intent i = new Intent(ctx, CharmanderBatteryService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
    }

    public static void stop(Context ctx) {
        GbaPrefs.setNotifBatteryEnabled(ctx, false);
        ctx.stopService(new Intent(ctx, CharmanderBatteryService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        ensureChannel();

        int pct = CharmanderBatteryRenderer.getLiveBatteryLevel(this);
        boolean charging = CharmanderBatteryRenderer.isCharging(this);
        float tempC = CharmanderBatteryRenderer.getTemperatureC(this);
        int style = GbaPrefs.getNotifBatteryStyle(this);

        lastLevel = pct;
        lastCharging = charging;
        lastStyle = style;

        Notification notif = buildNotification(pct, charging, tempC, style);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }

        if (!receiverRegistered) {
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(batteryReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(batteryReceiver, f);
            }
            receiverRegistered = true;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (receiverRegistered) {
            try {
                unregisterReceiver(batteryReceiver);
            } catch (Throwable ignored) {
            }
            receiverRegistered = false;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "Charmander Notification Bar Battery",
                NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Live FireRed Charmander battery level & percentage in the notification bar");
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
    }

    private void postNotification(int pct, boolean charging, float tempC, int style) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(NOTIF_ID, buildNotification(pct, charging, tempC, style));
        }
    }

    private Notification buildNotification(int pct, boolean charging, float tempC, int style) {
        Bitmap smallBmp = CharmanderBatteryRenderer.renderStatusBarIcon(pct, charging, style);
        Bitmap fullBmp = CharmanderBatteryRenderer.renderFullColorBattery(this, pct, charging);

        RemoteViews rv = new RemoteViews(getPackageName(), R.layout.notif_charmander_battery);
        if (fullBmp != null) {
            rv.setImageViewBitmap(R.id.notif_charmander_img, fullBmp);
        }
        rv.setTextViewText(R.id.notif_title, "CHARMANDER BATTERY • " + pct + "%" + (charging ? " ⚡" : ""));

        String flameStatus;
        if (charging) flameStatus = "CHARGING FLAME";
        else if (pct >= 80) flameStatus = "TAIL FLAME BLAZING";
        else if (pct >= 40) flameStatus = "TAIL FLAME STEADY";
        else if (pct >= 20) flameStatus = "FLAME GETTING LOW";
        else flameStatus = "HEAL AT POKé CENTER!";

        rv.setTextViewText(R.id.notif_subtitle,
            String.format(Locale.US, "%s • %.1f°C", flameStatus, tempC));

        Intent tap = new Intent(this, ThemeSetupActivity.class);
        tap.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
            this,
            NOTIF_ID,
            tap,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder nb = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);

        nb.setSmallIcon(Icon.createWithBitmap(smallBmp))
          .setContentTitle("Charmander Battery • " + pct + "%")
          .setContentText(flameStatus)
          .setOngoing(true)
          .setOnlyAlertOnce(true)
          .setShowWhen(false)
          .setVisibility(Notification.VISIBILITY_PUBLIC)
          .setCustomContentView(rv)
          .setCustomBigContentView(rv)
          .setContentIntent(pi);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            nb.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return nb.build();
    }
}
