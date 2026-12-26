package com.firered.pokecomm;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.Locale;

/**
 * Companion setup, live OpenGL preview, debug simulator, tail-tip calibrator,
 * and custom MP4/WebP/GIF/PNG importer for the Charmander Evolution Live Wallpaper
 * and Charging Screensaver.
 */
public final class LiveWallSetupActivity extends Activity {

    private static final int REQ_PICK_IDLE = 4101;
    private static final int REQ_PICK_CHARGING = 4102;

    private CharmanderGLRenderer renderer;
    private EglSurfaceController egl;
    private SurfaceView previewSv;

    private int simLevel = 22;
    private boolean simCharging = false;
    private boolean calibrateMode = false;

    private TextView stageBadgeTv;
    private TextView tailCoordsTv;
    private TextView calibrateBtn;
    private TextView thresholdBtn;
    private TextView mediaStatusTv;
    private Switch flameSwitch;
    private Switch hudSwitch;
    private SeekBar batterySeek;
    private Switch chargeSwitch;
    private boolean suppressingSwitch = false;

    private float d;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(0xFF0A0F18);
        getWindow().setNavigationBarColor(0xFF0A0F18);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0A0F18);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom()
                );
                return insets;
            }
        });

        // Header Bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(10), dp(14), dp(10));
        header.setBackgroundColor(0xFF141C2B);

        TextView backBtn = new TextView(this);
        backBtn.setText("←");
        backBtn.setTextColor(0xFFFFD036);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        backBtn.setPadding(dp(6), dp(2), dp(12), dp(2));
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        header.addView(backBtn);

        LinearLayout hCol = new LinearLayout(this);
        hCol.setOrientation(LinearLayout.VERTICAL);
        TextView hTitle = new TextView(this);
        hTitle.setText("EVOLUTION LIVE WALLPAPER");
        hTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        hTitle.setTextColor(0xFFFFFFFF);
        hCol.addView(hTitle);

        TextView hSub = new TextView(this);
        hSub.setText("OPENGL ES 2.0 • DUAL-STATE CROSSFADE • CHARGING SAVER");
        hSub.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        hSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        hSub.setTextColor(0xFF38D9F5);
        hCol.addView(hSub);
        header.addView(hCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(header);

        // Scrollable Content
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(12), dp(14), dp(24));

        // 1. Live SurfaceView Preview Frame (9:16 friendly height)
        FrameLayout previewWrap = new FrameLayout(this);
        previewWrap.setBackground(roundBox(0xFF05080F, 0xFF2B415C, 16, 1.5f));
        previewWrap.setPadding(dp(2), dp(2), dp(2), dp(2));

        previewSv = new SurfaceView(this);
        renderer = new CharmanderGLRenderer(this, false);
        renderer.setBatteryState(simLevel, simCharging);
        egl = new EglSurfaceController(renderer);

        previewSv.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                egl.attach(holder, previewSv.getWidth(), previewSv.getHeight());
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

        previewSv.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                if (!calibrateMode) return false;
                if (ev.getActionMasked() == MotionEvent.ACTION_DOWN || ev.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    float nx = Math.max(0.02f, Math.min(0.98f, ev.getX() / Math.max(1f, v.getWidth())));
                    float ny = Math.max(0.02f, Math.min(0.98f, ev.getY() / Math.max(1f, v.getHeight())));
                    int st = renderer.getCurrentStage();
                    StageMediaSource.setTailPos(LiveWallSetupActivity.this, st, nx, ny);
                    updateStageReadout();
                    return true;
                }
                return true;
            }
        });
        previewWrap.addView(previewSv, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(360)));

        stageBadgeTv = new TextView(this);
        stageBadgeTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        stageBadgeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        stageBadgeTv.setTextColor(0xFFFFFFFF);
        stageBadgeTv.setPadding(dp(10), dp(5), dp(10), dp(5));
        stageBadgeTv.setBackground(roundBox(0xCC09111D, 0xFF38D9F5, 10, 1f));
        FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        bLp.setMargins(dp(10), dp(10), dp(10), dp(10));
        previewWrap.addView(stageBadgeTv, bLp);

        body.addView(previewWrap, marginBottom(12));

        // 2. Quick Apply Action Row
        LinearLayout applyRow = new LinearLayout(this);
        applyRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView setWallBtn = makeActionBtn("SET AS LIVE WALLPAPER", 0xFFD92B2B, 0xFFFF7A85);
        setWallBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openLiveWallpaperPicker(); }
        });
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wLp.rightMargin = dp(6);
        applyRow.addView(setWallBtn, wLp);

        TextView setDreamBtn = makeActionBtn("CHARGING SCREENSAVER", 0xFF1D63B8, 0xFF5CE1FF);
        setDreamBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openDreamSettings(); }
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dLp.leftMargin = dp(6);
        applyRow.addView(setDreamBtn, dLp);
        body.addView(applyRow, marginBottom(14));

        // 3. Debug Simulator Card
        LinearLayout simCard = makeCard();
        simCard.addView(makeSectionTitle("DEBUG SIMULATOR (TEST CROSSFADE & EVOLUTION)"));

        LinearLayout sliderRow = new LinearLayout(this);
        sliderRow.setOrientation(LinearLayout.HORIZONTAL);
        sliderRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView batLbl = makeLabel("Battery:");
        sliderRow.addView(batLbl);

        batterySeek = new SeekBar(this);
        batterySeek.setMax(99); // 1%..100%
        batterySeek.setProgress(simLevel - 1);
        batterySeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                simLevel = progress + 1;
                renderer.setBatteryState(simLevel, simCharging);
                updateStageReadout();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        sliderRow.addView(batterySeek, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        simCard.addView(sliderRow, marginBottom(6));

        chargeSwitch = makeSwitchRow(simCard, "Simulate Charging (_idle ↔ _charging Crossfade)", simCharging,
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton btn, boolean checked) {
                    if (suppressingSwitch) return;
                    simCharging = checked;
                    renderer.setBatteryState(simLevel, simCharging);
                    updateStageReadout();
                }
            });

        thresholdBtn = makeOutlineBtn("");
        thresholdBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !StageMediaSource.useArtMatchedThresholds(LiveWallSetupActivity.this);
                StageMediaSource.setUseArtMatchedThresholds(LiveWallSetupActivity.this, next);
                renderer.refreshPreferences();
                renderer.setBatteryState(simLevel, simCharging);
                updateStageReadout();
            }
        });
        simCard.addView(thresholdBtn, marginTop(8));

        TextView testLaserBtn = makeOutlineBtn("✨ PREVIEW EVOLUTION (MORPH TO NEXT STAGE)");
        testLaserBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(LiveWallSetupActivity.this);
                int[] stageSampleLevels = { 18, 45, 74, 96 };
                int nextStage = (renderer.getCurrentStage() + 1) % StageMediaSource.STAGE_COUNT;
                simLevel = stageSampleLevels[nextStage];
                if (batterySeek != null) batterySeek.setProgress(simLevel - 1);
                renderer.setBatteryState(simLevel, simCharging);
                updateStageReadout();
            }
        });
        simCard.addView(testLaserBtn, marginTop(8));
        body.addView(simCard, marginBottom(12));

        // 4. Tail Calibration & Overlay Settings Card
        LinearLayout calCard = makeCard();
        calCard.addView(makeSectionTitle("FLAME CALIBRATION & HUD OVERLAY"));

        tailCoordsTv = makeLabel("");
        tailCoordsTv.setTextColor(0xFF9ED7FF);
        calCard.addView(tailCoordsTv, marginBottom(8));

        LinearLayout calBtnRow = new LinearLayout(this);
        calBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        calibrateBtn = makeOutlineBtn("TAP-TO-CALIBRATE: OFF");
        calibrateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                calibrateMode = !calibrateMode;
                renderer.setCalibrationMode(calibrateMode);
                calibrateBtn.setText(calibrateMode ? "TAP PREVIEW TO MOVE TAIL!" : "TAP-TO-CALIBRATE: OFF");
                calibrateBtn.setBackground(roundBox(calibrateMode ? 0x33FF6B00 : 0xFF131D2E, calibrateMode ? 0xFFFFB703 : 0xFF335273, 10, 1.2f));
            }
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.rightMargin = dp(6);
        calBtnRow.addView(calibrateBtn, cLp);

        TextView resetTailBtn = makeOutlineBtn("RESET TAIL");
        resetTailBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                StageMediaSource.resetTailPos(LiveWallSetupActivity.this, renderer.getCurrentStage());
                updateStageReadout();
                Toast.makeText(LiveWallSetupActivity.this, "Tail coordinates reset to artwork default", Toast.LENGTH_SHORT).show();
            }
        });
        calBtnRow.addView(resetTailBtn, new LinearLayout.LayoutParams(dp(106), ViewGroup.LayoutParams.WRAP_CONTENT));
        calCard.addView(calBtnRow, marginBottom(10));

        flameSwitch = makeSwitchRow(calCard, "Procedural Tail Flame (current stage)", true,
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton btn, boolean checked) {
                    if (suppressingSwitch) return;
                    StageMediaSource.setProceduralFlameEnabled(LiveWallSetupActivity.this, renderer.getCurrentStage(), checked);
                }
            });

        hudSwitch = makeSwitchRow(calCard, "Show HUD on Live Wallpaper", StageMediaSource.showHudOnLiveWallpaper(this),
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton btn, boolean checked) {
                    if (suppressingSwitch) return;
                    StageMediaSource.setShowHudOnLiveWallpaper(LiveWallSetupActivity.this, checked);
                    renderer.refreshPreferences();
                }
            });

        body.addView(calCard, marginBottom(12));

        // 5. Custom Dual-State Media Importer Card
        LinearLayout mediaCard = makeCard();
        mediaCard.addView(makeSectionTitle("CUSTOM DUAL-STATE MEDIA (MP4 / WEBP / GIF / PNG)"));

        mediaStatusTv = makeLabel("");
        mediaStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        mediaStatusTv.setTextColor(0xFFB5C7DB);
        mediaCard.addView(mediaStatusTv, marginBottom(8));

        LinearLayout impRow = new LinearLayout(this);
        impRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView pickIdle = makeOutlineBtn("IMPORT _IDLE");
        pickIdle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { launchMediaPicker(REQ_PICK_IDLE); }
        });
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        iLp.rightMargin = dp(6);
        impRow.addView(pickIdle, iLp);

        TextView pickChg = makeOutlineBtn("IMPORT _CHARGING");
        pickChg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { launchMediaPicker(REQ_PICK_CHARGING); }
        });
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gLp.leftMargin = dp(6);
        impRow.addView(pickChg, gLp);
        mediaCard.addView(impRow, marginBottom(8));

        TextView clearCustomBtn = makeOutlineBtn("RESET STAGE MEDIA TO BUILT-IN ART");
        clearCustomBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int st = renderer.getCurrentStage();
                StageMediaSource.clearCustomStage(LiveWallSetupActivity.this, st);
                renderer.requestMediaReload();
                updateStageReadout();
                Toast.makeText(LiveWallSetupActivity.this, "Reset to built-in artwork", Toast.LENGTH_SHORT).show();
            }
        });
        mediaCard.addView(clearCustomBtn);
        body.addView(mediaCard);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        updateStageReadout();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (egl != null) egl.setPaused(false);
    }

    @Override
    protected void onPause() {
        if (egl != null) egl.setPaused(true);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (egl != null) egl.shutdown();
        super.onDestroy();
    }

    private void updateStageReadout() {
        int st = renderer.getCurrentStage();
        String name = StageMediaSource.STAGE_NAMES[st];
        stageBadgeTv.setText(String.format(Locale.US, "%s • %d%% %s", name, simLevel, simCharging ? "⚡" : ""));

        float tx = StageMediaSource.getTailX(this, st);
        float ty = StageMediaSource.getTailY(this, st);
        tailCoordsTv.setText(String.format(Locale.US, "Stage: %s   |   Tail: (%.3f, %.3f)", name, tx, ty));

        boolean alt = StageMediaSource.useArtMatchedThresholds(this);
        thresholdBtn.setText(alt
            ? "THRESHOLDS: 0–25 / 26–50 / 51–80 / 81–100%  (TAP TO SWITCH)"
            : "THRESHOLDS: 0–29 / 30–59 / 60–89 / 90–100%  (TAP TO SWITCH)");

        suppressingSwitch = true;
        flameSwitch.setChecked(StageMediaSource.isProceduralFlameEnabled(this, st));
        hudSwitch.setChecked(StageMediaSource.showHudOnLiveWallpaper(this));
        chargeSwitch.setChecked(simCharging);
        suppressingSwitch = false;

        StageMediaSource.ResolvedMedia mIdle = StageMediaSource.resolve(this, st, false);
        StageMediaSource.ResolvedMedia mChg = StageMediaSource.resolve(this, st, true);
        mediaStatusTv.setText(
            "Idle: " + shortLabel(mIdle) + "\nCharging: " + shortLabel(mChg)
        );
    }

    private String shortLabel(StageMediaSource.ResolvedMedia m) {
        String kind = m.kind == StageMediaSource.KIND_VIDEO ? "MP4" : (m.kind == StageMediaSource.KIND_ANIM ? "ANIM" : "IMG");
        int slash = m.path.lastIndexOf('/');
        String file = slash >= 0 ? m.path.substring(slash + 1) : m.path;
        return (m.isFile ? "[CUSTOM " : "[BUILT-IN ") + kind + "] " + file;
    }

    private void openLiveWallpaperPicker() {
        try {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                new ComponentName(this, CharmanderWallpaperService.class));
            startActivity(i);
        } catch (Throwable e) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (Throwable ignored) {
                Toast.makeText(this, "Open Wallpaper settings to choose Charmander Live Wallpaper", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void openDreamSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
        } catch (Throwable ignored) {
            try {
                startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
            } catch (Throwable e2) {
                Toast.makeText(this, "Open Settings → Display → Screen saver", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void launchMediaPicker(int reqCode) {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "video/mp4", "image/webp", "image/gif", "image/png", "image/jpeg" });
            startActivityForResult(i, reqCode);
        } catch (Throwable e) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (requestCode != REQ_PICK_IDLE && requestCode != REQ_PICK_CHARGING) return;

        Uri uri = data.getData();
        boolean isChg = (requestCode == REQ_PICK_CHARGING);
        String ext = detectExt(uri);
        int st = renderer.getCurrentStage();
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            boolean ok = StageMediaSource.copyStreamToUserStage(this, in, st, isChg, ext);
            if (ok) {
                // Auto-disable procedural flame when user imports a baked-flame _charging.mp4
                if (isChg && "mp4".equals(ext)) {
                    StageMediaSource.setProceduralFlameEnabled(this, st, false);
                }
                renderer.requestMediaReload();
                updateStageReadout();
                Toast.makeText(this, "Imported " + StageMediaSource.STAGE_KEYS[st] + "_" + (isChg ? "charging" : "idle") + "." + ext, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Import failed", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable e) {
            Toast.makeText(this, "Could not read selected file", Toast.LENGTH_SHORT).show();
        }
    }

    private String detectExt(Uri uri) {
        String mime = getContentResolver().getType(uri);
        if (mime != null) {
            if (mime.contains("mp4")) return "mp4";
            if (mime.contains("webp")) return "webp";
            if (mime.contains("gif")) return "gif";
            if (mime.contains("png")) return "png";
            if (mime.contains("jpeg") || mime.contains("jpg")) return "jpg";
        }
        Cursor c = getContentResolver().query(uri, null, null, null, null);
        if (c != null) {
            try {
                if (c.moveToFirst()) {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) {
                        String n = c.getString(idx);
                        int dot = n == null ? -1 : n.lastIndexOf('.');
                        if (dot >= 0) return n.substring(dot + 1).toLowerCase(Locale.US);
                    }
                }
            } finally {
                c.close();
            }
        }
        return "mp4";
    }

    // ---- UI Helper Builders ----

    private LinearLayout makeCard() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(dp(12), dp(12), dp(12), dp(12));
        ll.setBackground(roundBox(0xFF121B2B, 0xFF263B54, 14, 1f));
        return ll;
    }

    private TextView makeSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        tv.setTextColor(0xFFFFD036);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    private TextView makeLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTextColor(0xFFE2ECF7);
        return tv;
    }

    private Switch makeSwitchRow(LinearLayout parent, String label, boolean initial, CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView tv = makeLabel(label);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private TextView makeActionBtn(String text, int fillColor, int strokeColor) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTextColor(Color.WHITE);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(12), dp(10), dp(12));
        tv.setBackground(roundBox(fillColor, strokeColor, 12, 1.2f));
        return tv;
    }

    private TextView makeOutlineBtn(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        tv.setTextColor(0xFF9EE7FF);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(9), dp(8), dp(9));
        tv.setBackground(roundBox(0xFF131D2E, 0xFF335273, 10, 1f));
        return tv;
    }

    private GradientDrawable roundBox(int fill, int stroke, float radiusDp, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusDp * d);
        g.setStroke(Math.max(1, Math.round(strokeDp * d)), stroke);
        return g;
    }

    private LinearLayout.LayoutParams marginBottom(int mbDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(mbDp);
        return lp;
    }

    private LinearLayout.LayoutParams marginTop(int mtDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(mtDp);
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * d);
    }
}
