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
import android.view.MotionEvent;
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
    private View handleView;
    private Route1QuickPanelDrawable handleDrawable;
    private WindowManager.LayoutParams handleLp;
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
        createQuickPanelEdgeHandle();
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

    private void createQuickPanelEdgeHandle() {
        if (wm == null || handleView != null) return;

        handleView = new View(this);
        handleDrawable = new Route1QuickPanelDrawable(
            Route1QuickPanelDrawable.TYPE_EDGE_HANDLE,
            getResources().getDisplayMetrics().density,
            true,
            Route1QuickPanelDrawable.RING_GREEN
        );
        boolean isLeft = (GbaPrefs.getQuickPanelHandleSide(this) == 0);
        handleDrawable.setLeftEdge(isLeft);
        handleView.setBackground(handleDrawable);
        handleView.setContentDescription("Open Route 1 Quick Panel");

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

        handleLp = new WindowManager.LayoutParams(
            dp(16f),
            dp(GbaPrefs.getQuickPanelHandleHeightDp(this)),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        );
        handleLp.gravity = Gravity.TOP | (isLeft ? Gravity.START : Gravity.END);
        handleLp.x = 0;
        handleLp.y = dp(GbaPrefs.getQuickPanelHandleTopDp(this));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            handleLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        handleView.setOnTouchListener(new View.OnTouchListener() {
            private float startX, startY;
            private boolean triggered;

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                int act = ev.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) {
                    startX = ev.getRawX();
                    startY = ev.getRawY();
                    triggered = false;
                    v.setAlpha(1.0f);
                    return true;
                } else if (act == MotionEvent.ACTION_MOVE) {
                    if (!triggered) {
                        float dx = ev.getRawX() - startX;
                        float dy = ev.getRawY() - startY;
                        boolean leftEdge = (GbaPrefs.getQuickPanelHandleSide(CharmanderStatusBarService.this) == 0);
                        boolean pulledInward = leftEdge ? (dx > dp(16)) : (dx < -dp(16));
                        if (pulledInward || dy > dp(22)) {
                            triggered = true;
                            launchRoute1QuickPanel();
                        }
                    }
                    return true;
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    v.setAlpha(0.88f);
                    if (!triggered && act == MotionEvent.ACTION_UP) {
                        float moveDist = Math.abs(ev.getRawX() - startX) + Math.abs(ev.getRawY() - startY);
                        if (moveDist < dp(18)) {
                            launchRoute1QuickPanel();
                        }
                    }
                    return true;
                }
                return false;
            }
        });
        handleView.setAlpha(0.88f);
        updateOrientationVisibility(getResources().getConfiguration());

        try {
            wm.addView(handleView, handleLp);
        } catch (Throwable ignored) {
        }
    }

    private void launchRoute1QuickPanel() {
        try {
            GbaSoundEngine.playCursorMove(this);
            Intent i = new Intent(this, Route1QuickPanelActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private void applyLayoutAndBitmap() {
        if (wm != null && overlayView != null && lp != null) {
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
        if (wm != null && handleView != null && handleLp != null) {
            boolean isLeft = (GbaPrefs.getQuickPanelHandleSide(this) == 0);
            handleLp.gravity = Gravity.TOP | (isLeft ? Gravity.START : Gravity.END);
            handleLp.y = dp(GbaPrefs.getQuickPanelHandleTopDp(this));
            handleLp.height = dp(GbaPrefs.getQuickPanelHandleHeightDp(this));
            if (handleDrawable != null) {
                handleDrawable.setLeftEdge(isLeft);
                handleDrawable.invalidateSelf();
            }
            updateOrientationVisibility(getResources().getConfiguration());
            try {
                wm.updateViewLayout(handleView, handleLp);
            } catch (Throwable ignored) {
            }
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
        boolean landscape = (cfg != null && cfg.orientation == Configuration.ORIENTATION_LANDSCAPE);
        if (overlayView != null) {
            overlayView.setVisibility(landscape ? View.GONE : View.VISIBLE);
        }
        if (handleView != null) {
            boolean showHandle = !landscape && GbaPrefs.isQuickPanelHandleEnabled(this);
            handleView.setVisibility(showHandle ? View.VISIBLE : View.GONE);
        }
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
        if (wm != null && handleView != null) {
            try { wm.removeView(handleView); } catch (Throwable ignored) {}
            handleView = null;
        }
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
