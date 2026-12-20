package com.firered.pokecomm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;

/**
 * Shared battery & charging state monitor for WallpaperService, DreamService, and preview UI.
 * Emits (level, isCharging) immediately from sticky ACTION_BATTERY_CHANGED and on every update.
 */
public final class BatteryStateMonitor {

    public interface Listener {
        void onBatteryChanged(int level, boolean isCharging);
    }

    private final Context appContext;
    private final Listener listener;
    private boolean registered = false;
    private int lastLevel = 50;
    private boolean lastCharging = false;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String act = intent.getAction();
            if (Intent.ACTION_POWER_CONNECTED.equals(act)) {
                lastCharging = true;
                emit(lastLevel, true);
            } else if (Intent.ACTION_POWER_DISCONNECTED.equals(act)) {
                lastCharging = false;
                emit(lastLevel, false);
            } else if (Intent.ACTION_BATTERY_CHANGED.equals(act)) {
                parseBatteryIntent(intent);
            }
        }
    };

    public BatteryStateMonitor(Context ctx, Listener listener) {
        this.appContext = ctx.getApplicationContext();
        this.listener = listener;
    }

    public void start() {
        if (registered) return;
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);

        Intent sticky;
        if (Build.VERSION.SDK_INT >= 33) {
            sticky = appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            sticky = appContext.registerReceiver(receiver, filter);
        }
        registered = true;
        if (sticky != null) {
            parseBatteryIntent(sticky);
        }
    }

    public void stop() {
        if (!registered) return;
        try {
            appContext.unregisterReceiver(receiver);
        } catch (Throwable ignored) {}
        registered = false;
    }

    private void parseBatteryIntent(Intent intent) {
        int rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = (rawLevel >= 0 && scale > 0) ? Math.round((rawLevel * 100f) / scale) : lastLevel;
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL
                || plugged != 0;
        lastLevel = Math.max(0, Math.min(100, pct));
        lastCharging = charging;
        emit(lastLevel, lastCharging);
    }

    private void emit(int level, boolean charging) {
        if (listener != null) listener.onBatteryChanged(level, charging);
    }
}
