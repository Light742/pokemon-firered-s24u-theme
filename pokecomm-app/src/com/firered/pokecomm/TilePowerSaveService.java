package com.firered.pokecomm;

import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.provider.Settings;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Snorlax — Power Saving Mode (Rest)!
 */
public class TilePowerSaveService extends BaseQuickTileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        boolean saving = false;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) saving = pm.isPowerSaveMode();
        } catch (Throwable ignored) {
        }
        updateTileState(
            saving ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE,
            "Power Save",
            saving ? "Snorlax REST" : "Snorlax"
        );
    }

    @Override
    public void onClick() {
        super.onClick();
        GbaSoundEngine.playCursorMove(this);
        launchSettingsPanel(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), 304);
    }
}
