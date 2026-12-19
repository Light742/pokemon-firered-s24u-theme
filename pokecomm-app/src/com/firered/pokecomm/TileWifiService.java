package com.firered.pokecomm;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Magnemite — Wi-Fi & Internet Panel!
 */
public class TileWifiService extends BaseQuickTileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        boolean wifiOn = isWifiActive();
        updateTileState(
            wifiOn ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE,
            "Wi-Fi",
            wifiOn ? "Magnemite ON" : "Magnemite"
        );
    }

    @Override
    public void onClick() {
        super.onClick();
        GbaSoundEngine.playCursorMove(this);
        Intent intent = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ? new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            : new Intent(Settings.ACTION_WIFI_SETTINGS);
        launchSettingsPanel(intent, 301);
    }

    private boolean isWifiActive() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network n = cm.getActiveNetwork();
                if (n != null) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                    return nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
