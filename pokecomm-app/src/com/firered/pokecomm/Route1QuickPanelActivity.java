package com.firered.pokecomm;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Interactive FULL-COLOR Pokémon FireRed Route 1 Quick Panel Overlay.
 * Matches the translucent dark frosted glass, mossy dirt-ledge grass tufts,
 * neon-glowing circular glass bubbles, and grassy Brightness/Volume sliders
 * — with 100% FULL-COLOR Gen 1 Pokémon artwork on every single control!
 */
public class Route1QuickPanelActivity extends Activity {

    private View contentWrap;
    private TextView tvCarrier;
    private TextView tvClock;
    private TextView tvDate;

    // Top 2 Pills
    private Route1QuickPanelDrawable wifiPillBg;
    private Route1QuickPanelDrawable wifiCircleBg;
    private TextView wifiSubTv;

    private Route1QuickPanelDrawable btPillBg;
    private Route1QuickPanelDrawable btCircleBg;
    private TextView btSubTv;

    // Track dynamic tile rings for instant live state refreshes
    private Route1QuickPanelDrawable torchRing;
    private Route1QuickPanelDrawable flightRing;
    private Route1QuickPanelDrawable powerRing;
    private Route1QuickPanelDrawable dataRing;
    private Route1QuickPanelDrawable locationRing;
    private Route1QuickPanelDrawable rotateRing;
    private Route1QuickPanelDrawable soundRing;
    private Route1QuickPanelDrawable dndRing;
    private Route1QuickPanelDrawable hotspotRing;
    private Route1QuickPanelDrawable nightBtnRing;
    private Route1QuickPanelDrawable ringerBtnRing;

    private SeekBar brightnessSeek;
    private SeekBar volumeSeek;
    private boolean userDraggingBrightness = false;
    private boolean userDraggingVolume = false;

    private boolean torchOn = false;
    private String rearCamId = null;
    private CameraManager.TorchCallback torchCallback;
    private boolean receiversRegistered = false;
    private boolean isDismissing = false;

