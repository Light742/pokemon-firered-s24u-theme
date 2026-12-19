package com.firered.pokecomm;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Jigglypuff — Direct 1-Tap Sound / Vibrate Toggle (Sing)!
 */
public class TileSoundService extends BaseQuickTileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        refresh();
    }

    @Override
    public void onClick() {
        super.onClick();
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        try {
            int cur = am.getRingerMode();
            if (cur == AudioManager.RINGER_MODE_NORMAL) {
                am.setRingerMode(AudioManager.RINGER_MODE_VIBRATE);
            } else {
                am.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
                GbaSoundEngine.playMenuSelect(this);
            }
            refresh();
        } catch (Throwable ignored) {
            Intent intent = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                ? new Intent(Settings.Panel.ACTION_VOLUME)
                : new Intent(Settings.ACTION_SOUND_SETTINGS);
            launchSettingsPanel(intent, 306);
        }
    }

    private void refresh() {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int mode = (am != null) ? am.getRingerMode() : AudioManager.RINGER_MODE_NORMAL;
        if (mode == AudioManager.RINGER_MODE_NORMAL) {
            updateTileState(Tile.STATE_ACTIVE, "Sound", "Jigglypuff ON");
        } else if (mode == AudioManager.RINGER_MODE_VIBRATE) {
            updateTileState(Tile.STATE_INACTIVE, "Vibrate", "Jigglypuff");
        } else {
            updateTileState(Tile.STATE_INACTIVE, "Muted", "Jigglypuff");
        }
    }
}
