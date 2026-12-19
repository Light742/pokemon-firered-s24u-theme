package com.firered.pokecomm;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.ImageView;

/**
 * Official Android Accessibility Overlay service (same architecture as Google Play
 * "Emoji Battery Status Bar" apps) that places our cute HD Peeking Charmander
 * Horizontal Battery directly over the top-right Status Bar battery indicator.
 *
 * Privacy-first: canRetrieveWindowContent="false", ignores all AccessibilityEvents,
 * and sets FLAG_NOT_TOUCHABLE so status bar / Quick Panel swipes pass straight through.
 */
public class CharmanderStatusBarService extends AccessibilityService {

    public static final String ACTION_UPDATE_OVERLAY = "com.firered.pokecomm.UPDATE_STATUSBAR_OVERLAY";

    private WindowManager wm;
    private ImageView overlayView;
    private WindowManager.LayoutParams lp;
    private boolean receiversRegistered = false;

    private int currentLevel = 100;
    private boolean currentCharging = false;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int lvl = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scl = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (lvl >= 0 && scl > 0) {
                currentLevel = Math.max(0, Math.min(100, (lvl * 100) / scl));
            } else {
                currentLevel = CharmanderBatteryRenderer.getLiveBatteryLevel(context);
            }
            int st = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            currentCharging = (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL);
            refreshOverlayBitmap();
        }
    };

    private final BroadcastReceiver tuningReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            applyLayoutAndBitmap();
        }
    };

    public static boolean isServiceEnabled(Context ctx) {
        try {
            String enabled = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (TextUtils.isEmpty(enabled)) return false;
            String target = new ComponentName(ctx, CharmanderStatusBarService.class).flattenToString();
            String shortTarget = new ComponentName(ctx, CharmanderStatusBarService.class).flattenToShortString();
            return enabled.contains(target) || enabled.contains(shortTarget);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void notifyTuningChanged(Context ctx) {
        Intent i = new Intent(ACTION_UPDATE_OVERLAY);
        i.setPackage(ctx.getPackageName());
        ctx.sendBroadcast(i);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        currentLevel = CharmanderBatteryRenderer.getLiveBatteryLevel(this);
        currentCharging = CharmanderBatteryRenderer.isCharging(this);

        createOverlayWindow();
        registerReceivers();
    }

    private void createOverlayWindow() {
        if (wm == null || overlayView != null) return;

        overlayView = new ImageView(this);
        overlayView.setScaleType(ImageView.ScaleType.FIT_XY);

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

        lp = new WindowManager.LayoutParams(
            dp(GbaPrefs.getOverlayWidthDp(this)),
            dp(GbaPrefs.getOverlayWidthDp(this) * (236f / 320f)),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        );
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = dp(GbaPrefs.getOverlayRightDp(this));
        lp.y = dp(GbaPrefs.getOverlayTopDp(this));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }

        refreshOverlayBitmap();
        updateOrientationVisibility(getResources().getConfiguration());

        try {
            wm.addView(overlayView, lp);
        } catch (Throwable ignored) {
        }
    }

    private void applyLayoutAndBitmap() {
        if (wm == null || overlayView == null || lp == null) return;
        float wDp = GbaPrefs.getOverlayWidthDp(this);
        lp.width = dp(wDp);
        lp.height = dp(wDp * (236f / 320f));
        lp.x = dp(GbaPrefs.getOverlayRightDp(this));
        lp.y = dp(GbaPrefs.getOverlayTopDp(this));
        refreshOverlayBitmap();
        try {
            wm.updateViewLayout(overlayView, lp);
        } catch (Throwable ignored) {
        }
    }

    private void refreshOverlayBitmap() {
        if (overlayView == null) return;
        boolean mask = GbaPrefs.isOverlayMaskStock(this);
        int theme = GbaPrefs.getOverlayBarTheme(this);
        Bitmap bmp = CharmanderBatteryRenderer.renderPeekingStatusBarBattery(this, currentLevel, currentCharging, mask, theme);
        if (bmp != null) {
            overlayView.setImageBitmap(bmp);
        }
    }

    private void updateOrientationVisibility(Configuration cfg) {
        if (overlayView == null) return;
        boolean landscape = (cfg != null && cfg.orientation == Configuration.ORIENTATION_LANDSCAPE);
        overlayView.setVisibility(landscape ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateOrientationVisibility(newConfig);
    }

    private void registerReceivers() {
        if (receiversRegistered) return;
        IntentFilter bf = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(batteryReceiver, bf, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(batteryReceiver, bf);
        }
        IntentFilter tf = new IntentFilter(ACTION_UPDATE_OVERLAY);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(tuningReceiver, tf, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(tuningReceiver, tf);
        }
        receiversRegistered = true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Intentionally no-op: this service never reads or processes accessibility events.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (receiversRegistered) {
            try { unregisterReceiver(batteryReceiver); } catch (Throwable ignored) {}
            try { unregisterReceiver(tuningReceiver); } catch (Throwable ignored) {}
            receiversRegistered = false;
        }
        if (wm != null && overlayView != null) {
            try { wm.removeView(overlayView); } catch (Throwable ignored) {}
            overlayView = null;
        }
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
