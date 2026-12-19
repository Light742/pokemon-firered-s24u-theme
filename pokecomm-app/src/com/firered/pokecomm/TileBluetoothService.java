package com.firered.pokecomm;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Pikachu — Bluetooth Wireless Spark Link!
 */
public class TileBluetoothService extends BaseQuickTileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        boolean btOn = isBluetoothOn();
        updateTileState(
            btOn ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE,
            "Bluetooth",
            btOn ? "Pikachu ON" : "Pikachu"
        );
    }

    @Override
    public void onClick() {
        super.onClick();
        GbaSoundEngine.playCursorMove(this);
        launchSettingsPanel(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), 302);
    }

    private boolean isBluetoothOn() {
        try {
            BluetoothManager bm = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
            if (bm != null && bm.getAdapter() != null) {
                return bm.getAdapter().isEnabled();
            }
            BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
            return ad != null && ad.isEnabled();
        } catch (Throwable ignored) {
        }
        return false;
    }
}
