package com.firered.pokecomm;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.service.quicksettings.Tile;

/**
 * Gen 1 Charmander — Direct 1-Tap Galaxy S24 Ultra LED Flashlight Toggle!
 */
public class TileFlashlightService extends BaseQuickTileService {
    private boolean torchOn = false;
    private String rearCamId = null;
    private CameraManager.TorchCallback torchCb;

    @Override
    public void onStartListening() {
        super.onStartListening();
        CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        if (cm == null) return;
        findRearFlashCamera(cm);
        if (torchCb == null) {
            torchCb = new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(String cameraId, boolean enabled) {
                    if (cameraId.equals(rearCamId)) {
                        torchOn = enabled;
                        refresh();
                    }
                }
            };
            try {
                cm.registerTorchCallback(torchCb, null);
            } catch (Throwable ignored) {
            }
        }
        refresh();
    }

    @Override
    public void onStopListening() {
        super.onStopListening();
        if (torchCb != null) {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) {
                try { cm.unregisterTorchCallback(torchCb); } catch (Throwable ignored) {}
            }
            torchCb = null;
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        if (cm == null) return;
        findRearFlashCamera(cm);
        if (rearCamId == null) return;
        try {
            torchOn = !torchOn;
            cm.setTorchMode(rearCamId, torchOn);
            GbaSoundEngine.playMenuSelect(this);
            refresh();
        } catch (Throwable ignored) {
        }
    }

    private void findRearFlashCamera(CameraManager cm) {
        if (rearCamId != null) return;
        try {
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean flash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer lens = cc.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(flash) && lens != null && lens == CameraCharacteristics.LENS_FACING_BACK) {
                    rearCamId = id;
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void refresh() {
        updateTileState(
            torchOn ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE,
            "Flashlight",
            torchOn ? "Charmander ON" : "Charmander"
        );
    }
}