    private float d;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateClock();
            refreshAllStates();
        }
    };

    private int dp(float v) {
        return Math.round(v * d);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;
        buildUi();
        updateClock();
        refreshAllStates();

        // Snappy Route 1 slide-down entrance (starts clearly visible on frame 1!)
        contentWrap.setAlpha(0.85f);
        contentWrap.setTranslationY(-dp(18));
        contentWrap.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(160L)
            .setInterpolator(new DecelerateInterpolator())
            .start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerReceivers();
        registerTorchWatcher();
        updateClock();
        refreshAllStates();
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceivers();
        unregisterTorchWatcher();
    }

    @Override
    public void onBackPressed() {
        dismissPanel();
    }

    private void dismissPanel() {
        if (isDismissing) return;
        isDismissing = true;
        if (contentWrap != null) {
            contentWrap.animate()
                .alpha(0f)
                .translationY(-dp(32))
                .setDuration(150L)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        finish();
                        overridePendingTransition(0, 0);
                    }
                })
                .start();
        } else {
            finish();
            overridePendingTransition(0, 0);
        }
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);

        // Rich twilight Route 1 glass scrim (subtle moody green-slate forest depth, no ghosting behind pills)
        GradientDrawable scrim = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0xF0111A1E, 0xEC162326, 0xF20F171B }
        );
        root.setBackground(scrim);
        root.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dismissPanel();
            }
        });

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(16), dp(14), dp(16), dp(18));
        wrap.setClickable(true); // Prevent taps inside panel from dismissing
        wrap.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = Math.max(dp(14), insets.getSystemWindowInsetTop() + dp(6));
                int bot = Math.max(dp(18), insets.getSystemWindowInsetBottom() + dp(12));
                v.setPadding(dp(16) + insets.getSystemWindowInsetLeft(), top,
                    dp(16) + insets.getSystemWindowInsetRight(), bot);
                return insets;
            }
        });
        contentWrap = wrap;

        // ─── 1. TOP CARRIER LINE ───
        tvCarrier = new TextView(this);
        tvCarrier.setText(getCarrierLabel());
        tvCarrier.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvCarrier.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tvCarrier.setLetterSpacing(0.08f);
        tvCarrier.setTextColor(0xD8DCE8F0);
        tvCarrier.setPadding(dp(4), 0, 0, dp(6));
        wrap.addView(tvCarrier);

        // ─── 2. GOLD CLOCK + DATE + 3 ACTION BUTTONS ───
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(2), 0, dp(2), dp(12));

        LinearLayout clockRow = new LinearLayout(this);
        clockRow.setOrientation(LinearLayout.HORIZONTAL);
        clockRow.setGravity(Gravity.BOTTOM);
        tvClock = new TextView(this);
        tvClock.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
        tvClock.setTextColor(0xFFF4CF7B);
        tvClock.setShadowLayer(dp(6), 0, dp(1), 0x88FFB703);

        tvDate = new TextView(this);
        tvDate.setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL);
        tvDate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tvDate.setTextColor(0xFFE3ECF2);
        tvDate.setPadding(dp(8), 0, 0, dp(3));
        clockRow.addView(tvClock);
        clockRow.addView(tvDate);
        header.addView(clockRow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Button 1: Edit / Edge Pull Handle settings (full-color gold pencil icon!)
        ImageView btnEdit = new ImageView(this);
        btnEdit.setImageDrawable(new GoldPencilDrawable(d));
        btnEdit.setContentDescription("Configure Edge Handle");
        btnEdit.setPadding(dp(6), dp(6), dp(6), dp(6));
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(Route1QuickPanelActivity.this);
                showHandleConfigDialog();
            }
        });
        header.addView(btnEdit, new LinearLayout.LayoutParams(dp(34), dp(34)));

        // Button 2: Full-color Poké Ball -> Opens FireRed Home Launcher!
        ImageView btnBall = new ImageView(this);
        btnBall.setImageResource(R.drawable.spr_pokeball);
        btnBall.setContentDescription("Open FireRed Home");
        btnBall.setPadding(dp(4), dp(4), dp(4), dp(4));
        btnBall.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(Route1QuickPanelActivity.this);
                safeStart(new Intent(Route1QuickPanelActivity.this, FireRedHomeActivity.class));
                finish();
            }
        });
        LinearLayout.LayoutParams ballLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        ballLp.leftMargin = dp(6);
        header.addView(btnBall, ballLp);

        // Button 3: Full-color Settings Gear -> System Settings
        ImageView btnSys = new ImageView(this);
        btnSys.setImageResource(R.drawable.ic_fr_settings);
        btnSys.setContentDescription("System Settings");
        btnSys.setPadding(dp(3), dp(3), dp(3), dp(3));
        btnSys.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(Route1QuickPanelActivity.this);
                safeStart(new Intent(Settings.ACTION_SETTINGS));
                finish();
            }
        });
        LinearLayout.LayoutParams sysLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        sysLp.leftMargin = dp(6);
        header.addView(btnSys, sysLp);
        wrap.addView(header);

        // ─── 3. TOP 2 FULL-COLOR PILLS (WI-FI / MAGNEMITE & BLUETOOTH / PIKACHU) ───
        LinearLayout pillsRow = new LinearLayout(this);
        pillsRow.setOrientation(LinearLayout.HORIZONTAL);
        pillsRow.setPadding(0, 0, 0, dp(10));

        // Wi-Fi Pill
        wifiPillBg = new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_PILL, d, true, Route1QuickPanelDrawable.RING_GREEN);
        wifiCircleBg = new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_ICON_CIRCLE, d, true, Route1QuickPanelDrawable.RING_GREEN);
        wifiSubTv = new TextView(this);
        View wifiPill = buildTopPill(R.drawable.qtc_magnemite_wifi, "Wi-Fi", wifiSubTv, wifiPillBg, wifiCircleBg, new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(Route1QuickPanelActivity.this);
                openWifiPanel();
            }
        });
        LinearLayout.LayoutParams p1Lp = new LinearLayout.LayoutParams(0, dp(66), 1f);
        p1Lp.rightMargin = dp(5);
        pillsRow.addView(wifiPill, p1Lp);

        // Bluetooth Pill
        btPillBg = new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_PILL, d, false, Route1QuickPanelDrawable.RING_RED);
        btCircleBg = new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_ICON_CIRCLE, d, false, Route1QuickPanelDrawable.RING_RED);
        btSubTv = new TextView(this);
        View btPill = buildTopPill(R.drawable.qtc_pikachu_bt, "Bluetooth", btSubTv, btPillBg, btCircleBg, new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(Route1QuickPanelActivity.this);
                safeStart(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                finish();
            }
        });
        LinearLayout.LayoutParams p2Lp = new LinearLayout.LayoutParams(0, dp(66), 1f);
        p2Lp.leftMargin = dp(5);
        pillsRow.addView(btPill, p2Lp);
        wrap.addView(pillsRow);

        // ─── 4. MAIN 4×5 FULL-COLOR GLOWING BUBBLE GRID ───
        LinearLayout gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        gridContainer.setBackground(new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_PANEL, d, true, Route1QuickPanelDrawable.RING_GOLD));
        gridContainer.setPadding(dp(12), dp(18), dp(12), dp(22));

        // Swipe-up on the bottom edge of the container dismisses the panel cleanly
        gridContainer.setOnTouchListener(new View.OnTouchListener() {
            private float sy = 0f;
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    sy = ev.getRawY();
                } else if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                    if (sy - ev.getRawY() > dp(64)) {
                        dismissPanel();
                        return true;
                    }
                }
                return false;
            }
        });

        torchRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_GOLD);
        flightRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_CYAN);
        powerRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_GREEN);
        dataRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_GREEN);
        locationRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_RED);
        rotateRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_RED);
        soundRing = makeBubbleRing(true, Route1QuickPanelDrawable.RING_GREEN);
        dndRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_PURPLE);
        hotspotRing = makeBubbleRing(false, Route1QuickPanelDrawable.RING_CYAN);

        List<BubbleItem> items = new ArrayList<>();
        // Row 1 — Core System Toggles (ALL full-color Gen 1 Pokémon!)
        items.add(new BubbleItem(R.drawable.qtc_charmander_torch, "Flashlight", torchRing, new Runnable() {
            @Override public void run() { toggleTorch(); }
        }));
        items.add(new BubbleItem(R.drawable.qtc_pidgeot_flight, "Flight", flightRing, new Runnable() {
            @Override public void run() { openSystem(Settings.ACTION_AIRPLANE_MODE_SETTINGS); }
        }));
        items.add(new BubbleItem(R.drawable.qtc_snorlax_power, "Power Save", powerRing, new Runnable() {
            @Override public void run() { openSystem(Settings.ACTION_BATTERY_SAVER_SETTINGS); }
        }));
        items.add(new BubbleItem(R.drawable.qtc_jolteon_data, "Data", dataRing, new Runnable() {
            @Override public void run() { openMobileDataSettings(); }
        }));

        // Row 2 — Sensors & Sound Toggles (ALL full-color Gen 1 Pokémon!)
        items.add(new BubbleItem(R.drawable.qtc_abra_location, "Location", locationRing, new Runnable() {
            @Override public void run() { openSystem(Settings.ACTION_LOCATION_SOURCE_SETTINGS); }
        }));
        items.add(new BubbleItem(R.drawable.qtc_poliwhirl_rotate, "Rotate", rotateRing, new Runnable() {
            @Override public void run() { toggleAutoRotate(); }
        }));
        items.add(new BubbleItem(R.drawable.qtc_jigglypuff_sound, "Sound", soundRing, new Runnable() {
            @Override public void run() { cycleRingerMode(); }
        }));
        items.add(new BubbleItem(R.drawable.qtc_gengar_dnd, "DND", dndRing, new Runnable() {
            @Override public void run() { toggleDnd(); }
        }));

        // Row 3 — Hotspot & Featured Pokémon Shortcuts (ALL full-color!)
        items.add(new BubbleItem(R.drawable.qtc_magneton_hotspot, "Hotspot", hotspotRing, new Runnable() {
            @Override public void run() { openHotspotSettings(); }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_camera, "Camera", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() { openSystem(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA); }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_gallery, "Gallery", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() { openGallery(); }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_battery, "Live Wall", makeBubbleRing(true, Route1QuickPanelDrawable.RING_GOLD), new Runnable() {
            @Override public void run() {
                safeStart(new Intent(Route1QuickPanelActivity.this, LiveWallSetupActivity.class));
                finish();
            }
        }));

        // Row 4 — PokéComm & Utility Apps (ALL full-color!)
        items.add(new BubbleItem(R.drawable.ic_fr_messages, "DEX Chat", makeBubbleRing(true, Route1QuickPanelDrawable.RING_RED), new Runnable() {
            @Override public void run() {
                safeStart(new Intent(Route1QuickPanelActivity.this, MainActivity.class));
                finish();
            }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_contacts, "Contacts", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() {
                safeStart(new Intent(Route1QuickPanelActivity.this, ContactsLauncherActivity.class));
                finish();
            }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_calculator, "Calc", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() { openByCategoryOrPkg(Intent.CATEGORY_APP_CALCULATOR, "com.sec.android.app.popupcalculator", "com.google.android.calculator"); }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_my_files, "Files", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() { openByCategoryOrPkg(null, "com.sec.android.app.myfiles", "com.google.android.apps.nbu.files"); }
        }));

        // Row 5 — Clock, Maps, Weather, Theme Hub (ALL full-color!)
        items.add(new BubbleItem(R.drawable.ic_fr_clock, "Clock", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() { openSystem("android.intent.action.SHOW_ALARMS"); }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_maps, "Maps", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() {
                Intent m = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="));
                safeStart(m);
                finish();
            }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_weather, "Weather", makeBubbleRing(false, Route1QuickPanelDrawable.RING_OFF), new Runnable() {
            @Override public void run() { openByCategoryOrPkg(null, "com.sec.android.daemonapp", "com.google.android.googlequicksearchbox"); }
        }));
        items.add(new BubbleItem(R.drawable.ic_fr_settings, "Theme Hub", makeBubbleRing(true, Route1QuickPanelDrawable.RING_CYAN), new Runnable() {
            @Override public void run() {
                safeStart(new Intent(Route1QuickPanelActivity.this, ThemeSetupActivity.class));
                finish();
            }
        }));

        // Lay out 5 rows × 4 columns cleanly
        for (int r = 0; r < 5; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r > 0) rLp.topMargin = dp(8);
            for (int c = 0; c < 4; c++) {
                BubbleItem bi = items.get(r * 4 + c);
                View cell = buildBubbleCell(bi);
                row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            gridContainer.addView(row, rLp);
        }

        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.topMargin = dp(2);
        wrap.addView(gridContainer, gridLp);

        // ─── 5. GRASSY BRIGHTNESS SLIDER + FULL-COLOR CLEFAIRY NIGHT BUTTON ───
        LinearLayout brRow = new LinearLayout(this);
        brRow.setOrientation(LinearLayout.HORIZONTAL);
        brRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brRowLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brRowLp.topMargin = dp(14);

        brightnessSeek = makeStyledSeekBar(
            new int[] { 0xFF4CD964, 0xFFBCE66B, 0xFFF7C96B },
            0xFFFDF2C8
        );
        brightnessSeek.setMax(255);
        brightnessSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    applySystemBrightness(Math.max(12, progress));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {
                userDraggingBrightness = true;
                if (!Settings.System.canWrite(Route1QuickPanelActivity.this)) {
                    promptWriteSettings("Allow brightness & auto-rotate control directly from the Route 1 Quick Panel?");
                }
            }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                userDraggingBrightness = false;
            }
        });
        FrameLayout brFrame = buildSliderBox(new ColoredSunDrawable(d), brightnessSeek);
        LinearLayout.LayoutParams sLp1 = new LinearLayout.LayoutParams(0, dp(56), 1f);
        sLp1.rightMargin = dp(10);
        brRow.addView(brFrame, sLp1);

        nightBtnRing = new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_ICON_CIRCLE, d, false, Route1QuickPanelDrawable.RING_GOLD);
        View btnNight = buildCircleSpriteButton(R.drawable.qtc_clefairy_night, nightBtnRing, "Night Mode", new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(Route1QuickPanelActivity.this);
                openSystem(Settings.ACTION_DISPLAY_SETTINGS);
            }
        });
        brRow.addView(btnNight, new LinearLayout.LayoutParams(dp(56), dp(56)));
        wrap.addView(brRow, brRowLp);

        // ─── 6. GRASSY VOLUME SLIDER + FULL-COLOR JIGGLYPUFF RINGER BUTTON ───
        LinearLayout volRow = new LinearLayout(this);
        volRow.setOrientation(LinearLayout.HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams volRowLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        volRowLp.topMargin = dp(10);

        volumeSeek = makeStyledSeekBar(
            new int[] { 0xFF2873C4, 0xFF42B5E8, 0xFF83F2FF },
            0xFFD9F9FF
        );
        final AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int maxVol = (am != null) ? Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) : 15;
        volumeSeek.setMax(maxVol);
        volumeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && am != null) {
                    try { am.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0); } catch (Throwable ignored) {}
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { userDraggingVolume = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) { userDraggingVolume = false; }
        });
        FrameLayout volFrame = buildSliderBox(new ColoredSpeakerDrawable(d), volumeSeek);
        LinearLayout.LayoutParams sLp2 = new LinearLayout.LayoutParams(0, dp(56), 1f);
        sLp2.rightMargin = dp(10);
        volRow.addView(volFrame, sLp2);

        ringerBtnRing = new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_ICON_CIRCLE, d, true, Route1QuickPanelDrawable.RING_GOLD);
        View btnRinger = buildCircleSpriteButton(R.drawable.qtc_jigglypuff_sound, ringerBtnRing, "Cycle Ringer", new View.OnClickListener() {
            @Override public void onClick(View v) {
                cycleRingerMode();
            }
        });
        volRow.addView(btnRinger, new LinearLayout.LayoutParams(dp(56), dp(56)));
        wrap.addView(volRow, volRowLp);

        // Centered vertical positioning on tall phones (like Galaxy S24 Ultra 1440×3120)
        FrameLayout.LayoutParams wrapLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        root.addView(wrap, wrapLp);

        // Tap hint positioned cleanly ABOVE gesture navigation bar
        final TextView hint = new TextView(this);
        hint.setText("Tap outside or swipe up to close • Tap ✎ for Edge Handle");
        hint.setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        hint.setTextColor(0xB8D0DFE6);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(12), dp(8), dp(12), dp(28));
        hint.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dismissPanel(); }
        });
        hint.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int navBot = Math.max(dp(20), insets.getSystemWindowInsetBottom() + dp(12));
                v.setPadding(dp(12), dp(8), dp(12), navBot);
                return insets;
            }
        });
        root.addView(hint, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));

        setContentView(root);
    }

    private View buildTopPill(int iconRes, String title, TextView subTv,
                              Route1QuickPanelDrawable pillBg, Route1QuickPanelDrawable circleBg,
                              View.OnClickListener click) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(9), dp(6), dp(12), dp(9));
        pill.setBackground(pillBg);
        pill.setOnClickListener(click);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(circleBg);
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER);
        badge.addView(iv, ivLp);
        pill.addView(badge, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(9), 0, 0, 0);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tvTitle.setTextColor(0xFFF3F6F9);
        tvTitle.setSingleLine(true);

        subTv.setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        subTv.setTextColor(0xFFC2D4DE);
        subTv.setSingleLine(true);
        texts.addView(tvTitle);
        texts.addView(subTv);
        pill.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return pill;
    }

    private Route1QuickPanelDrawable makeBubbleRing(boolean active, int accent) {
        return new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_BUBBLE, d, active, accent);
    }

    private View buildBubbleCell(final BubbleItem bi) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(2), dp(2), dp(2), dp(2));

        final FrameLayout bubble = new FrameLayout(this);
        bubble.setBackground(bi.ringBg);
        ImageView iv = new ImageView(this);
        iv.setImageResource(bi.iconRes);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // 100% FULL-COLOR! Never apply grayscale/dimming ColorFilter!
        FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER);
        bubble.addView(iv, ivLp);
        cell.addView(bubble, new LinearLayout.LayoutParams(dp(58), dp(58)));

        TextView lbl = new TextView(this);
        lbl.setText(bi.label);
        lbl.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f);
        lbl.setTextColor(0xE8E6EEF4);
        lbl.setGravity(Gravity.CENTER);
        lbl.setSingleLine(true);
        lbl.setPadding(0, dp(2), 0, 0);
        cell.addView(lbl);

        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(Route1QuickPanelActivity.this);
                bubble.animate().scaleX(0.88f).scaleY(0.88f).setDuration(75L).withEndAction(new Runnable() {
                    @Override public void run() {
                        bubble.animate().scaleX(1f).scaleY(1f).setDuration(90L).start();
                    }
                }).start();
                bi.action.run();
            }
        });
        return cell;
    }

    private FrameLayout buildSliderBox(Drawable leadIcon, SeekBar sb) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_SLIDER_FRAME, d, true, Route1QuickPanelDrawable.RING_GOLD));
        box.setPadding(dp(12), dp(8), dp(14), dp(8));

        box.addView(sb, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_VERTICAL));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(leadIcon);
        FrameLayout.LayoutParams icLp = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.START | Gravity.CENTER_VERTICAL);
        icLp.leftMargin = dp(8);
        box.addView(icon, icLp);
        return box;
    }

    private SeekBar makeStyledSeekBar(int[] gradColors, int thumbColor) {
        SeekBar sb = new SeekBar(this);
        sb.setSplitTrack(false);
        sb.setPadding(dp(2), 0, dp(2), 0);

        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setShape(GradientDrawable.RECTANGLE);
        trackBg.setCornerRadius(dp(16));
        trackBg.setColor(0x88141E24);
        trackBg.setSize(-1, dp(28));

        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, gradColors);
        fill.setCornerRadius(dp(16));
        fill.setSize(-1, dp(28));

        ClipDrawable clipFill = new ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable ld = new LayerDrawable(new Drawable[] { trackBg, clipFill });
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        sb.setProgressDrawable(ld);

        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setSize(dp(24), dp(24));
        thumb.setColor(thumbColor);
        thumb.setStroke(dp(2), 0xAAFFFFFF);
        sb.setThumb(thumb);
        sb.setThumbOffset(dp(12));
        return sb;
    }

    private View buildCircleSpriteButton(int iconRes, Route1QuickPanelDrawable bg, String desc, View.OnClickListener onClick) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(bg);
        box.setContentDescription(desc);
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        box.addView(iv, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
        box.setOnClickListener(onClick);
        return box;
    }

    // ─── LIVE HARDWARE CONTROLS ───

    private void toggleTorch() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            ensureRearCameraId(cm);
            if (rearCamId == null) {
                Toast.makeText(this, "No rear flash LED detected.", Toast.LENGTH_SHORT).show();
                return;
            }
            torchOn = !torchOn;
            cm.setTorchMode(rearCamId, torchOn);
            torchRing.setState(torchOn, Route1QuickPanelDrawable.RING_GOLD);
            Toast.makeText(this, torchOn ? "Charmander Flame ON!" : "Charmander Flame OFF", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Torch busy or unavailable.", Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleAutoRotate() {
        if (!Settings.System.canWrite(this)) {
            promptWriteSettings("Allow Auto-Rotate & Brightness control from Route 1 Quick Panel?");
            return;
        }
        try {
            int cur = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
            int next = (cur == 1) ? 0 : 1;
            Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, next);
            rotateRing.setState(next == 1, Route1QuickPanelDrawable.RING_RED);
            Toast.makeText(this, next == 1 ? "Poliwhirl Auto-Rotate ON" : "Auto-Rotate LOCKED", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {}
    }

    private void cycleRingerMode() {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        try {
            int cur = am.getRingerMode();
            int next;
            String label;
            if (cur == AudioManager.RINGER_MODE_NORMAL) {
                next = AudioManager.RINGER_MODE_VIBRATE;
                label = "Jigglypuff: VIBRATE";
            } else if (cur == AudioManager.RINGER_MODE_VIBRATE) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && !nm.isNotificationPolicyAccessGranted()) {
                    next = AudioManager.RINGER_MODE_NORMAL;
                    label = "Jigglypuff: SOUND ON (grant DND for Silent)";
                } else {
                    next = AudioManager.RINGER_MODE_SILENT;
                    label = "Jigglypuff: SILENT";
                }
            } else {
                next = AudioManager.RINGER_MODE_NORMAL;
                label = "Jigglypuff: SOUND ON";
            }
            am.setRingerMode(next);
            refreshRingerUI(next);
            Toast.makeText(this, label, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {}
    }

    private void toggleDnd() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (!nm.isNotificationPolicyAccessGranted()) {
            try {
                Toast.makeText(this, "Enable Do Not Disturb access for PokéComm FireRed!", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            } catch (Throwable ignored) {}
            return;
        }
        try {
            int cur = nm.getCurrentInterruptionFilter();
            boolean isOn = (cur != NotificationManager.INTERRUPTION_FILTER_ALL);
            int next = isOn ? NotificationManager.INTERRUPTION_FILTER_ALL : NotificationManager.INTERRUPTION_FILTER_PRIORITY;
            nm.setInterruptionFilter(next);
            dndRing.setState(!isOn, Route1QuickPanelDrawable.RING_PURPLE);
            Toast.makeText(this, !isOn ? "Gengar DND: ON" : "Gengar DND: OFF", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {}
    }

    private void applySystemBrightness(int val) {
        if (!Settings.System.canWrite(this)) return;
        try {
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, val);
        } catch (Throwable ignored) {}
    }

    private void promptWriteSettings(String msg) {
        new AlertDialog.Builder(this)
            .setTitle("Allow System Control")
            .setMessage(msg)
            .setPositiveButton("OPEN SETTING", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    try {
                        Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Throwable ignored) {}
                }
            })
            .setNegativeButton("LATER", null)
            .show();
    }

    private void showHandleConfigDialog() {
        final boolean enabled = GbaPrefs.isQuickPanelHandleEnabled(this);
        final int side = GbaPrefs.getQuickPanelHandleSide(this);
        String[] options = new String[] {
            (enabled ? "Disable" : "Enable") + " Global Edge Pull Handle",
            "Move Handle to " + (side == 1 ? "LEFT Edge" : "RIGHT Edge"),
            "Move Handle HIGHER",
            "Move Handle LOWER",
            "Open Accessibility Settings",
            "Open Theme Setup Hub"
        };
        new AlertDialog.Builder(this)
            .setTitle("Route 1 Quick Panel Handle")
            .setItems(options, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    if (which == 0) {
                        GbaPrefs.setQuickPanelHandleEnabled(Route1QuickPanelActivity.this, !enabled);
                        CharmanderStatusBarService.notifyTuningChanged(Route1QuickPanelActivity.this);
                        Toast.makeText(Route1QuickPanelActivity.this,
                            !enabled ? "Global Edge Handle ENABLED!" : "Global Edge Handle hidden", Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        GbaPrefs.setQuickPanelHandleSide(Route1QuickPanelActivity.this, side == 1 ? 0 : 1);
                        CharmanderStatusBarService.notifyTuningChanged(Route1QuickPanelActivity.this);
                        Toast.makeText(Route1QuickPanelActivity.this,
                            side == 1 ? "Handle moved to LEFT edge" : "Handle moved to RIGHT edge", Toast.LENGTH_SHORT).show();
                    } else if (which == 2) {
                        GbaPrefs.setQuickPanelHandleTopDp(Route1QuickPanelActivity.this,
                            GbaPrefs.getQuickPanelHandleTopDp(Route1QuickPanelActivity.this) - 36f);
                        CharmanderStatusBarService.notifyTuningChanged(Route1QuickPanelActivity.this);
                    } else if (which == 3) {
                        GbaPrefs.setQuickPanelHandleTopDp(Route1QuickPanelActivity.this,
                            GbaPrefs.getQuickPanelHandleTopDp(Route1QuickPanelActivity.this) + 36f);
                        CharmanderStatusBarService.notifyTuningChanged(Route1QuickPanelActivity.this);
                    } else if (which == 4) {
                        safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                        finish();
                    } else if (which == 5) {
                        safeStart(new Intent(Route1QuickPanelActivity.this, ThemeSetupActivity.class));
                        finish();
                    }
                }
            })
            .show();
    }

    // ─── STATE REFRESHERS ───

    private void updateClock() {
        Date now = new Date();
        if (tvClock != null) tvClock.setText(new SimpleDateFormat("h:mm", Locale.getDefault()).format(now));
        if (tvDate != null) tvDate.setText(new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(now));
        if (tvCarrier != null) tvCarrier.setText(getCarrierLabel());
    }

    private String getCarrierLabel() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) {
                String op = tm.getNetworkOperatorName();
                if (op != null && !op.trim().isEmpty()) return op.trim().toUpperCase(Locale.US);
            }
        } catch (Throwable ignored) {}
        return "KANTO · DEX-OS";
    }

    private void refreshAllStates() {
        // Wi-Fi
        boolean wifiOn = false;
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            wifiOn = (wm != null && wm.isWifiEnabled());
        } catch (Throwable ignored) {}
        if (wifiPillBg != null) wifiPillBg.setState(wifiOn, Route1QuickPanelDrawable.RING_GREEN);
        if (wifiCircleBg != null) wifiCircleBg.setState(wifiOn, Route1QuickPanelDrawable.RING_GREEN);
        if (wifiSubTv != null) wifiSubTv.setText(wifiOn ? "Magnemite ON" : "Magnemite OFF");

        // Bluetooth
        boolean btOn = false;
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            btOn = (ba != null && ba.isEnabled());
        } catch (Throwable ignored) {}
        if (btPillBg != null) btPillBg.setState(btOn, Route1QuickPanelDrawable.RING_CYAN);
        if (btCircleBg != null) btCircleBg.setState(btOn, Route1QuickPanelDrawable.RING_RED);
        if (btSubTv != null) btSubTv.setText(btOn ? "Pikachu ON" : "Pikachu OFF");

        // Torch
        if (torchRing != null) torchRing.setState(torchOn, Route1QuickPanelDrawable.RING_GOLD);

        // Flight Mode
        boolean flightOn = Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
        if (flightRing != null) flightRing.setState(flightOn, Route1QuickPanelDrawable.RING_CYAN);

        // Power Save
        boolean psOn = false;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            psOn = (pm != null && pm.isPowerSaveMode());
        } catch (Throwable ignored) {}
        if (powerRing != null) powerRing.setState(psOn, Route1QuickPanelDrawable.RING_GREEN);

        // Mobile Data active check
        boolean dataOn = false;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network n = cm.getActiveNetwork();
                if (n != null) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                    dataOn = (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR));
                }
            }
        } catch (Throwable ignored) {}
        if (dataRing != null) dataRing.setState(dataOn, Route1QuickPanelDrawable.RING_GREEN);

        // Location
        boolean locOn = false;
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) locOn = lm.isLocationEnabled();
                else locOn = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
            }
        } catch (Throwable ignored) {}
        if (locationRing != null) locationRing.setState(locOn, Route1QuickPanelDrawable.RING_RED);

        // Auto-Rotate
        boolean rotOn = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
        if (rotateRing != null) rotateRing.setState(rotOn, Route1QuickPanelDrawable.RING_RED);

        // Sound / Ringer
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            refreshRingerUI(am.getRingerMode());
            if (!userDraggingVolume && volumeSeek != null) {
                volumeSeek.setProgress(am.getStreamVolume(AudioManager.STREAM_MUSIC));
            }
        }

        // DND
        boolean dndOn = false;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) dndOn = (nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL);
        } catch (Throwable ignored) {}
        if (dndRing != null) dndRing.setState(dndOn, Route1QuickPanelDrawable.RING_PURPLE);

        // Night Mode
        int uiMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (nightBtnRing != null) nightBtnRing.setState(uiMode == Configuration.UI_MODE_NIGHT_YES, Route1QuickPanelDrawable.RING_GOLD);

        // Brightness
        if (!userDraggingBrightness && brightnessSeek != null) {
            try {
                int br = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 140);
                brightnessSeek.setProgress(Math.max(0, Math.min(255, br)));
            } catch (Throwable ignored) {}
        }
    }

    private void refreshRingerUI(int mode) {
        int col = Route1QuickPanelDrawable.RING_GREEN;
        if (mode == AudioManager.RINGER_MODE_VIBRATE) col = Route1QuickPanelDrawable.RING_GOLD;
        else if (mode == AudioManager.RINGER_MODE_SILENT) col = Route1QuickPanelDrawable.RING_RED;
        if (soundRing != null) soundRing.setState(true, col);
        if (ringerBtnRing != null) ringerBtnRing.setState(true, col);
    }

    // ─── SYSTEM INTENT HELPERS ───

    private void openWifiPanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                startActivity(new Intent(Settings.Panel.ACTION_WIFI));
                finish();
                return;
            } catch (Throwable ignored) {}
        }
        openSystem(Settings.ACTION_WIFI_SETTINGS);
    }

    private void openMobileDataSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_DATA_ROAMING_SETTINGS);
            startActivity(i);
            finish();
        } catch (Throwable t) {
            openSystem(Settings.ACTION_WIRELESS_SETTINGS);
        }
    }

    private void openHotspotSettings() {
        try {
            Intent i = new Intent();
            i.setComponent(new ComponentName("com.android.settings", "com.android.settings.TetherSettings"));
            startActivity(i);
            finish();
        } catch (Throwable t) {
            openSystem(Settings.ACTION_WIRELESS_SETTINGS);
        }
    }

    private void openGallery() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setType("image/*");
            startActivity(i);
            finish();
        } catch (Throwable ignored) {}
    }

    private void openByCategoryOrPkg(String category, String... pkgs) {
        for (String p : pkgs) {
            try {
                Intent i = getPackageManager().getLaunchIntentForPackage(p);
                if (i != null) { startActivity(i); finish(); return; }
            } catch (Throwable ignored) {}
        }
        if (category != null) {
            try {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(category);
                startActivity(i);
                finish();
            } catch (Throwable ignored) {}
        }
    }

    private void openSystem(String action) {
        safeStart(new Intent(action));
        finish();
    }

    private void safeStart(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException ignored) {
        } catch (Throwable ignored) {}
    }

    // ─── RECEIVERS & TORCH WATCHER ───

    private void registerReceivers() {
        if (receiversRegistered) return;
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        f.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stateReceiver, f);
        }
        receiversRegistered = true;
    }

    private void unregisterReceivers() {
        if (!receiversRegistered) return;
        try { unregisterReceiver(stateReceiver); } catch (Throwable ignored) {}
        receiversRegistered = false;
    }

    private void ensureRearCameraId(CameraManager cm) {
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
        } catch (Throwable ignored) {}
    }

    private void registerTorchWatcher() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            ensureRearCameraId(cm);
            if (torchCallback == null) {
                torchCallback = new CameraManager.TorchCallback() {
                    @Override public void onTorchModeChanged(String cameraId, boolean enabled) {
                        if (cameraId.equals(rearCamId)) {
                            torchOn = enabled;
                            if (torchRing != null) torchRing.setState(torchOn, Route1QuickPanelDrawable.RING_GOLD);
                        }
                    }
                };
                cm.registerTorchCallback(torchCallback, null);
            }
        } catch (Throwable ignored) {}
    }

    private void unregisterTorchWatcher() {
        if (torchCallback == null) return;
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) cm.unregisterTorchCallback(torchCallback);
        } catch (Throwable ignored) {}
        torchCallback = null;
    }

    // ─── SMALL HELPER CLASSES & COLORED VECTOR DRAWABLES ───

    private static final class BubbleItem {
        final int iconRes;
        final String label;
        final Route1QuickPanelDrawable ringBg;
        final Runnable action;
        BubbleItem(int iconRes, String label, Route1QuickPanelDrawable ringBg, Runnable action) {
            this.iconRes = iconRes;
            this.label = label;
            this.ringBg = ringBg;
            this.action = action;
        }
    }

    private static final class ColoredSunDrawable extends Drawable {
        private final float d;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ColoredSunDrawable(float d) { this.d = d; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY(), r = Math.min(b.width(), b.height()) * 0.24f;
            p.setColor(0xFFFFD84D);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.0f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0;
                c.drawLine(cx + (float) Math.cos(a) * (r * 1.45f), cy + (float) Math.sin(a) * (r * 1.45f),
                    cx + (float) Math.cos(a) * (r * 2.0f), cy + (float) Math.sin(a) * (r * 2.0f), p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFB703);
            c.drawCircle(cx, cy, r * 1.15f, p);
            p.setColor(0xFFFFEA8A);
            c.drawCircle(cx - r * 0.2f, cy - r * 0.2f, r * 0.65f, p);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class ColoredSpeakerDrawable extends Drawable {
        private final float d;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ColoredSpeakerDrawable(float d) { this.d = d; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF8BEFFF);
            c.drawRoundRect(new RectF(cx - 8f * d, cy - 3.5f * d, cx - 3f * d, cy + 3.5f * d), 1.5f * d, 1.5f * d, p);
            android.graphics.Path tri = new android.graphics.Path();
            tri.moveTo(cx - 4f * d, cy - 3.5f * d);
            tri.lineTo(cx + 2f * d, cy - 7.5f * d);
            tri.lineTo(cx + 2f * d, cy + 7.5f * d);
            tri.lineTo(cx - 4f * d, cy + 3.5f * d);
            tri.close();
            p.setColor(0xFFD9F9FF);
            c.drawPath(tri, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF5CE1FF);
            c.drawArc(new RectF(cx + 0.5f * d, cy - 4.5f * d, cx + 6.5f * d, cy + 4.5f * d), -48, 96, false, p);
            c.drawArc(new RectF(cx + 2.0f * d, cy - 7.2f * d, cx + 9.5f * d, cy + 7.2f * d), -52, 104, false, p);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class GoldPencilDrawable extends Drawable {
        private final float d;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        GoldPencilDrawable(float d) { this.d = d; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            c.save();
            c.translate(b.exactCenterX(), b.exactCenterY());
            c.rotate(-45f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFF4CF7B);
            c.drawRoundRect(new RectF(-6f * d, -2.6f * d, 5.5f * d, 2.6f * d), 1.2f * d, 1.2f * d, p);
            p.setColor(0xFFFF7A85);
            c.drawRoundRect(new RectF(5.5f * d, -2.6f * d, 8.2f * d, 2.6f * d), 1.2f * d, 1.2f * d, p);
            android.graphics.Path tip = new android.graphics.Path();
            tip.moveTo(-6f * d, -2.6f * d);
            tip.lineTo(-10.5f * d, 0f);
            tip.lineTo(-6f * d, 2.6f * d);
            tip.close();
            p.setColor(0xFFFFF0C8);
            c.drawPath(tip, p);
            c.restore();
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
