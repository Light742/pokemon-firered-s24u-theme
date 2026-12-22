package com.firered.pokecomm;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.app.WallpaperManager;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.widget.EditText;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.provider.Telephony;
import java.util.Locale;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * All-in-One Pokémon FireRed S24 Ultra Theme Setup Hub (v2.1).
 * Bundles:
 *  1. 1-Tap Automatic Lock Screen & Home Screen QHD+ Wallpaper Installer
 *  2. Standard Android Icon Pack (appfilter.xml) + 1-Tap Launch into Samsung Good Lock Theme Park
 *  3. Live Charmander Notification Bar Battery (Status bar icon + Full-color Notification Shade banner)
 *  4. 1-Tap Default SMS Setup & Launcher for PokéComm FireRed GBA Messaging App
 *  5. 1-Tap Export All 18 Raw Transparent PNGs + 3 Wallpapers directly to Gallery
 */
public class ThemeSetupActivity extends Activity {

    private static final int REQ_DEFAULT_SMS = 201;
    private static final int REQ_NOTIF_PERM = 202;

    private final ExecutorService bgExec = Executors.newSingleThreadExecutor();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private TextView badgeWallpapers;
    private TextView badgeIcons;
    private TextView badgeNotifBattery;
    private TextView badgeSms;
    private TextView heroStatus;
    private TextView btnToggleNotifBat;
    private TextView btnSwitchBarStyle;
    private ImageView liveBatteryPreview;
    private ImageView statusBarIconPreview;

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        if (getIntent() != null && getIntent().getBooleanExtra("trigger_update_check", false)) {
            DexAutoUpdater.checkForUpdate(this, true);
        } else {
            DexAutoUpdater.checkAutomaticallyIfDue(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatuses();
    }

    private void buildUi() {
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF16111B);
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
        header.setPadding(dp(14), dp(12), dp(14), dp(14));
        header.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_HEADER, GbaPrefs.FRAME_FIRERED, d));

        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_fr_settings);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        gLp.rightMargin = dp(10);
        header.addView(gear, gLp);

        LinearLayout hCol = new LinearLayout(this);
        hCol.setOrientation(LinearLayout.VERTICAL);
        TextView hTitle = new TextView(this);
        hTitle.setText("FIRERED S24 ULTRA");
        hTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        hTitle.setTextColor(0xFFFFFFFF);
        TextView hSub = new TextView(this);
        hSub.setText("ALL-IN-ONE THEME INSTALLER v5.8 • ROUTE 1 QUICK PANEL");
        hSub.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        hSub.setTextColor(0xFFFFD866);
        hCol.addView(hTitle);
        hCol.addView(hSub);
        header.addView(hCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView chatBtn = makeButton("POKéCOMM ▶", d);
        chatBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                startActivity(new Intent(ThemeSetupActivity.this, MainActivity.class));
            }
        });
        header.addView(chatBtn);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(12), dp(12), dp(24));

        // Hero One-Tap Auto Setup Card
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        heroCard.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_OUTGOING, GbaPrefs.FRAME_OLED_DARK, d));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        liveBatteryPreview = new ImageView(this);
        int liveLvl = CharmanderBatteryRenderer.getLiveBatteryLevel(this);
        boolean chg = CharmanderBatteryRenderer.isCharging(this);
        Bitmap liveBmp = CharmanderBatteryRenderer.renderPeekingStatusBarBattery(
            this, liveLvl, chg, false, GbaPrefs.getOverlayBarTheme(this));
        if (liveBmp != null) liveBatteryPreview.setImageBitmap(liveBmp);
        LinearLayout.LayoutParams lbLp = new LinearLayout.LayoutParams(dp(96), dp(71));
        lbLp.rightMargin = dp(12);
        heroTop.addView(liveBatteryPreview, lbLp);

        LinearLayout heroText = new LinearLayout(this);
        heroText.setOrientation(LinearLayout.VERTICAL);
        TextView ht = new TextView(this);
        ht.setText("ONE-TAP FIRERED SETUP");
        ht.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        ht.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        ht.setTextColor(0xFFFFD166);
        heroStatus = new TextView(this);
        heroStatus.setText("Applies Lock + Home QHD+ wallpapers, starts the live Charmander Notification Bar Battery (" + liveLvl + "%), and opens Theme Park!");
        heroStatus.setTypeface(Typeface.MONOSPACE);
        heroStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        heroStatus.setTextColor(0xFFECE4E6);
        heroText.addView(ht);
        heroText.addView(heroStatus);
        heroTop.addView(heroText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroCard.addView(heroTop);

        TextView btnAll = makeButton("⚡ APPLY FULL FIRERED THEME NOW", d);
        btnAll.setGravity(Gravity.CENTER);
        btnAll.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnAll.setPadding(dp(14), dp(13), dp(14), dp(13));
        btnAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playSendChime(ThemeSetupActivity.this);
                runOneTapAutoSetup();
            }
        });
        LinearLayout.LayoutParams allLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        allLp.topMargin = dp(12);
        heroCard.addView(btnAll, allLp);
        body.addView(heroCard);

        // NEW: Full-Color Route 1 Quick Panel & Global Edge Pull Handle Card
        LinearLayout qpCard = new LinearLayout(this);
        qpCard.setOrientation(LinearLayout.VERTICAL);
        qpCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        qpCard.setBackground(new Route1QuickPanelDrawable(Route1QuickPanelDrawable.TYPE_PANEL, d, true, Route1QuickPanelDrawable.RING_GREEN));
        TextView qpTitle = new TextView(this);
        qpTitle.setText("🌿 ROUTE 1 FULL-COLOR QUICK PANEL");
        qpTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        qpTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        qpTitle.setTextColor(0xFF52E87A);
        TextView qpDesc = new TextView(this);
        boolean edgeOn = GbaPrefs.isQuickPanelHandleEnabled(this);
        boolean svcOn = CharmanderStatusBarService.isServiceEnabled(this);
        qpDesc.setText("100% FULL-COLOR Gen 1 Pokémon bubbles (Magnemite, Pikachu, Charmander, Pidgeot, Snorlax, Abra, Jigglypuff, Poliwhirl, Jolteon, Gengar, Magneton & Clefairy) + grassy Brightness & Volume sliders! Edge handle: "
            + (edgeOn ? (svcOn ? "LIVE ON SCREEN" : "READY (enable Accessibility)") : "OFF") + " • Also swipe down on FireRed Home!");
        qpDesc.setTypeface(Typeface.MONOSPACE);
        qpDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f);
        qpDesc.setTextColor(0xFFE6EEF4);
        LinearLayout qpBtnRow = new LinearLayout(this);
        qpBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qpBtnRowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qpBtnRowLp.topMargin = dp(10);

        TextView btnOpenQp = makeButton("▶ OPEN QUICK PANEL", d);
        btnOpenQp.setGravity(Gravity.CENTER);
        btnOpenQp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        btnOpenQp.setPadding(dp(10), dp(10), dp(10), dp(10));
        btnOpenQp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                startActivity(new Intent(ThemeSetupActivity.this, Route1QuickPanelActivity.class));
            }
        });
        LinearLayout.LayoutParams qpB1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        qpB1.rightMargin = dp(6);
        qpBtnRow.addView(btnOpenQp, qpB1);

        final TextView btnToggleEdge = makeButton(edgeOn ? "HANDLE: ON" : "HANDLE: OFF", d);
        btnToggleEdge.setGravity(Gravity.CENTER);
        btnToggleEdge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        btnToggleEdge.setPadding(dp(10), dp(10), dp(10), dp(10));
        btnToggleEdge.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean now = !GbaPrefs.isQuickPanelHandleEnabled(ThemeSetupActivity.this);
                GbaPrefs.setQuickPanelHandleEnabled(ThemeSetupActivity.this, now);
                CharmanderStatusBarService.notifyTuningChanged(ThemeSetupActivity.this);
                btnToggleEdge.setText(now ? "HANDLE: ON" : "HANDLE: OFF");
                Toast.makeText(ThemeSetupActivity.this,
                    now ? (CharmanderStatusBarService.isServiceEnabled(ThemeSetupActivity.this)
                            ? "Global Edge Pull Handle ENABLED!"
                            : "Enabled! Turn on Accessibility service to show edge tab globally.")
                        : "Global Edge Pull Handle hidden",
                    Toast.LENGTH_SHORT).show();
            }
        });
        qpBtnRow.addView(btnToggleEdge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        qpCard.addView(qpTitle);
        qpCard.addView(qpDesc);
        qpCard.addView(qpBtnRow, qpBtnRowLp);
        LinearLayout.LayoutParams qpCardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qpCardLp.topMargin = dp(10);
        body.addView(qpCard, qpCardLp);

        // NEW: Charmander Evolution Live Wallpaper & Charging Screensaver Card
        LinearLayout lwpCard = new LinearLayout(this);
        lwpCard.setOrientation(LinearLayout.VERTICAL);
        lwpCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        lwpCard.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_MENU_CARD, GbaPrefs.FRAME_OLED_DARK, d));
        TextView lwpTitle = new TextView(this);
        lwpTitle.setText("🔥 EVOLUTION LIVE WALLPAPER & SCREENSAVER");
        lwpTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        lwpTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        lwpTitle.setTextColor(0xFF5CE1FF);
        TextView lwpDesc = new TextView(this);
        lwpDesc.setText("OpenGL ES 2.0 • Charmander → Charmeleon → Charizard → Mega Charizard X • Dual-state charging crossfade, procedural flame, tail calibrator, custom MP4/GIF import & OLED charging saver!");
        lwpDesc.setTypeface(Typeface.MONOSPACE);
        lwpDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        lwpDesc.setTextColor(0xFFDFEAF5);
        LinearLayout.LayoutParams lwpBtnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lwpBtnLp.topMargin = dp(10);
        TextView btnLwp = makeButton("✨ OPEN LIVE WALLPAPER & SAVER STUDIO", d);
        btnLwp.setGravity(Gravity.CENTER);
        btnLwp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btnLwp.setPadding(dp(12), dp(11), dp(12), dp(11));
        btnLwp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                startActivity(new Intent(ThemeSetupActivity.this, LiveWallSetupActivity.class));
            }
        });
        lwpCard.addView(lwpTitle);
        lwpCard.addView(lwpDesc);
        lwpCard.addView(btnLwp, lwpBtnLp);
        LinearLayout.LayoutParams lwpCardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lwpCardLp.topMargin = dp(10);
        body.addView(lwpCard, lwpCardLp);

        // Horizontal Showcase Strip of Bundled Frameless HD Icons
        HorizontalScrollView iconStripScroll = new HorizontalScrollView(this);
        iconStripScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(4), dp(12), dp(4), dp(8));
        int[] previewIcons = new int[] {
            R.drawable.ic_fr_tiktok, R.drawable.ic_fr_gmail, R.drawable.ic_fr_x,
            R.drawable.ic_fr_fili_tv, R.drawable.ic_fr_airbnb, R.drawable.ic_fr_chrome,
            R.drawable.ic_fr_facebook, R.drawable.ic_fr_youtube, R.drawable.ic_fr_messenger,
            R.drawable.ic_fr_chatgpt, R.drawable.ic_fr_gemini, R.drawable.ic_fr_gcash,
            R.drawable.ic_fr_phone, R.drawable.ic_fr_messages, R.drawable.ic_fr_camera,
            R.drawable.ic_fr_gallery, R.drawable.ic_fr_settings, R.drawable.ic_fr_clock,
            R.drawable.ic_fr_calendar, R.drawable.ic_fr_my_files, R.drawable.ic_fr_browser,
            R.drawable.ic_fr_play_store, R.drawable.ic_fr_calculator, R.drawable.ic_fr_contacts,
            R.drawable.ic_fr_samsung_notes, R.drawable.ic_fr_weather, R.drawable.ic_fr_music,
            R.drawable.ic_fr_maps, R.drawable.ic_fr_battery
        };
        for (int resId : previewIcons) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(resId);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(48), dp(48));
            ilp.rightMargin = dp(8);
            strip.addView(iv, ilp);
        }
        iconStripScroll.addView(strip);
        body.addView(iconStripScroll);

        // Step 1 Card: Automatic Wallpapers
        badgeWallpapers = makeStatusBadge("READY");
        body.addView(makeStepCard(
            "1. QHD+ AMOLED WALLPAPERS",
            "Automatically sets Charizard Lock Screen + Obsidian Poké Ball Home Screen (1440×3120).",
            badgeWallpapers,
            "APPLY BOTH WALLPAPERS",
            d,
            new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                    applyBothWallpapers(null);
                }
            }
        ));

        // Step 2 Card: Samsung Good Lock Theme Park (Auto-Registered Icon Pack!)
        badgeIcons = makeStatusBadge("ICON PACK READY");
        body.addView(makeStepCard(
            "2. APPLY ALL 29+ POKÉMON ICONS (THEME PARK)",
            "Includes Core S24 Ultra apps + Facebook (Squirtle), YouTube (Charizard), Messenger (Pikachu), ChatGPT (Alakazam), Gemini (Mew) & GCash (Meowth)! Pick 'PokéComm FireRed' under Iconpack.",
            badgeIcons,
            "OPEN SAMSUNG THEME PARK",
            d,
            new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                    openThemePark();
                }
            }
        ));

        // Step 3 Card: Live Charmander Notification Bar Battery (NOT a home screen widget!)
        badgeNotifBattery = makeStatusBadge("OFF");
        body.addView(makeNotifBatteryCard(d));

        // Step 4 Card: 8 Modern HD Gen 1 Pokémon Quick Panel Tiles + FireRed Colors!
        body.addView(makeQuickPanelTilesCard(d));

        // Step 5 Card: PokéComm FireRed GBA Messaging App
        badgeSms = makeStatusBadge(SmsRepository.isDefaultSmsApp(this) ? "✓ DEFAULT SMS" : "READY");
        body.addView(makeStepCard(
            "5. POKÉDEX MESSENGER (DEX-OS v5.2)",
            "Full modern Pokédex Messenger replacing the old GBA app: DEX Inbox, Active Chat w/ Holo Stat Cards, Live AR Scanner, 6-Mon Party Roster, Kanto Field Radar Map & Trainer ID!",
            badgeSms,
            "SET DEFAULT SMS / OPEN CHAT",
            d,
            new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                    if (SmsRepository.isDefaultSmsApp(ThemeSetupActivity.this)) {
                        startActivity(new Intent(ThemeSetupActivity.this, MainActivity.class));
                    } else {
                        requestDefaultSmsRole();
                    }
                }
            }
        ));

        // Step 5b Card: NEW Built-in FireRed Home Launcher (Glowing Poké Ball + Dynamic Evolution Runner!)
        body.addView(makeFireRedLauncherCard(d));

        // Step 6 Card: DEX-OS Over-The-Air Auto-Updater
        body.addView(makeAutoUpdateCard(d));

        // Bonus Card: Export Raw PNGs & Wallpapers to Gallery
        TextView badgeExport = makeStatusBadge("OPTIONAL");
        body.addView(makeStepCard(
            "BONUS: SAVE RAW PNGs TO GALLERY",
            "Copies all 18 frameless PNG icons + 3 wallpapers (including Pallet Town GBA chat BG) straight into Pictures/PokemonFireRed/.",
            badgeExport,
            "EXPORT TO GALLERY",
            d,
            new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                    exportAssetsToGallery(badgeExport);
                }
            }
        ));

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private TextView tvTuningReadout;
    private TextView btnMaskToggle;
    private TextView btnThemeToggle;

    private LinearLayout makeNotifBatteryCard(float d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        card.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_MENU_CARD, GbaPrefs.FRAME_FIRERED, d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvT = new TextView(this);
        tvT.setText("3. CHARMANDER STATUS BAR BATTERY");
        tvT.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvT.setTextColor(0xFF282838);
        top.addView(tvT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(badgeNotifBattery);
        card.addView(top);

        LinearLayout midRow = new LinearLayout(this);
        midRow.setOrientation(LinearLayout.HORIZONTAL);
        midRow.setGravity(Gravity.CENTER_VERTICAL);
        midRow.setPadding(0, dp(6), 0, dp(8));

        statusBarIconPreview = new ImageView(this);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(84), dp(62));
        pLp.rightMargin = dp(10);
        midRow.addView(statusBarIconPreview, pLp);

        TextView tvD = new TextView(this);
        tvD.setText("Replaces your top-right default status bar battery pill with cute HD peeking Charmander!\n1) Tap '1. UNLOCK RESTRICTED' → tap ⋮ (top-right) → Allow restricted settings.\n2) Tap '2. ENABLE STATUS BAR' → Installed apps → Charmander Status Bar Battery → ON.");
        tvD.setTypeface(Typeface.MONOSPACE);
        tvD.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvD.setTextColor(0xFF4C5568);
        midRow.addView(tvD, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(midRow);

        // 2-Step Enable Buttons (One UI 7 Sideload Unlock + Accessibility Overlay)
        LinearLayout enableRow = new LinearLayout(this);
        enableRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnStep1 = makeButton("1. UNLOCK RESTRICTED", d);
        btnStep1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ThemeSetupActivity.this);
                Toast.makeText(ThemeSetupActivity.this,
                    "In App Info: tap ⋮ (top-right 3 dots) → 'Allow restricted settings', then come back!",
                    Toast.LENGTH_LONG).show();
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        });
        LinearLayout.LayoutParams s1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        s1Lp.rightMargin = dp(6);
        btnStep1.setGravity(Gravity.CENTER);
        enableRow.addView(btnStep1, s1Lp);

        btnToggleNotifBat = makeButton("2. ENABLE STATUS BAR", d);
        btnToggleNotifBat.setGravity(Gravity.CENTER);
        btnToggleNotifBat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                // Stop old v2.1 notification-shade icon if it was running so only the top-right status bar battery shows
                if (GbaPrefs.isNotifBatteryEnabled(ThemeSetupActivity.this)) {
                    CharmanderBatteryService.stop(ThemeSetupActivity.this);
                }
                Toast.makeText(ThemeSetupActivity.this,
                    "Tap 'Installed apps' → 'Charmander Status Bar Battery' → Toggle ON!",
                    Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });
        enableRow.addView(btnToggleNotifBat, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(enableRow);

        // Live Real-Time Calibration Controls (nudges top-right Charmander live!)
        tvTuningReadout = new TextView(this);
        tvTuningReadout.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvTuningReadout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvTuningReadout.setTextColor(0xFF282838);
        tvTuningReadout.setPadding(0, dp(10), 0, dp(4));
        card.addView(tvTuningReadout);

        LinearLayout nudgeRow = new LinearLayout(this);
        nudgeRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = { "◀", "▶", "▲", "▼", "SIZE -", "SIZE +", "RESET" };
        for (int i = 0; i < labels.length; i++) {
            final int actionIdx = i;
            TextView nb = makeButton(labels[i], d);
            nb.setPadding(dp(8), dp(7), dp(8), dp(7));
            nb.setGravity(Gravity.CENTER);
            nb.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playCursorMove(ThemeSetupActivity.this);
                    if (actionIdx == 0) GbaPrefs.setOverlayRightDp(ThemeSetupActivity.this, GbaPrefs.getOverlayRightDp(ThemeSetupActivity.this) + 0.5f);
                    else if (actionIdx == 1) GbaPrefs.setOverlayRightDp(ThemeSetupActivity.this, GbaPrefs.getOverlayRightDp(ThemeSetupActivity.this) - 0.5f);
                    else if (actionIdx == 2) GbaPrefs.setOverlayTopDp(ThemeSetupActivity.this, GbaPrefs.getOverlayTopDp(ThemeSetupActivity.this) - 0.5f);
                    else if (actionIdx == 3) GbaPrefs.setOverlayTopDp(ThemeSetupActivity.this, GbaPrefs.getOverlayTopDp(ThemeSetupActivity.this) + 0.5f);
                    else if (actionIdx == 4) GbaPrefs.setOverlayWidthDp(ThemeSetupActivity.this, GbaPrefs.getOverlayWidthDp(ThemeSetupActivity.this) - 1.0f);
                    else if (actionIdx == 5) GbaPrefs.setOverlayWidthDp(ThemeSetupActivity.this, GbaPrefs.getOverlayWidthDp(ThemeSetupActivity.this) + 1.0f);
                    else GbaPrefs.resetOverlayDefaults(ThemeSetupActivity.this);

                    CharmanderStatusBarService.notifyTuningChanged(ThemeSetupActivity.this);
                    refreshStatuses();
                }
            });
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < labels.length - 1) nLp.rightMargin = dp(4);
            nudgeRow.addView(nb, nLp);
        }
        card.addView(nudgeRow);

        // Mask & Bar Color Theme Toggles
        LinearLayout optRow = new LinearLayout(this);
        optRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams oRowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oRowLp.topMargin = dp(6);

        btnMaskToggle = makeButton("COVER STOCK PILL: ON", d);
        btnMaskToggle.setGravity(Gravity.CENTER);
        btnMaskToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ThemeSetupActivity.this);
                GbaPrefs.setOverlayMaskStock(ThemeSetupActivity.this, !GbaPrefs.isOverlayMaskStock(ThemeSetupActivity.this));
                CharmanderStatusBarService.notifyTuningChanged(ThemeSetupActivity.this);
                refreshStatuses();
            }
        });
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mLp.rightMargin = dp(6);
        optRow.addView(btnMaskToggle, mLp);

        btnThemeToggle = makeButton("BAR: FIRERED GOLD", d);
        btnThemeToggle.setGravity(Gravity.CENTER);
        btnThemeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ThemeSetupActivity.this);
                int next = (GbaPrefs.getOverlayBarTheme(ThemeSetupActivity.this) == GbaPrefs.BAR_THEME_FIRERED)
                    ? GbaPrefs.BAR_THEME_HP_GREEN : GbaPrefs.BAR_THEME_FIRERED;
                GbaPrefs.setOverlayBarTheme(ThemeSetupActivity.this, next);
                CharmanderStatusBarService.notifyTuningChanged(ThemeSetupActivity.this);
                refreshStatuses();
            }
        });
        optRow.addView(btnThemeToggle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(optRow, oRowLp);

        return card;
    }

    private LinearLayout makeQuickPanelTilesCard(float d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        card.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_MENU_CARD, GbaPrefs.FRAME_FIRERED, d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvT = new TextView(this);
        tvT.setText("4. GEN 1 QUICK PANEL TILES");
        tvT.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvT.setTextColor(0xFF282838);
        top.addView(tvT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = makeStatusBadge("8 HD TILES");
        badge.setTextColor(0xFF1F7A3A);
        top.addView(badge);
        card.addView(top);

        TextView tvD = new TextView(this);
        tvD.setText("Tap any Pokémon below to add it to your S24 Ultra Quick Panel (or swipe down Quick Panel → tap ✏️ Edit → drag all 8 in!). Use Theme Park → Quick Panel for crimson/gold colors.");
        tvD.setTypeface(Typeface.MONOSPACE);
        tvD.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvD.setTextColor(0xFF4C5568);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(4);
        dLp.bottomMargin = dp(8);
        card.addView(tvD, dLp);

        // Interactive scrollable showcase of all 8 modern HD Gen 1 Quick Tiles — tapping any tile prompts Android to add it!
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, dp(8));

        final Object[][] tileDefs = new Object[][] {
            { TileFlashlightService.class, R.drawable.qt_charmander_torch, "Flashlight\n(Charmander)", true },
            { TileWifiService.class,       R.drawable.qt_magnemite_wifi,   "Wi-Fi\n(Magnemite)",       true },
            { TileBluetoothService.class,  R.drawable.qt_pikachu_bt,       "Bluetooth\n(Pikachu)",     false },
            { TileFlightService.class,     R.drawable.qt_pidgeot_flight,   "Flight\n(Pidgeot)",        false },
            { TilePowerSaveService.class,  R.drawable.qt_snorlax_power,    "Power Save\n(Snorlax)",    false },
            { TileLocationService.class,   R.drawable.qt_abra_location,    "Location\n(Abra)",         true },
            { TileSoundService.class,      R.drawable.qt_jigglypuff_sound, "Sound\n(Jigglypuff)",      true },
            { TileRotateService.class,     R.drawable.qt_poliwhirl_rotate, "Rotate\n(Poliwhirl)",      false }
        };

        for (final Object[] def : tileDefs) {
            final Class<?> svcClass = (Class<?>) def[0];
            final int iconRes = (Integer) def[1];
            final String lbl = (String) def[2];
            final boolean activePreview = (Boolean) def[3];

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = dp(8);

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(activePreview ? 0xFFD92B2B : 0xFF3E343B);
            circle.setStroke(dp(2), activePreview ? 0xFFFFC43D : 0xFF7A6D74);

            ImageView iv = new ImageView(this);
            iv.setImageResource(iconRes);
            iv.setPadding(dp(11), dp(11), dp(11), dp(11));
            iv.setBackground(circle);
            col.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));

            TextView tl = new TextView(this);
            tl.setText(lbl);
            tl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            tl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            tl.setTextColor(0xFF282838);
            tl.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlLp.topMargin = dp(4);
            col.addView(tl, tlLp);

            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                    requestAddSingleQuickTile(svcClass, lbl.replace("\n", " "), iconRes);
                }
            });
            row.addView(col, cLp);
        }
        hsv.addView(row);
        card.addView(hsv);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnCopyHex = makeButton("COPY FIRERED COLORS", d);
        btnCopyHex.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ThemeSetupActivity.this);
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("FireRed Quick Panel Hex",
                        "Panel BG: #140E14 | Cards: #261820 | Active Tile: #D92B2B | Sliders: #FFB703 | Glow: #FF6B1A"));
                }
                Toast.makeText(ThemeSetupActivity.this, "Copied FireRed Quick Panel hex palette to clipboard!", Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b1Lp.rightMargin = dp(8);
        btnRow.addView(btnCopyHex, b1Lp);

        TextView btnTp = makeButton("THEME PARK COLORS", d);
        btnTp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                openThemePark();
            }
        });
        btnRow.addView(btnTp);
        card.addView(btnRow);

        return card;
    }

    private void requestAddSingleQuickTile(Class<?> svcClass, final String label, int iconRes) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                StatusBarManager sbm = getSystemService(StatusBarManager.class);
                if (sbm != null) {
                    sbm.requestAddTileService(
                        new ComponentName(this, svcClass),
                        label,
                        Icon.createWithResource(this, iconRes),
                        getMainExecutor(),
                        new java.util.function.Consumer<Integer>() {
                            @Override
                            public void accept(Integer resultCode) {
                                if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                                    || resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                                    GbaSoundEngine.playSendChime(ThemeSetupActivity.this);
                                    Toast.makeText(ThemeSetupActivity.this, label + " added to your Quick Panel!", Toast.LENGTH_SHORT).show();
                                }
                            }
                        }
                    );
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        Toast.makeText(this, "Swipe down Quick Panel → tap ✏️ Edit → drag " + label + " into your panel!", Toast.LENGTH_LONG).show();
    }

    private TextView badgeUpdater;
    private TextView tvUpdateUrlDesc;

    private LinearLayout makeAutoUpdateCard(float d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        card.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_MENU_CARD, GbaPrefs.FRAME_FIRERED, d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvT = new TextView(this);
        tvT.setText("6. DEX-OS AUTO-UPDATER");
        tvT.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvT.setTextColor(0xFF282838);
        top.addView(tvT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        badgeUpdater = makeStatusBadge("v" + DexAutoUpdater.getCurrentVersionName(this));
        top.addView(badgeUpdater);
        card.addView(top);

        tvUpdateUrlDesc = new TextView(this);
        tvUpdateUrlDesc.setTypeface(Typeface.MONOSPACE);
        tvUpdateUrlDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvUpdateUrlDesc.setTextColor(0xFF4C5568);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(4);
        dLp.bottomMargin = dp(10);
        card.addView(tvUpdateUrlDesc, dLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnCheck = makeButton("CHECK NOW", d);
        btnCheck.setGravity(Gravity.CENTER);
        btnCheck.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                DexAutoUpdater.checkForUpdate(ThemeSetupActivity.this, true);
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = dp(6);
        row.addView(btnCheck, b1);

        TextView btnUrl = makeButton("SET FEED URL", d);
        btnUrl.setGravity(Gravity.CENTER);
        btnUrl.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ThemeSetupActivity.this);
                showSetUpdateUrlDialog();
            }
        });
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b2.rightMargin = dp(6);
        row.addView(btnUrl, b2);

        TextView btnPreview = makeButton("TEST PROMPT", d);
        btnPreview.setGravity(Gravity.CENTER);
        btnPreview.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                DexAutoUpdater.showDemoUpdatePrompt(ThemeSetupActivity.this);
            }
        });
        row.addView(btnPreview, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);

        return card;
    }

    private void showSetUpdateUrlDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(8));

        final EditText et = new EditText(this);
        et.setHint("https://raw.githubusercontent.com/.../update.json");
        et.setText(DexAutoUpdater.getConfiguredUrl(this));
        et.setTypeface(Typeface.MONOSPACE);
        et.setSingleLine(true);
        box.addView(et);

        new AlertDialog.Builder(this)
            .setTitle("DEX-OS UPDATE FEED URL")
            .setMessage("Paste the HTTPS link to your hosted update.json file (auto-generated alongside every APK build).")
            .setView(box)
            .setPositiveButton("SAVE & CHECK", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    GbaPrefs.setUpdateJsonUrl(ThemeSetupActivity.this, et.getText().toString().trim());
                    refreshStatuses();
                    DexAutoUpdater.checkForUpdate(ThemeSetupActivity.this, true);
                }
            })
            .setNegativeButton("CANCEL", null)
            .show();
    }

    private TextView makeButton(String label, float d) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTextColor(0xFFFFFFFF);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        tv.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_BUTTON, GbaPrefs.FRAME_FIRERED, d));
        return tv;
    }

    private TextView makeStatusBadge(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTextColor(0xFFD92B2B);
        return tv;
    }

    private LinearLayout makeStepCard(String title, String desc, TextView badge, String btnText, float d, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        card.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_MENU_CARD, GbaPrefs.FRAME_FIRERED, d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvT = new TextView(this);
        tvT.setText(title);
        tvT.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvT.setTextColor(0xFF282838);
        top.addView(tvT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(badge);
        card.addView(top);

        TextView tvD = new TextView(this);
        tvD.setText(desc);
        tvD.setTypeface(Typeface.MONOSPACE);
        tvD.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvD.setTextColor(0xFF4C5568);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(4);
        dLp.bottomMargin = dp(10);
        card.addView(tvD, dLp);

        TextView btn = makeButton(btnText, d);
        btn.setGravity(Gravity.CENTER);
        btn.setOnClickListener(click);
        card.addView(btn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return card;
    }

    private void refreshStatuses() {
        int lvl = CharmanderBatteryRenderer.getLiveBatteryLevel(this);
        boolean chg = CharmanderBatteryRenderer.isCharging(this);
        boolean overlayActive = CharmanderStatusBarService.isServiceEnabled(this);
        int barTheme = GbaPrefs.getOverlayBarTheme(this);
        boolean mask = GbaPrefs.isOverlayMaskStock(this);

        // Clean up legacy v2.1 notification-shade battery automatically once the true status-bar overlay is active
        if (overlayActive && GbaPrefs.isNotifBatteryEnabled(this)) {
            CharmanderBatteryService.stop(this);
        }

        Bitmap peekBmp = CharmanderBatteryRenderer.renderPeekingStatusBarBattery(this, lvl, chg, false, barTheme);
        if (peekBmp != null) {
            if (liveBatteryPreview != null) liveBatteryPreview.setImageBitmap(peekBmp);
            if (statusBarIconPreview != null) statusBarIconPreview.setImageBitmap(peekBmp);
        }
        if (badgeNotifBattery != null) {
            badgeNotifBattery.setText(overlayActive ? "✓ ACTIVE " + lvl + "%" : "TAP TO ENABLE");
            badgeNotifBattery.setTextColor(overlayActive ? 0xFF1F7A3A : 0xFFD92B2B);
        }
        if (btnToggleNotifBat != null) {
            btnToggleNotifBat.setText(overlayActive ? "✓ STATUS BAR SETTINGS" : "2. ENABLE STATUS BAR");
        }
        if (tvTuningReadout != null) {
            tvTuningReadout.setText(String.format(Locale.US,
                "LIVE ALIGNMENT:  SIZE %.0fdp  •  RIGHT %.1fdp  •  TOP %.1fdp",
                GbaPrefs.getOverlayWidthDp(this),
                GbaPrefs.getOverlayRightDp(this),
                GbaPrefs.getOverlayTopDp(this)));
        }
        if (btnMaskToggle != null) {
            btnMaskToggle.setText("COVER STOCK PILL: " + (mask ? "ON" : "OFF"));
        }
        if (btnThemeToggle != null) {
            btnThemeToggle.setText(barTheme == GbaPrefs.BAR_THEME_FIRERED ? "BAR: FIRERED GOLD" : "BAR: HP GREEN");
        }
        if (badgeSms != null) {
            badgeSms.setText(SmsRepository.isDefaultSmsApp(this) ? "✓ DEFAULT SMS" : "READY");
            badgeSms.setTextColor(SmsRepository.isDefaultSmsApp(this) ? 0xFF1F7A3A : 0xFFD92B2B);
        }
        if (tvUpdateUrlDesc != null && badgeUpdater != null) {
            String u = DexAutoUpdater.getConfiguredUrl(this);
            boolean linked = u != null && u.length() > 0;
            badgeUpdater.setText(linked ? "✓ AUTO-CHECK ON" : "BUILD #" + DexAutoUpdater.getCurrentVersionCode(this));
            badgeUpdater.setTextColor(linked ? 0xFF1F7A3A : 0xFFD92B2B);
            tvUpdateUrlDesc.setText(linked
                ? "Installed: v" + DexAutoUpdater.getCurrentVersionName(this) + " (Build #" + DexAutoUpdater.getCurrentVersionCode(this) + ")\nFeed: " + u
                : "Automatically prompts users to download & install newer APKs (with SHA-256 verification). Host the generated update.json on GitHub/HTTPS & paste its link via SET FEED URL.");
        }
    }

    private void enableNotifBattery() {
        if (!CharmanderStatusBarService.isServiceEnabled(this)) {
            Toast.makeText(this,
                "Enable 'Charmander Status Bar Battery' under Installed apps (unlock Restricted settings in App Info first if dimmed)!",
                Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF_PERM && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            enableNotifBattery();
        }
    }

    private void runOneTapAutoSetup() {
        heroStatus.setText("Applying Charizard Lock Screen & Obsidian Home Screen wallpapers...");
        applyBothWallpapers(new Runnable() {
            @Override
            public void run() {
                heroStatus.setText("✓ Wallpapers applied! Activating live Charmander Notification Bar Battery...");
                enableNotifBattery();
                uiHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ThemeSetupActivity.this,
                            "Wallpapers & Notification Bar Battery active! Tap 'OPEN SAMSUNG THEME PARK' for all 17 icons.",
                            Toast.LENGTH_LONG).show();
                    }
                }, 900L);
            }
        });
    }

    private void applyBothWallpapers(final Runnable onDone) {
        badgeWallpapers.setText("APPLYING...");
        bgExec.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    WallpaperManager wm = WallpaperManager.getInstance(ThemeSetupActivity.this);
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inScaled = false;

                    Bitmap lockBmp = BitmapFactory.decodeResource(getResources(), R.drawable.wall_lockscreen_charizard, opts);
                    if (lockBmp != null) {
                        wm.setBitmap(lockBmp, null, true, WallpaperManager.FLAG_LOCK);
                        lockBmp.recycle();
                    }
                    Bitmap homeBmp = BitmapFactory.decodeResource(getResources(), R.drawable.wall_homescreen_amoled, opts);
                    if (homeBmp != null) {
                        wm.setBitmap(homeBmp, null, true, WallpaperManager.FLAG_SYSTEM);
                        homeBmp.recycle();
                    }
                    uiHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            GbaSoundEngine.playReceiveChime(ThemeSetupActivity.this);
                            badgeWallpapers.setText("✓ APPLIED!");
                            badgeWallpapers.setTextColor(0xFF1F7A3A);
                            Toast.makeText(ThemeSetupActivity.this, "Charizard Lock Screen & FireRed Home Screen applied!", Toast.LENGTH_SHORT).show();
                            if (onDone != null) onDone.run();
                        }
                    });
                } catch (final Throwable e) {
                    uiHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            badgeWallpapers.setText("RETRY");
                            Toast.makeText(ThemeSetupActivity.this, "Wallpaper error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    private void openThemePark() {
        String[] pkgs = new String[] {
            "com.samsung.android.themedesigner",
            "com.samsung.android.goodlock"
        };
        for (String pkg : pkgs) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) {
                badgeIcons.setText("✓ THEME PARK OPENED");
                badgeIcons.setTextColor(0xFF1F7A3A);
                Toast.makeText(this, "Tap Icon → Create New → Iconpack → PokéComm FireRed → Apply!", Toast.LENGTH_LONG).show();
                startActivity(launch);
                return;
            }
        }
        try {
            Intent store = new Intent(Intent.ACTION_VIEW, Uri.parse("samsungapps://ProductDetail/com.samsung.android.themedesigner"));
            startActivity(store);
        } catch (Throwable e) {
            Toast.makeText(this, "Install Good Lock & Theme Park from Galaxy Store, then pick 'PokéComm FireRed' under Iconpack!", Toast.LENGTH_LONG).show();
        }
    }

    private void requestDefaultSmsRole() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager rm = getSystemService(RoleManager.class);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS)) {
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_SMS), REQ_DEFAULT_SMS);
                    return;
                }
            }
            Intent intent = new Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT);
            intent.putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, getPackageName());
            startActivityForResult(intent, REQ_DEFAULT_SMS);
        } catch (Throwable e) {
            startActivity(new Intent(this, MainActivity.class));
        }
    }

    private void exportAssetsToGallery(final TextView badge) {
        badge.setText("SAVING...");
        bgExec.execute(new Runnable() {
            @Override
            public void run() {
                Object[][] items = new Object[][] {
                    { R.drawable.ic_fr_phone, "01_phone.png", "image/png" },
                    { R.drawable.ic_fr_messages, "02_messages.png", "image/png" },
                    { R.drawable.ic_fr_camera, "03_camera.png", "image/png" },
                    { R.drawable.ic_fr_gallery, "04_gallery.png", "image/png" },
                    { R.drawable.ic_fr_settings, "05_settings.png", "image/png" },
                    { R.drawable.ic_fr_clock, "06_clock.png", "image/png" },
                    { R.drawable.ic_fr_calendar, "07_calendar.png", "image/png" },
                    { R.drawable.ic_fr_my_files, "08_my_files.png", "image/png" },
                    { R.drawable.ic_fr_browser, "09_browser.png", "image/png" },
                    { R.drawable.ic_fr_play_store, "10_play_store.png", "image/png" },
                    { R.drawable.ic_fr_calculator, "11_calculator.png", "image/png" },
                    { R.drawable.ic_fr_contacts, "12_contacts.png", "image/png" },
                    { R.drawable.ic_fr_samsung_notes, "13_samsung_notes.png", "image/png" },
                    { R.drawable.ic_fr_weather, "14_weather.png", "image/png" },
                    { R.drawable.ic_fr_music, "15_music.png", "image/png" },
                    { R.drawable.ic_fr_maps, "16_maps.png", "image/png" },
                    { R.drawable.ic_fr_battery, "17_battery.png", "image/png" },
                    { R.drawable.ic_fr_battery_blank, "17b_battery_kwgt_blank.png", "image/png" },
                    { R.drawable.ic_fr_facebook, "19_facebook_squirtle.png", "image/png" },
                    { R.drawable.ic_fr_youtube, "20_youtube_charizard.png", "image/png" },
                    { R.drawable.ic_fr_messenger, "21_messenger_pikachu.png", "image/png" },
                    { R.drawable.ic_fr_chatgpt, "22_chatgpt_alakazam.png", "image/png" },
                    { R.drawable.ic_fr_gemini, "23_gemini_mew.png", "image/png" },
                    { R.drawable.ic_fr_gcash, "24_gcash_meowth.png", "image/png" },
                    { R.drawable.wall_lockscreen_charizard, "S24U_LockScreen_Charizard.jpg", "image/jpeg" },
                    { R.drawable.wall_homescreen_amoled, "S24U_HomeScreen_FireRed_AMOLED.jpg", "image/jpeg" },
                    { R.drawable.bg_pallet_town, "S24U_ChatBG_PalletTown_GBA.jpg", "image/jpeg" }
                };
                int saved = 0;
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inScaled = false;
                for (Object[] row : items) {
                    try {
                        int resId = (Integer) row[0];
                        String fname = (String) row[1];
                        String mime = (String) row[2];
                        Bitmap b = BitmapFactory.decodeResource(getResources(), resId, opts);
                        if (b == null) continue;
                        ContentValues cv = new ContentValues();
                        cv.put(MediaStore.Images.Media.DISPLAY_NAME, fname);
                        cv.put(MediaStore.Images.Media.MIME_TYPE, mime);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PokemonFireRed");
                        }
                        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                        if (uri != null) {
                            OutputStream os = getContentResolver().openOutputStream(uri);
                            if (os != null) {
                                b.compress("image/png".equals(mime) ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 95, os);
                                os.close();
                                saved++;
                            }
                        }
                        b.recycle();
                    } catch (Throwable ignored) {
                    }
                }
                final int count = saved;
                uiHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        GbaSoundEngine.playSendChime(ThemeSetupActivity.this);
                        badge.setText("✓ SAVED " + count);
                        badge.setTextColor(0xFF1F7A3A);
                        Toast.makeText(ThemeSetupActivity.this, "Saved " + count + " FireRed assets to Pictures/PokemonFireRed/", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private View makeFireRedLauncherCard(final float d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(new GbaFrameDrawable(GbaFrameDrawable.TYPE_MENU_CARD, GbaPrefs.FRAME_FIRERED, d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvT = new TextView(this);
        tvT.setText("★ NEW: FIRERED HOME LAUNCHER");
        tvT.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f);
        tvT.setTextColor(0xFF9E1B20);
        top.addView(tvT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = makeStatusBadge("OPTIONAL");
        badge.setTextColor(0xFF1F7A3A);
        top.addView(badge);
        card.addView(top);

        TextView tvD = new TextView(this);
        tvD.setText("Replaces One UI's fade-out with a glowing Poké Ball swipe-up transition, vertical App List (with all 24 custom FireRed icons), and a right-side rotating Poké Ball wheel with running Charmander → Charmeleon → Charizard! Reversible back to One UI Home anytime.");
        tvD.setTypeface(Typeface.MONOSPACE);
        tvD.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.6f);
        tvD.setTextColor(0xFF4C5568);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(4);
        dLp.bottomMargin = dp(8);
        card.addView(tvD, dLp);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnPreview = makeButton("PREVIEW LAUNCHER", d);
        btnPreview.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                startActivity(new Intent(ThemeSetupActivity.this, FireRedHomeActivity.class));
            }
        });
        LinearLayout.LayoutParams r1p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        r1p1.rightMargin = dp(6);
        row1.addView(btnPreview, r1p1);

        TextView btnSetHome = makeButton("SET DEFAULT HOME", d);
        btnSetHome.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(ThemeSetupActivity.this);
                openDefaultHomeChooser();
            }
        });
        row1.addView(btnSetHome, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row1);

        final String[] modeLabels = new String[] {
            "RUNNER: DYNAMIC EVO (Mander → Meleon → Zard)",
            "RUNNER: CHARMANDER ONLY",
            "RUNNER: CHARIZARD ONLY"
        };
        final TextView btnMode = makeButton(modeLabels[GbaPrefs.getLauncherRunnerMode(this) % 3], d);
        btnMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ThemeSetupActivity.this);
                int next = (GbaPrefs.getLauncherRunnerMode(ThemeSetupActivity.this) + 1) % 3;
                GbaPrefs.setLauncherRunnerMode(ThemeSetupActivity.this, next);
                btnMode.setText(modeLabels[next]);
                Toast.makeText(ThemeSetupActivity.this, modeLabels[next], Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mLp.topMargin = dp(6);
        card.addView(btnMode, mLp);
        return card;
    }

    private void openDefaultHomeChooser() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager rm = getSystemService(RoleManager.class);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 501);
                    return;
                }
            }
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Throwable e) {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (Throwable e2) {
                Toast.makeText(this, "Open Settings → Apps → Default apps → Home app → FireRed Home", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_DEFAULT_SMS) {
            refreshStatuses();
        }
    }
}
