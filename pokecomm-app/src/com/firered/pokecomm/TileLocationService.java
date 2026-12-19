package com.firered.pokecomm;

import android.content.Context;
import android.content.Intent;
import android.location.LocationManager;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Abra — Location & GPS (Teleport)!
 */
public class TileLocationService extends BaseQuickTileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        boolean locOn = false;
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                locOn = lm.isLocationEnabled();
            }
        } catch (Throwable ignored) {
        }
        updateTileState(
            locOn ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE,
            "Location",
            locOn ? "Abra GPS ON" : "Abra"
        );
    }

    @Override
    public void onClick() {
        super.onClick();
        GbaSoundEngine.playCursorMove(this);
        launchSettingsPanel(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), 305);
    }
}
