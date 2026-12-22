package com.firered.pokecomm;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Built-in FireRed Home Launcher for Samsung Galaxy S24 Ultra (1440 x 3120, 120Hz):
 *   1. Replaces One UI Home's default swipe-up fade-out with a real-time glowing Poké Ball
 *      energy transition (PokeBallGlowView) synced 1:1 to your finger position.
 *   2. Vertical App List Drawer (left 64%) with all 24 custom Gen 1 FireRed icons + live search.
 *   3. Right-side rotating glossy FireRed Poké Ball wheel + Dynamic Evolution runner
 *      (Charmander -> Charmeleon -> Charizard) running clockwise/counterclockwise with scroll!
 */
public class FireRedHomeActivity extends Activity {

    private PokeBallGlowView glowView;
    private View homeChrome;
    private View drawerLayer;
    private TextView clockTv;
    private TextView dateTv;
    private EditText searchBox;
    private ListView appListView;
    private AppListAdapter appAdapter;
    private PokeScrollWheelView scrollWheel;

    private final List<AppCatalogRepository.AppEntry> allApps = new ArrayList<>();
    private final List<AppCatalogRepository.AppEntry> filteredApps = new ArrayList<>();

    private float drawerProgress = 0f; // 0 = Home, 1 = Drawer open
    private boolean isDrawerOpen = false;
    private boolean isDraggingSwipe = false;
    private float downY = 0f;
    private float downX = 0f;
    private float touchSlop = 24f;
    private VelocityTracker velocityTracker;
    private ValueAnimator snapAnim;

