package com.firered.pokecomm;

import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/**
 * Lock Screen & Home Screen Live Wallpaper reusing the shared CharmanderGLRenderer engine.
 * Crossfades smoothly when plugging/unplugging, pauses render thread & video decoders
 * immediately on onVisibilityChanged(false) to save battery!
 */
public final class CharmanderWallpaperService extends WallpaperService {

    @Override
    public Engine onCreateEngine() {
        return new CharmanderEngine();
    }

    private final class CharmanderEngine extends Engine {
        private CharmanderGLRenderer renderer;
        private EglSurfaceController egl;
        private BatteryStateMonitor battery;

        @Override
        public void onCreate(SurfaceHolder surfaceHolder) {
            super.onCreate(surfaceHolder);
            renderer = new CharmanderGLRenderer(CharmanderWallpaperService.this, false);
            egl = new EglSurfaceController(renderer);
            battery = new BatteryStateMonitor(CharmanderWallpaperService.this, new BatteryStateMonitor.Listener() {
                @Override
                public void onBatteryChanged(int level, boolean isCharging) {
                    if (renderer != null) renderer.setBatteryState(level, isCharging);
                }
            });
            battery.start();
        }

        @Override
        public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            egl.attach(holder, holder.getSurfaceFrame().width(), holder.getSurfaceFrame().height());
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            egl.resize(width, height);
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            super.onVisibilityChanged(visible);
            if (visible) {
                renderer.refreshPreferences();
                egl.setPaused(false);
            } else {
                egl.setPaused(true);
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            super.onSurfaceDestroyed(holder);
            egl.detach();
        }

        @Override
        public void onDestroy() {
            if (battery != null) battery.stop();
            if (egl != null) egl.shutdown();
            super.onDestroy();
        }
    }
}
