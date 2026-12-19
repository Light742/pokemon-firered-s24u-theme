package com.firered.pokecomm;

import android.content.Intent;
import android.provider.Settings;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Poliwhirl — Auto-Rotate Screen (Hypnosis Swirl)!
 */
public class TileRotateService extends BaseQuickTileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        refresh();
    }

    @Override
    public void onClick() {
        super.onClick();
        GbaSoundEngine.playCursorMove(this);
        if (Settings.System.canWrite(this)) {
            int cur = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
            Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, cur == 0 ? 1 : 0);
            refresh();
        } else {
            launchSettingsPanel(new Intent(Settings.ACTION_DISPLAY_SETTINGS), 307);
        }
    }

    private void refresh() {
        boolean on = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) != 0;
        updateTileState(
            on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE,
            "Auto-Rotate",
            on ? "Poliwhirl ON" : "Poliwhirl"
        );
    }
}