    // Exact scroll-delta tracking for smooth clockwise/counterclockwise wheel rotation
    private int lastFirstVisible = -1;
    private int lastFirstChildTop = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private float idlePhase = 0f;
    private final Runnable idlePulseLoop = new Runnable() {
        @Override
        public void run() {
            if (!isDrawerOpen && drawerProgress < 0.05f && glowView != null) {
                idlePhase += 0.09f;
                glowView.setIdlePhase(idlePhase);
            }
            handler.postDelayed(this, 50L);
        }
    };

    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { updateClock(); }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { reloadApps(true); }
    };

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );

        buildUi();
        updateClock();
        reloadApps(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Pressing Home while Drawer is open smoothly returns to Home Screen
        if (isDrawerOpen) {
            if (searchBox != null) searchBox.setText("");
            animateDrawerTo(0f);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateClock();
        try {
            IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
            IntentFilter pf = new IntentFilter();
            pf.addAction(Intent.ACTION_PACKAGE_ADDED);
            pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pf.addDataScheme("package");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(timeReceiver, tf, Context.RECEIVER_NOT_EXPORTED);
                registerReceiver(pkgReceiver, pf, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(timeReceiver, tf);
                registerReceiver(pkgReceiver, pf);
            }
        } catch (Throwable ignored) {
        }
        handler.post(idlePulseLoop);
        if (scrollWheel != null) scrollWheel.startLoop();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(idlePulseLoop);
        if (scrollWheel != null) scrollWheel.stopLoop();
        try { unregisterReceiver(timeReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(pkgReceiver); } catch (Throwable ignored) {}
    }

    @Override
    public void onBackPressed() {
        if (isDrawerOpen) {
            if (searchBox != null && searchBox.getText().length() > 0) {
                searchBox.setText("");
            } else {
                animateDrawerTo(0f);
            }
        }
        // On a Home launcher, Back at the home screen does nothing
    }

    private void buildUi() {
        final float d = getResources().getDisplayMetrics().density;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0A080C);

        // 1. Full-Bleed FireRed AMOLED Poké Ball Wallpaper
        ImageView wall = new ImageView(this);
        wall.setImageResource(R.drawable.wall_homescreen_amoled);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wall, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2. Real-Time Progressive Poké Ball Glow Transition Overlay
        glowView = new PokeBallGlowView(this);
        root.addView(glowView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 3. Home Screen Chrome (Minimal FireRed Clock + Date + Swipe Hint + 4-Icon Dock)
        final LinearLayout homeCol = new LinearLayout(this);
        homeCol.setOrientation(LinearLayout.VERTICAL);
        // Also center dock content nicely and stop soft keyboard from popping unexpectedly
        homeCol.setGravity(Gravity.CENTER_HORIZONTAL);
        homeCol.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop() + dp(28),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom() + dp(18)
                );
                return insets;
            }
        });

        clockTv = new TextView(this);
        clockTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        clockTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 62f);
        clockTv.setTextColor(0xFFFFF6E5);
        clockTv.setGravity(Gravity.CENTER_HORIZONTAL);
        clockTv.setShadowLayer(12f, 0f, 3f, 0xCC9E1B20);
        homeCol.addView(clockTv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dateTv = new TextView(this);
        dateTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        dateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        dateTv.setLetterSpacing(0.14f);
        dateTv.setGravity(Gravity.CENTER_HORIZONTAL);
        dateTv.setTextColor(0xFFFFB703);
        homeCol.addView(dateTv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Open space showcasing the glowing embossed Poké Ball wallpaper!
        homeCol.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        // Subtle Swipe-Up Hint
        TextView hintTv = new TextView(this);
        hintTv.setText("▲  SWIPE UP TO IGNITE POKÉ BALL  ▲");
        hintTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hintTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        hintTv.setLetterSpacing(0.10f);
        hintTv.setTextColor(0xCCFFD878);
        hintTv.setGravity(Gravity.CENTER_HORIZONTAL);
        hintTv.setPadding(0, 0, 0, dp(16));
        hintTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { animateDrawerTo(1f); }
        });
        homeCol.addView(hintTv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Clean 4-Icon FireRed Dock (Phone, Pokédex Messenger, Camera, Contacts)
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(dp(18), dp(12), dp(18), dp(12));
        dock.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dockLp.setMargins(dp(20), 0, dp(20), dp(6));

        addDockIcon(dock, R.drawable.ic_fr_phone, "Phone", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(Intent.ACTION_DIAL)); } catch (Throwable ignored) {}
            }
        });
        addDockIcon(dock, R.drawable.ic_fr_messages, "DEX Chat", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(FireRedHomeActivity.this, MainActivity.class));
            }
        });
        addDockIcon(dock, R.drawable.ic_fr_camera, "Camera", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); } catch (Throwable ignored) {}
            }
        });
        addDockIcon(dock, R.drawable.ic_fr_contacts, "Contacts", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(FireRedHomeActivity.this, ContactsLauncherActivity.class));
            }
        });
        homeCol.addView(dock, dockLp);

        homeChrome = homeCol;
        root.addView(homeCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 4. Vertical App List Drawer + Route 1 Forest Backdrop + Rotating Poké Ball & Dynamic Evolution Runner
        final FrameLayout drawerFrame = new FrameLayout(this);
        drawerFrame.setVisibility(View.INVISIBLE);
        drawerFrame.setAlpha(0f);

        ImageView forestBg = new ImageView(this);
        forestBg.setImageResource(R.drawable.drawer_bg_route1);
        forestBg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        drawerFrame.addView(forestBg, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final LinearLayout drawer = new LinearLayout(this);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(0x4409121A); // soft twilight tint letting Route 1 forest shine cleanly!
        drawer.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop() + dp(10),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom()
                );
                return insets;
            }
        });
        drawerFrame.addView(drawer, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top Search & Close Header
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(12), dp(6), dp(12), dp(8));

        searchBox = new EditText(this);
        searchBox.setHint("🔍  Search installed apps...");
        searchBox.setHintTextColor(0xFFAABCCB);
        searchBox.setTextColor(0xFFFFFFFF);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        searchBox.setPadding(dp(16), dp(11), dp(16), dp(11));
        searchBox.setBackground(new Route1CardDrawable(Route1CardDrawable.MODE_SEARCH, d, 1f, false));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sLp.rightMargin = dp(8);
        topBar.addView(searchBox, sLp);

        TextView closeBtn = new TextView(this);
        closeBtn.setText("▼");
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        closeBtn.setTextColor(0xFFFFD036);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_AVATAR_RING, d, 0xCCFFD036));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(FireRedHomeActivity.this);
                animateDrawerTo(0f);
            }
        });
        topBar.addView(closeBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));
        drawer.addView(topBar);

        // Split Body: Left 64% Vertical App List | Right 36% Rotating Poké Ball + Running Evolution
        LinearLayout splitBody = new LinearLayout(this);
        splitBody.setOrientation(LinearLayout.HORIZONTAL);

        // Wrap ListView in a FrameLayout to overlay sleek top & bottom scroll fade-out vignettes!
        FrameLayout listWrap = new FrameLayout(this);

        appListView = new ListView(this);
        appListView.setDivider(null);
        appListView.setDividerHeight(dp(6));
        appListView.setPadding(dp(12), dp(14), dp(4), dp(24));
        appListView.setClipToPadding(false);
        appListView.setVerticalScrollBarEnabled(false);
        appListView.setVerticalFadingEdgeEnabled(true);
        appListView.setFadingEdgeLength(dp(62));
        appListView.setBackgroundColor(Color.TRANSPARENT);

        appAdapter = new AppListAdapter();
        appListView.setAdapter(appAdapter);

        final android.os.Handler scrollFxHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        final float[] centerRedStrength = { 0f }; // 0 = resting, 1 = glowing FireRed highlight on center app!
        final Runnable fadeRedCenterRunnable = new Runnable() {
            @Override
            public void run() {
                if (centerRedStrength[0] <= 0.01f) {
                    centerRedStrength[0] = 0f;
                    applyListScrollFx(0f);
                    return;
                }
                centerRedStrength[0] = Math.max(0f, centerRedStrength[0] - 0.065f);
                applyListScrollFx(centerRedStrength[0]);
                if (centerRedStrength[0] > 0.01f) {
                    scrollFxHandler.postDelayed(this, 16L);
                }
            }
        };

        appListView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                GbaSoundEngine.playMenuSelect(FireRedHomeActivity.this);
                AppCatalogRepository.launchApp(FireRedHomeActivity.this, filteredApps.get(position));
            }
        });
        appListView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showAppOptions(filteredApps.get(position));
                return true;
            }
        });

        appListView.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
                if (scrollState == SCROLL_STATE_TOUCH_SCROLL || scrollState == SCROLL_STATE_FLING) {
                    scrollFxHandler.removeCallbacks(fadeRedCenterRunnable);
                    centerRedStrength[0] = 1f;
                    applyListScrollFx(1f);
                } else {
                    scrollFxHandler.removeCallbacks(fadeRedCenterRunnable);
                    scrollFxHandler.postDelayed(fadeRedCenterRunnable, 140L);
                }
            }

            @Override
            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {
                if (scrollWheel == null || totalItemCount <= 0) return;
                View topChild = view.getChildAt(0);
                int topY = (topChild == null) ? 0 : topChild.getTop();
                float dy = 0f;

                if (lastFirstVisible >= 0) {
                    if (firstVisibleItem == lastFirstVisible) {
                        dy = lastFirstChildTop - topY;
                    } else {
                        int approxRowH = (topChild != null && topChild.getHeight() > 0) ? topChild.getHeight() + dp(6) : dp(62);
                        dy = (firstVisibleItem - lastFirstVisible) * approxRowH + (lastFirstChildTop - topY);
                    }
                }
                lastFirstVisible = firstVisibleItem;
                lastFirstChildTop = topY;

                float rowFrac = 0f;
                if (topChild != null && topChild.getHeight() > 0) {
                    int rowStep = topChild.getHeight() + dp(6);
                    rowFrac = Math.max(0f, Math.min(1f, (-topChild.getTop()) / (float) rowStep));
                }
                int maxFirst = Math.max(1, totalItemCount - Math.max(1, visibleItemCount));
                float frac = Math.max(0f, Math.min(1f, (firstVisibleItem + rowFrac) / (float) maxFirst));
                String letter = (firstVisibleItem >= 0 && firstVisibleItem < filteredApps.size())
                    ? filteredApps.get(firstVisibleItem).firstLetter() : "A";
                scrollWheel.onListScrolled(dy, frac, letter);

                // Smooth live fading-end scale/alpha + glowing red center highlight!
                if (Math.abs(dy) > 0.5f) {
                    centerRedStrength[0] = Math.min(1f, centerRedStrength[0] + 0.35f);
                }
                applyListScrollFx(centerRedStrength[0]);
            }
        });
        listWrap.addView(appListView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Subtle Route 1 twilight edge fade masks top & bottom so scrolling ends dissolve seamlessly!
        View topFade = new View(this);
        topFade.setBackground(new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0xCC0D181E, 0x000D181E }
        ));
        listWrap.addView(topFade, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(26), Gravity.TOP));

        View botFade = new View(this);
        botFade.setBackground(new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP,
            new int[] { 0xCC0D181E, 0x000D181E }
        ));
        listWrap.addView(botFade, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(32), Gravity.BOTTOM));

        splitBody.addView(listWrap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.64f));

        // Right-side Spinning FireRed Poké Ball + Dynamic Evolution Runner
        scrollWheel = new PokeScrollWheelView(this);
        scrollWheel.setOnScrubListener(new PokeScrollWheelView.OnScrubListener() {
            @Override
            public void onScrubFraction(float fraction01) {
                if (filteredApps.isEmpty()) return;
                int visCount = Math.max(1, appListView.getLastVisiblePosition() - appListView.getFirstVisiblePosition() + 1);
                int maxFirst = Math.max(0, filteredApps.size() - visCount);
                int target = Math.max(0, Math.min(maxFirst, Math.round(fraction01 * maxFirst)));
                appListView.setSelection(target);
            }
        });
        splitBody.addView(scrollWheel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.36f));

        drawer.addView(splitBody, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        drawerLayer = drawerFrame;
        root.addView(drawerFrame, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
    }

    private void addDockIcon(LinearLayout dock, int iconRes, String label, View.OnClickListener click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setOnClickListener(click);

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        col.addView(iv, new LinearLayout.LayoutParams(dp(50), dp(50)));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tv.setTextColor(0xFFEBF4FC);
        tv.setPadding(0, dp(4), 0, 0);
        col.addView(tv);

        dock.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        // Only intercept vertical swipe-up gesture when on the Home Screen
        if (!isDrawerOpen) {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                downX = ev.getRawX();
                downY = ev.getRawY();
                isDraggingSwipe = false;
                if (velocityTracker != null) velocityTracker.recycle();
                velocityTracker = VelocityTracker.obtain();
                velocityTracker.addMovement(ev);
            } else if (act == MotionEvent.ACTION_MOVE) {
                if (velocityTracker != null) velocityTracker.addMovement(ev);
                float dx = ev.getRawX() - downX;
                float dy = downY - ev.getRawY(); // positive when swiping UP
                if (!isDraggingSwipe && dy > touchSlop && dy > Math.abs(dx) * 1.1f) {
                    isDraggingSwipe = true;
                    if (snapAnim != null) snapAnim.cancel();
                } else if (!isDraggingSwipe && (-dy) > touchSlop * 1.4f && (-dy) > Math.abs(dx) * 1.2f) {
                    // Swipe DOWN on FireRed Home -> Open full-color Route 1 Quick Panel!
                    isDraggingSwipe = false;
                    downY = ev.getRawY();
                    try {
                        GbaSoundEngine.playCursorMove(this);
                        Intent qp = new Intent(this, Route1QuickPanelActivity.class);
                        qp.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                        startActivity(qp);
                    } catch (Throwable ignored) {}
                    return true;
                }
                if (isDraggingSwipe) {
                    float dragRange = Math.max(dp(260), getResources().getDisplayMetrics().heightPixels * 0.42f);
                    float p = Math.max(0f, Math.min(1f, dy / dragRange));
                    applyDrawerProgress(p);
                    return true;
                }
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                if (isDraggingSwipe) {
                    float yVel = 0f;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000);
                        yVel = -velocityTracker.getYVelocity(); // positive upward
                        velocityTracker.recycle();
                        velocityTracker = null;
                    }
                    isDraggingSwipe = false;
                    boolean shouldOpen = (drawerProgress >= 0.22f) || (yVel > 800f);
                    animateDrawerTo(shouldOpen ? 1f : 0f);
                    return true;
                }
                if (velocityTracker != null) {
                    velocityTracker.recycle();
                    velocityTracker = null;
                }
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (glowView != null) glowView.releaseBitmaps();
        if (scrollWheel != null) scrollWheel.releaseBitmaps();
    }

    private void applyDrawerProgress(float p) {
        drawerProgress = Math.max(0f, Math.min(1f, p));
        if (glowView != null) glowView.setGlowProgress(drawerProgress);

        // Fade out Home clock/date/dock cleanly right as the cyan silk ribbon starts rising
        if (homeChrome != null) {
            homeChrome.setAlpha(Math.max(0f, 1f - drawerProgress * 4.2f));
            homeChrome.setTranslationY(-drawerProgress * dp(44));
            homeChrome.setVisibility(drawerProgress > 0.28f ? View.INVISIBLE : View.VISIBLE);
        }

        // Let the epic neon Poké Ball bloom breathe before the App List Drawer smoothly glides in
        if (drawerLayer != null) {
            float reveal = Math.max(0f, (drawerProgress - 0.60f) / 0.40f);
            drawerLayer.setVisibility(drawerProgress > 0.58f ? View.VISIBLE : View.INVISIBLE);
            drawerLayer.setAlpha(reveal);
            drawerLayer.setTranslationY((1f - reveal) * dp(56));
        }
    }

    private void animateDrawerTo(final float target) {
        if (snapAnim != null) snapAnim.cancel();
        final float start = drawerProgress;
        snapAnim = ValueAnimator.ofFloat(start, target);
        // Smooth cinematic playback duration so all 48 neon ribbon & plasma frames shine!
        long dur = target > start ? 720L : 540L;
        snapAnim.setDuration(Math.max(200L, Math.round(Math.abs(target - start) * dur)));
        snapAnim.setInterpolator(new DecelerateInterpolator(1.35f));
        snapAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float val = (Float) animation.getAnimatedValue();
                applyDrawerProgress(val);
            }
        });
        snapAnim.start();
        isDrawerOpen = (target >= 0.5f);
        if (isDrawerOpen && scrollWheel != null) {
            scrollWheel.startLoop();
        }
        if (isDrawerOpen && appListView != null) {
            appListView.post(new Runnable() {
                @Override public void run() { applyListScrollFx(0f); }
            });
        }
    }

    private void updateClock() {
        Date now = new Date();
        if (clockTv != null) {
            clockTv.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        }
        if (dateTv != null) {
            dateTv.setText(new SimpleDateFormat("EEE  •  MMM d", Locale.US).format(now).toUpperCase(Locale.US) + "  •  KANTO");
        }
    }

    private void reloadApps(boolean force) {
        allApps.clear();
        allApps.addAll(AppCatalogRepository.loadAllApps(this, force));
        applyFilter(searchBox == null ? "" : searchBox.getText().toString());
    }

    private void applyFilter(String query) {
        filteredApps.clear();
        String q = query.trim().toLowerCase(Locale.US);
        for (AppCatalogRepository.AppEntry e : allApps) {
            if (TextUtils.isEmpty(q) || e.label.toLowerCase(Locale.US).contains(q)) {
                filteredApps.add(e);
            }
        }
        lastFirstVisible = -1;
        if (appAdapter != null) appAdapter.notifyDataSetChanged();
    }

    private void showAppOptions(final AppCatalogRepository.AppEntry entry) {
        new AlertDialog.Builder(this)
            .setTitle(entry.label)
            .setItems(new String[] { "Open App", "App Info & Settings" }, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (which == 0) {
                        AppCatalogRepository.launchApp(FireRedHomeActivity.this, entry);
                    } else {
                        try {
                            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + entry.packageName)));
                        } catch (Throwable ignored) {}
                    }
                }
            })
            .show();
    }

    /**
     * Applies sleek Pokémon RPG scroll animations across all visible rows:
     *   - Smooth edge fade-out (alpha & gentle scale shrink) at the top & bottom ends
     *   - Glowing, fading FireRed crimson highlight + subtle scale pop on the CENTER row while scrolling!
     */
    private void applyListScrollFx(float redStrength) {
        if (appListView == null) return;
        int listH = appListView.getHeight();
        if (listH <= 0) return;
        float centerY = listH * 0.48f;
        float fadeZone = Math.max(dp(80), listH * 0.22f);
        float centerBand = Math.max(dp(48), listH * 0.14f);

        int count = appListView.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = appListView.getChildAt(i);
            if (child == null) continue;
            float cy = (child.getTop() + child.getBottom()) * 0.5f;

            // 1. Edge fade-out at top & bottom ends of the scrollable viewport
            float distTop = Math.max(0f, cy);
            float distBot = Math.max(0f, listH - cy);
            float edgeDist = Math.min(distTop, distBot);
            float edgeT = Math.max(0f, Math.min(1f, edgeDist / fadeZone));
            float smoothEdge = edgeT * edgeT * (3f - 2f * edgeT); // smoothstep

            // 2. Center proximity for fading FireRed crimson highlight while scrolling
            float distCenter = Math.abs(cy - centerY);
            float centerProx = Math.max(0f, 1f - distCenter / centerBand);
            float focus = centerProx * centerProx * redStrength;

            float alpha = 0.26f + 0.74f * smoothEdge;
            float scale = (0.91f + 0.09f * smoothEdge) + focus * 0.03f;
            float shiftX = focus * dp(4);

            child.setAlpha(alpha);
            child.setScaleX(scale);
            child.setScaleY(scale);
            child.setTranslationX(shiftX);

            if (child.getBackground() instanceof Route1CardDrawable) {
                ((Route1CardDrawable) child.getBackground()).setRedFocus(focus);
            }
        }
    }

    private final class AppListAdapter extends BaseAdapter {
        @Override public int getCount() { return filteredApps.size(); }
        @Override public Object getItem(int position) { return filteredApps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            float d = getResources().getDisplayMetrics().density;
            AppCatalogRepository.AppEntry entry = filteredApps.get(position);

            // Deterministic HP fill for nostalgic RPG look (100% emerald for FireRed-themed apps!)
            float hp = entry.isCustomThemed
                ? 0.96f
                : 0.48f + (Math.abs((entry.packageName == null ? "" : entry.packageName).hashCode()) % 46) / 100f;

            LinearLayout row = new LinearLayout(FireRedHomeActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(7), dp(12), dp(12)); // extra bottom room for HP bar & grass tufts!
            row.setBackground(new Route1CardDrawable(Route1CardDrawable.MODE_CARD, d, hp, entry.isCustomThemed));

            ImageView iv = new ImageView(FireRedHomeActivity.this);
            Bitmap bmp = AppCatalogRepository.loadAppIconBitmap(FireRedHomeActivity.this, entry, dp(40));
            if (bmp != null) iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            iLp.rightMargin = dp(10);
            row.addView(iv, iLp);

            LinearLayout txtCol = new LinearLayout(FireRedHomeActivity.this);
            txtCol.setOrientation(LinearLayout.VERTICAL);

            TextView lbl = new TextView(FireRedHomeActivity.this);
            lbl.setText(entry.label);
            lbl.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            lbl.setTextColor(0xFFFFFFFF);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            txtCol.addView(lbl);

            if (entry.isCustomThemed) {
                TextView tag = new TextView(FireRedHomeActivity.this);
                tag.setText("FIRERED ICON");
                tag.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7.6f);
                tag.setTextColor(0xFFFFD873);
                txtCol.addView(tag);
            }

            row.addView(txtCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            return row;
        }
    }
}
