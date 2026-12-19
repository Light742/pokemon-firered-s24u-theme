package com.firered.pokecomm;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Android 15 (One UI 7) safe base class for Gen 1 Pokémon Quick Settings Tiles.
 */
public abstract class BaseQuickTileService extends TileService {

    protected void launchSettingsPanel(Intent intent, int reqCode) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                PendingIntent pi = PendingIntent.getActivity(
                    this,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                startActivityAndCollapse(pi);
            } else {
                startActivityAndCollapse(intent);
            }
        } catch (Throwable ignored) {
            try {
                startActivity(intent);
            } catch (Throwable ignored2) {
            }
        }
    }

    protected void updateTileState(int state, String label, String subtitle) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(state);
        if (label != null) tile.setLabel(label);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && subtitle != null) {
            tile.setSubtitle(subtitle);
        }
        tile.updateTile();
    }
}
