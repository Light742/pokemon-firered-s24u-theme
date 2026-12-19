package com.firered.pokecomm;

import android.content.Intent;
import android.provider.Settings;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Pidgeot — Flight Mode (HM02 Fly)!
 */
public class TileFlightService extends BaseQuickTileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        boolean on = Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
        updateTileState(
            on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE,
            "Flight Mode",
            on ? "Pidgeot FLY" : "Pidgeot"
        );
    }

    @Override
    public void onClick() {
        super.onClick();
        GbaSoundEngine.playCursorMove(this);
        launchSettingsPanel(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS), 303);
    }
}
