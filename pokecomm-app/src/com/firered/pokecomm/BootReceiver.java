package com.firered.pokecomm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) && GbaPrefs.isNotifBatteryEnabled(context)) {
            try {
                CharmanderBatteryService.start(context);
            } catch (Throwable ignored) {
            }
        }
    }
}
