package com.firered.pokecomm;

import android.os.Build;
import android.service.dreams.DreamService;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

/**
 * System Charging Screensaver (Daydream / Screen Saver) reusing the shared CharmanderGLRenderer.
 * Features immersive system-bar hiding, live HUD enabled by default, and ±8dp OLED burn-in drift
 * every 2 minutes.
 */
public final class CharmanderDreamService extends DreamService {

    private CharmanderGLRenderer renderer;
    private EglSurfaceController egl;
    private BatteryStateMonitor battery;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false); // Any tap wakes phone cleanly
        setFullscreen(true);
        setScreenBright(true);

        SurfaceView sv = new SurfaceView(this);
        setContentView(sv);
        hideSystemBars(sv);

        renderer = new CharmanderGLRenderer(this, true);
        egl = new EglSurfaceController(renderer);
        battery = new BatteryStateMonitor(this, new BatteryStateMonitor.Listener() {
            @Override
            public void onBatteryChanged(int level, boolean isCharging) {
                if (renderer != null) renderer.setBatteryState(level, isCharging);
            }
        });

        sv.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                egl.attach(holder, sv.getWidth(), sv.getHeight());
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                egl.resize(width, height);
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                egl.detach();
            }
        });
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        if (renderer != null) renderer.refreshPreferences();
        if (battery != null) battery.start();
        if (egl != null) egl.setPaused(false);
    }

    @Override
    public void onDreamingStopped() {
        if (battery != null) battery.stop();
        if (egl != null) egl.setPaused(true);
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (battery != null) battery.stop();
        if (egl != null) egl.shutdown();
        super.onDetachedFromWindow();
    }

    private void hideSystemBars(View view) {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                WindowInsetsController c = getWindow().getInsetsController();
                if (c != null) {
                    c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            } catch (Throwable ignored) {}
        } else {
            view.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            );
        }
    }
}
