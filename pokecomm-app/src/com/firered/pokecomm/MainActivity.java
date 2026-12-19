package com.firered.pokecomm;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Telephony;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * POKÉDEX MESSENGER // DEX-OS v5.2 for Samsung Galaxy S24 Ultra.
 * Complete 6-screen modern tactical Pokédex interface:
 *   TAB 0 = 01 | DEX INBOX (Chats + Quick-Status HD Avatars + Live Search + S24 SMS / Kanto)
 *   TAB 1 = 03 | DEX SCANNER (Live Animated Holographic AR Scanner)
 *   TAB 2 = 04 | TRAINER PARTY (6-Mon Gen 1 Team Roster + HP Bars + Heal Team / Stat Summary)
 *   TAB 3 = 05 | FIELD RADAR (Interactive Kanto Tactical Route Map + Zoom + Storm Alert)
 *   TAB 4 = 06 | TRAINER ID (Trainer Red Card + 8 Kanto Badges + Battle Record + DEX System)
 *   TAB 5 = DEX CONTACTS (Overhauled Tactical Phonebook Directory via Pokédex Contacts / Header)
 */
public class MainActivity extends Activity {

    public static final String EXTRA_START_TAB = "start_tab";
    public static final int TAB_INBOX = 0;
    public static final int TAB_SCANNER = 1;
    public static final int TAB_PARTY = 2;
    public static final int TAB_MAP = 3;
    public static final int TAB_TRAINER = 4;
    public static final int TAB_CONTACTS = 5;

    private static final int REQ_PERMS = 101;
    private static final int REQ_PICK_CONTACT = 102;
    private static final int REQ_DEFAULT_SMS = 103;

    private int activeTab = TAB_INBOX;
    private String searchQuery = "";
    private int scannerIdx = 0;
    private boolean scannerLocked = false;

    private TextView headerTitle;
    private TextView headerSub;
    private TextView modeSwitchPill;
    private FrameLayout contentHost;
    private final TextView[] navLabels = new TextView[5];
    private final View[] navIndicators = new View[5];

    private final List<SmsRepository.ThreadItem> allThreads = new ArrayList<>();
    private final List<SmsRepository.ThreadItem> filteredThreads = new ArrayList<>();
    private final List<ContactsRepository.ContactEntry> contacts = new ArrayList<>();

    private EditText activeNewNumberInput;

    private final BroadcastReceiver smsRefreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (activeTab == TAB_INBOX) renderActiveTab();
        }
    };

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getIntent() != null) {
            activeTab = getIntent().getIntExtra(EXTRA_START_TAB, TAB_INBOX);
            if ("com.firered.pokecomm.OPEN_CONTACTS".equals(getIntent().getAction())) {
                activeTab = TAB_CONTACTS;
            }
        }
        buildShellUi();
        DexAutoUpdater.checkAutomaticallyIfDue(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && "com.firered.pokecomm.OPEN_CONTACTS".equals(intent.getAction())) {
            activeTab = TAB_CONTACTS;
            renderActiveTab();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter(SmsRepository.ACTION_SMS_UPDATED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(smsRefreshReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(smsRefreshReceiver, f);
        }
        renderActiveTab();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(smsRefreshReceiver); } catch (Throwable ignored) {}
    }

    private void buildShellUi() {
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_TACTICAL_BG, d));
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

        // 1. Brushed Crimson Pokédex Top Header Bar (DEX-OS v5.2)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(11), dp(12), dp(12));
        header.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_CRIMSON_HEADER, d));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        headerTitle = new TextView(this);
        headerTitle.setText("DEX INBOX");
        headerTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        headerTitle.setLetterSpacing(0.05f);
        headerTitle.setTextColor(0xFFFFFFFF);
        headerSub = new TextView(this);
        headerSub.setText("• 3 UNREAD • DEX-OS v5.2");
        headerSub.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        headerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        headerSub.setTextColor(0xFF38D9F5);
        titleCol.addView(headerTitle);
        titleCol.addView(headerSub);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        modeSwitchPill = new TextView(this);
        modeSwitchPill.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        modeSwitchPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        modeSwitchPill.setTextColor(0xFFFFFFFF);
        modeSwitchPill.setPadding(dp(9), dp(5), dp(9), dp(5));
        modeSwitchPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(MainActivity.this);
                boolean nextDemo = !GbaPrefs.isDemoMode(MainActivity.this);
                GbaPrefs.setDemoMode(MainActivity.this, nextDemo);
                if (!nextDemo && !SmsRepository.hasReadSmsPermission(MainActivity.this)) {
                    requestSmsPermissions();
                }
                renderActiveTab();
            }
        });
        LinearLayout.LayoutParams mpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mpLp.rightMargin = dp(6);
        header.addView(modeSwitchPill, mpLp);

        // Contacts Directory quick-jump icon
        TextView btnContacts = makeHeaderCircleBtn("📇", d);
        btnContacts.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(MainActivity.this);
                activeTab = (activeTab == TAB_CONTACTS) ? TAB_INBOX : TAB_CONTACTS;
                searchQuery = "";
                renderActiveTab();
            }
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        cLp.rightMargin = dp(6);
        header.addView(btnContacts, cLp);

        // New Message quick button
        TextView btnNew = makeHeaderCircleBtn("＋", d);
        btnNew.setTextColor(0xFF38D9F5);
        btnNew.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                showNewMailDialog();
            }
        });
        header.addView(btnNew, new LinearLayout.LayoutParams(dp(34), dp(34)));

        root.addView(header);

        // 2. Main Tab Content Host
        contentHost = new FrameLayout(this);
        root.addView(contentHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 3. Exact 5-Tab Brushed Crimson Pokédex Bottom Navigation Bar (matches DEX-OS v5.2 mockup!)
        LinearLayout navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_BOTTOM_NAV, d));
        navBar.setPadding(dp(4), dp(6), dp(4), dp(8));

        String[] navTexts = { "💬\nDEX CHAT", "◎\nSCANNER", "⚡\nPARTY", "🗺\nMAP", "🪪\nTRAINER ID" };
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(2), dp(2), dp(2), dp(2));

            View ind = new View(this);
            ind.setBackgroundColor(0xFF38D9F5);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(30), dp(2.5f));
            iLp.bottomMargin = dp(4);
            tab.addView(ind, iLp);
            navIndicators[i] = ind;

            TextView tv = new TextView(this);
            tv.setText(navTexts[i]);
            tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            tv.setGravity(Gravity.CENTER);
            tab.addView(tv);
            navLabels[i] = tv;

            tab.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    GbaSoundEngine.playCursorMove(MainActivity.this);
                    activeTab = idx;
                    searchQuery = "";
                    renderActiveTab();
                }
            });
            navBar.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(navBar);

        setContentView(root);
    }

    private TextView makeHeaderCircleBtn(String icon, float d) {
        TextView tv = new TextView(this);
        tv.setText(icon);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(0xFFFFFFFF);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_AVATAR_RING, d, 0x8838D9F5));
        return tv;
    }

    private void updateNavHighlights() {
        float d = getResources().getDisplayMetrics().density;
        boolean demo = GbaPrefs.isDemoMode(this);
        modeSwitchPill.setText(demo ? "KANTO" : "S24 SMS");
        modeSwitchPill.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, demo ? 0xFFB82934 : 0xFF1A7F5A));

        for (int i = 0; i < 5; i++) {
            boolean sel = (i == activeTab) || (activeTab == TAB_CONTACTS && i == 0);
            navIndicators[i].setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
            navLabels[i].setTextColor(sel ? 0xFF38D9F5 : 0xCCDFC5C8);
        }
    }

    private void renderActiveTab() {
        updateNavHighlights();
        contentHost.removeAllViews();
        if (activeTab == TAB_INBOX) renderInboxTab();
        else if (activeTab == TAB_SCANNER) renderScannerTab();
        else if (activeTab == TAB_PARTY) renderPartyTab();
        else if (activeTab == TAB_MAP) renderMapTab();
        else if (activeTab == TAB_CONTACTS) renderContactsTab();
        else renderTrainerIdTab();
    }

    // ==================== 01 | DEX INBOX (CHATS) ====================
    private void renderInboxTab() {
        float d = getResources().getDisplayMetrics().density;
        boolean demo = GbaPrefs.isDemoMode(this);

        allThreads.clear();
        allThreads.addAll(SmsRepository.loadThreads(this, demo));
        int unread = 0;
        for (SmsRepository.ThreadItem t : allThreads) unread += t.unreadCount;

        headerTitle.setText("DEX INBOX");
        headerSub.setText("• " + unread + " UNREAD • " + (demo ? "KANTO NETWORK" : (SmsRepository.isDefaultSmsApp(this) ? "DEFAULT SMS" : "S24 SMS LINK")));

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        EditText search = makeDexSearchBar("🔍  Search chats...", d);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.setMargins(dp(12), dp(10), dp(12), dp(8));
        wrap.addView(search, sLp);

        // Modern HD Circular Quick-Status Avatar Strip with online/exploring/battling status tags!
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(12), dp(2), dp(12), dp(10));

        int[] rings = { 0xFF2AE888, 0xFF38D9F5, 0xFFFFB703, 0xFFB84AE0, 0xFFE63946 };
        String[] statuses = { "active", "online", "exploring", "battling", "ready" };
        int maxStrip = Math.min(8, allThreads.size());
        for (int i = 0; i < maxStrip; i++) {
            final SmsRepository.ThreadItem item = allThreads.get(i);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(68), ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = dp(8);

            CircularAvatarView av = new CircularAvatarView(this);
            av.setAvatar(item.avatarResId, rings[i % rings.length], true, rings[i % rings.length]);
            col.addView(av, new LinearLayout.LayoutParams(dp(54), dp(54)));

            TextView nm = new TextView(this);
            String shortName = item.displayName != null && item.displayName.length() > 9
                ? item.displayName.substring(0, 9) : item.displayName;
            nm.setText(shortName);
            nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            nm.setTextColor(0xFFF0F6FC);
            nm.setSingleLine(true);
            nm.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nLp.topMargin = dp(4);
            col.addView(nm, nLp);

            TextView st = new TextView(this);
            st.setText(statuses[i % statuses.length]);
            st.setTypeface(Typeface.SANS_SERIF);
            st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            st.setTextColor(rings[i % rings.length]);
            st.setGravity(Gravity.CENTER);
            col.addView(st);

            col.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openThread(item); }
            });
            strip.addView(col, cLp);
        }
        hsv.addView(strip);
        wrap.addView(hsv);

        if (!demo && !SmsRepository.hasReadSmsPermission(this)) {
            wrap.addView(makePermissionCard("LINK GALAXY S24 ULTRA SMS & CONTACTS",
                "Grant SMS & Contacts access to display your real texts in modern DEX-OS v5.2 style.", d));
        }

        final ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(dp(8));
        lv.setPadding(dp(12), dp(2), dp(12), dp(14));
        lv.setClipToPadding(false);
        lv.setBackgroundColor(Color.TRANSPARENT);

        filterThreads("");
        final InboxAdapter adapter = new InboxAdapter();
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                openThread(filteredThreads.get(position));
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterThreads(s == null ? "" : s.toString());
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        wrap.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        contentHost.addView(wrap);
    }

    private void filterThreads(String q) {
        filteredThreads.clear();
        String low = q.trim().toLowerCase(Locale.US);
        for (SmsRepository.ThreadItem t : allThreads) {
            if (TextUtils.isEmpty(low)
                || (t.displayName != null && t.displayName.toLowerCase(Locale.US).contains(low))
                || (t.snippet != null && t.snippet.toLowerCase(Locale.US).contains(low))) {
                filteredThreads.add(t);
            }
        }
    }

    // ==================== 03 | DEX SCANNER (LIVE FIELD AR) ====================
    private void renderScannerTab() {
        final float d = getResources().getDisplayMetrics().density;
        final List<ContactsRepository.PartyMon> party = ContactsRepository.getParty();
        final ContactsRepository.PartyMon target = party.get(scannerIdx % party.size());

        headerTitle.setText("DEX SCANNER");
        headerSub.setText("// LIVE FIELD AR • BIO-TELEMETRY ACTIVE");

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(12), dp(14), dp(12));

        // Top Scanning Status Bar
        TextView scanHdr = new TextView(this);
        scanHdr.setText(scannerLocked ? "TARGET LOCKED • 100%" : "SCANNING... 89%");
        scanHdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        scanHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        scanHdr.setTextColor(scannerLocked ? 0xFF2AE888 : 0xFF38D9F5);
        wrap.addView(scanHdr);

        TextView targetName = new TextView(this);
        targetName.setText("SPECIMEN: ALPHA " + target.name + " " + target.dexNo);
        targetName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        targetName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        targetName.setTextColor(0xFFC8E2F4);
        targetName.setPadding(0, dp(2), 0, dp(6));
        wrap.addView(targetName);

        // Cyan Scan Progress Bar
        LinearLayout pBarBg = new LinearLayout(this);
        pBarBg.setBackgroundColor(0xFF1A2A3A);
        View pFill = new View(this);
        pFill.setBackgroundColor(scannerLocked ? 0xFF2AE888 : 0xFF38D9F5);
        pBarBg.addView(pFill, new LinearLayout.LayoutParams(0, dp(4), scannerLocked ? 1f : 0.89f));
        if (!scannerLocked) pBarBg.addView(new View(this), new LinearLayout.LayoutParams(0, dp(4), 0.11f));
        wrap.addView(pBarBg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4)));

        // Animated Holographic Reticle Canvas
        final DexScannerView scannerView = new DexScannerView(this);
        scannerView.setTarget(target.avatarResId, scannerLocked ? 100 : 89, scannerLocked);
        wrap.addView(scannerView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bio-Telemetry Readout Block (matching 03 | DEX SCANNER!)
        LinearLayout teleCard = new LinearLayout(this);
        teleCard.setOrientation(LinearLayout.VERTICAL);
        teleCard.setPadding(dp(14), dp(10), dp(14), dp(10));
        teleCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        TextView teleTv = new TextView(this);
        String typeStr = target.type1 + (target.type2 != null ? " / " + target.type2 : "");
        teleTv.setText("CAPTURE RATE: " + (scannerLocked ? "84% (LOCKED)" : "34%")
            + "\nTYPE: " + typeStr
            + "\nBIO-TELEMETRY: STABLE  •  LV." + target.level
            + "\nRANGE: 42m  •  ATK " + target.atk + " / SPD " + target.spd);
        teleTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        teleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        teleTv.setLineSpacing(dp(3), 1f);
        teleTv.setTextColor(0xFFD6EAF8);
        teleCard.addView(teleTv);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.bottomMargin = dp(10);
        wrap.addView(teleCard, tLp);

        // 3 Tactical Action Buttons: CALIBRATE | LOCK TARGET | CAPTURE SIM
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView bCal = makeDexActionBtn("◎\nCALIBRATE", 0xFF142536, 0xFF38D9F5, d);
        bCal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(MainActivity.this);
                scannerIdx = (scannerIdx + 1) % party.size();
                scannerLocked = false;
                renderScannerTab();
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = dp(8);
        btnRow.addView(bCal, b1);

        TextView bLock = makeDexActionBtn("⌖\nLOCK TARGET", scannerLocked ? 0xFF1A4B38 : 0xFF142536, scannerLocked ? 0xFF2AE888 : 0xFF38D9F5, d);
        bLock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                scannerLocked = !scannerLocked;
                renderScannerTab();
            }
        });
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b2.rightMargin = dp(8);
        btnRow.addView(bLock, b2);

        TextView bCap = makeDexActionBtn("◉\nCAPTURE SIM", 0xFF3D1722, 0xFFFFD036, d);
        bCap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playReceiveChime(MainActivity.this);
                Toast.makeText(MainActivity.this, "Gotcha! " + target.name + " " + target.dexNo + " telemetry logged to DEX-OS!", Toast.LENGTH_LONG).show();
            }
        });
        btnRow.addView(bCap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wrap.addView(btnRow);

        contentHost.addView(wrap);
    }

    // ==================== 04 | TRAINER PARTY (ROSTER) ====================
    private void renderPartyTab() {
        float d = getResources().getDisplayMetrics().density;
        headerTitle.setText("TRAINER PARTY");
        headerSub.setText("// TEAM (6/6) • GEN 1 KANTO SQUAD");

        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(16));

        for (final ContactsRepository.PartyMon m : ContactsRepository.getParty()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = dp(8);

            CircularAvatarView av = new CircularAvatarView(this);
            av.setAvatar(m.avatarResId, m.type1Color, false, 0);
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(dp(52), dp(52));
            aLp.rightMargin = dp(12);
            card.addView(av, aLp);

            LinearLayout right = new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView nm = new TextView(this);
            nm.setText(m.name);
            nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            nm.setTextColor(0xFFFFFFFF);
            top.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            top.addView(makeTypePill(m.type1, m.type1Color, d));
            if (m.type2 != null) {
                TextView t2 = makeTypePill(m.type2, m.type2Color, d);
                LinearLayout.LayoutParams t2Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                t2Lp.leftMargin = dp(4);
                top.addView(t2, t2Lp);
            }
            right.addView(top);

            TextView meta = new TextView(this);
            meta.setText(m.dexNo + " • Lv." + m.level + " • HP: " + m.hpPercent + "% • READY");
            meta.setTypeface(Typeface.MONOSPACE);
            meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            meta.setTextColor(0xFF9EB5CA);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = dp(2);
            mLp.bottomMargin = dp(6);
            right.addView(meta, mLp);

            LinearLayout barBg = new LinearLayout(this);
            barBg.setBackgroundColor(0xFF1E2D3D);
            View barFill = new View(this);
            barFill.setBackgroundColor(m.hpPercent >= 80 ? 0xFF2AE888 : 0xFF38D9F5);
            barBg.addView(barFill, new LinearLayout.LayoutParams(0, dp(5.5f), m.hpPercent / 100f));
            if (m.hpPercent < 100) barBg.addView(new View(this), new LinearLayout.LayoutParams(0, dp(5.5f), (100 - m.hpPercent) / 100f));
            right.addView(barBg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5.5f)));

            card.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(card, cLp);
        }

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.topMargin = dp(6);

        TextView healBtn = makeDexPillButton("✚ HEAL TEAM", 0xFF163042, 0xFF2AE888, d);
        healBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        healBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ContactsRepository.healAllParty();
                GbaSoundEngine.playReceiveChime(MainActivity.this);
                Toast.makeText(MainActivity.this, "All 6 Gen 1 Pokémon restored to 100% HP!", Toast.LENGTH_SHORT).show();
                renderPartyTab();
            }
        });
        LinearLayout.LayoutParams h1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        h1.rightMargin = dp(8);
        btnRow.addView(healBtn, h1);

        TextView statBtn = makeDexPillButton("📊 STAT SUMMARY", 0xFF163042, 0xFF38D9F5, d);
        statBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        statBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle("KANTO SQUAD TELEMETRY")
                    .setMessage("AVG LEVEL: 56.7\nTOTAL ATK: 382  •  TOTAL SPD: 543\nSYNERGY: FIRE / ELECTRIC / WATER / PSYCHIC\nSTATUS: INDIGO LEAGUE READY")
                    .setPositiveButton("OK", null)
                    .show();
            }
        });
        btnRow.addView(statBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(btnRow, rLp);

        sc.addView(col);
        contentHost.addView(sc);
    }

    // ==================== 05 | FIELD RADAR (MAP) ====================
    private void renderMapTab() {
        float d = getResources().getDisplayMetrics().density;
        headerTitle.setText("FIELD RADAR");
        headerSub.setText("// KANTO ROUTE 1 • LIVE TELEMETRY MAP");

        FrameLayout frame = new FrameLayout(this);

        final DexRadarMapView mapView = new DexRadarMapView(this);
        frame.addView(mapView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Zoom + / - floating tactical buttons on right side
        LinearLayout zoomCol = new LinearLayout(this);
        zoomCol.setOrientation(LinearLayout.VERTICAL);
        TextView zIn = makeHeaderCircleBtn("＋", d);
        zIn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { GbaSoundEngine.playCursorMove(MainActivity.this); mapView.zoomIn(); }
        });
        TextView zOut = makeHeaderCircleBtn("－", d);
        zOut.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { GbaSoundEngine.playCursorMove(MainActivity.this); mapView.zoomOut(); }
        });
        LinearLayout.LayoutParams zLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        zLp.bottomMargin = dp(8);
        zoomCol.addView(zIn, zLp);
        zoomCol.addView(zOut, new LinearLayout.LayoutParams(dp(40), dp(40)));
        FrameLayout.LayoutParams zfLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zfLp.gravity = Gravity.END | Gravity.BOTTOM;
        zfLp.setMargins(0, 0, dp(14), dp(104));
        frame.addView(zoomCol, zfLp);

        // Bottom Storm Zone & PokéStop Beacon Card (matching 05 | FIELD RADAR!)
        LinearLayout alertCard = new LinearLayout(this);
        alertCard.setOrientation(LinearLayout.VERTICAL);
        alertCard.setPadding(dp(14), dp(10), dp(14), dp(10));
        alertCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));
        TextView a1 = new TextView(this);
        a1.setText("⚡ STORM ZONE — KANTO SECTOR 3-A");
        a1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        a1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        a1.setTextColor(0xFFFFD036);
        TextView a2 = new TextView(this);
        a2.setText("• POKÉSTOP BEACON — 180m\n• PEWTER GYM BEACON — 1.2km");
        a2.setTypeface(Typeface.MONOSPACE);
        a2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        a2.setTextColor(0xFFD6EAF8);
        a2.setPadding(0, dp(3), 0, 0);
        alertCard.addView(a1);
        alertCard.addView(a2);

        FrameLayout.LayoutParams afLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        afLp.gravity = Gravity.BOTTOM;
        afLp.setMargins(dp(12), 0, dp(12), dp(12));
        frame.addView(alertCard, afLp);

        contentHost.addView(frame);
    }

    // ==================== 06 | TRAINER ID (PROFILE) ====================
    private void renderTrainerIdTab() {
        float d = getResources().getDisplayMetrics().density;
        headerTitle.setText("TRAINER CARD");
        headerSub.setText("// ID #10429 • DEX-OS v5.2 PROFILE");

        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(12), dp(12), dp(20));

        // Trainer Red Profile Card with Modern HD Portrait
        LinearLayout idCard = new LinearLayout(this);
        idCard.setOrientation(LinearLayout.VERTICAL);
        idCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        idCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));

        LinearLayout idTop = new LinearLayout(this);
        idTop.setOrientation(LinearLayout.HORIZONTAL);
        idTop.setGravity(Gravity.CENTER_VERTICAL);

        CircularAvatarView red = new CircularAvatarView(this);
        red.setAvatar(R.drawable.av_red, 0xFFE63946, true, 0xFF2AE888);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        rLp.rightMargin = dp(14);
        idTop.addView(red, rLp);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView n = new TextView(this);
        n.setText("TRAINER RED");
        n.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        n.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        n.setTextColor(0xFFFFFFFF);
        TextView rk = new TextView(this);
        rk.setText("PALLET TOWN • KANTO\nRANK: ELITE CLASS IV");
        rk.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        rk.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        rk.setTextColor(0xFF38D9F5);
        info.addView(n);
        info.addView(rk);
        idTop.addView(info);
        idCard.addView(idTop);

        // Pokédex Caught Progress Bar (matches 06 | TRAINER ID!)
        TextView dexLbl = new TextView(this);
        dexLbl.setText("POKÉDEX: 151 / 151 CAUGHT (100%)  •  151 SEEN");
        dexLbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        dexLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        dexLbl.setTextColor(0xFFFFD036);
        dexLbl.setPadding(0, dp(12), 0, dp(5));
        idCard.addView(dexLbl);

        LinearLayout dexBar = new LinearLayout(this);
        dexBar.setBackgroundColor(0xFF1E2D3D);
        View dexFill = new View(this);
        dexFill.setBackgroundColor(0xFFFF6B1A);
        dexBar.addView(dexFill, new LinearLayout.LayoutParams(0, dp(5), 1f));
        idCard.addView(dexBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5)));
        col.addView(idCard);

        // 4x2 Kanto Gym Badges + Battle Record Card
        LinearLayout badgeBox = new LinearLayout(this);
        badgeBox.setOrientation(LinearLayout.VERTICAL);
        badgeBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        badgeBox.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = dp(10);

        TextView bTitle = new TextView(this);
        bTitle.setText("KANTO GYM BADGES");
        bTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        bTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        bTitle.setTextColor(0xFF38D9F5);
        bTitle.setPadding(0, 0, 0, dp(8));
        badgeBox.addView(bTitle);

        String[][] badges = {
            { "BOULDER", "CASCADE", "THUNDER", "RAINBOW" },
            { "SOUL", "MARSH", "VOLCANO", "EARTH" }
        };
        int[][] bColors = {
            { 0xFF8E9AAF, 0xFF38D9F5, 0xFFFFD022, 0xFF2AE888 },
            { 0xFFEC5C96, 0xFFB84AE0, 0xFFE63946, 0xFF38A852 }
        };
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(4), 0, dp(4));
            for (int c = 0; c < 4; c++) {
                TextView pill = makeTypePill("◆\n" + badges[r][c], bColors[r][c], d);
                pill.setGravity(Gravity.CENTER);
                pill.setPadding(dp(4), dp(8), dp(4), dp(8));
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c < 3) pLp.rightMargin = dp(6);
                row.addView(pill, pLp);
            }
            badgeBox.addView(row);
        }

        TextView rec = new TextView(this);
        rec.setText("BATTLE RECORD:   WINS: 248   •   LOSSES: 42   •   TRADES: 74");
        rec.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        rec.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        rec.setTextColor(0xFFA8C0D6);
        rec.setPadding(0, dp(10), 0, 0);
        badgeBox.addView(rec);
        col.addView(badgeBox, bLp);

        // DEX CONFIGURATION & SYSTEM Card
        LinearLayout optCard = new LinearLayout(this);
        optCard.setOrientation(LinearLayout.VERTICAL);
        optCard.setPadding(dp(14), dp(12), dp(14), dp(14));
        optCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oLp.topMargin = dp(10);

        TextView oTitle = new TextView(this);
        oTitle.setText("DEX CONFIGURATION & SYSTEM");
        oTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        oTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        oTitle.setTextColor(0xFF38D9F5);
        oTitle.setPadding(0, 0, 0, dp(8));
        optCard.addView(oTitle);

        final String[] speeds = { "INSTANT", "FAST", "TYPEWRITER" };
        addOptionRow(optCard, "AUDIO FEEDBACK: " + (GbaPrefs.isSfxEnabled(this) ? "ON" : "OFF"), d, new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !GbaPrefs.isSfxEnabled(MainActivity.this);
                GbaPrefs.setSfxEnabled(MainActivity.this, next);
                if (next) GbaSoundEngine.playMenuSelect(MainActivity.this);
                renderTrainerIdTab();
            }
        });
        addOptionRow(optCard, "TEXT REVEAL: " + speeds[GbaPrefs.getTextSpeed(this)], d, new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(MainActivity.this);
                GbaPrefs.setTextSpeed(MainActivity.this, (GbaPrefs.getTextSpeed(MainActivity.this) + 1) % 3);
                renderTrainerIdTab();
            }
        });
        addOptionRow(optCard, "OPEN DEX CONTACTS DIRECTORY", d, new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                activeTab = TAB_CONTACTS;
                renderActiveTab();
            }
        });
        addOptionRow(optCard, "SET AS DEFAULT SMS APP", d, new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                requestDefaultSmsRole();
            }
        });
        addOptionRow(optCard, "CHECK FOR DEX-OS UPDATES (v" + DexAutoUpdater.getCurrentVersionName(this) + ")", d, new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                DexAutoUpdater.checkForUpdate(MainActivity.this, true);
            }
        });
        addOptionRow(optCard, "OPEN FIRERED THEME SETUP HUB ▶", d, new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                startActivity(new Intent(MainActivity.this, ThemeSetupActivity.class));
            }
        });

        col.addView(optCard, oLp);
        sc.addView(col);
        contentHost.addView(sc);
    }

    // ==================== DEX CONTACTS DIRECTORY ====================
    private void renderContactsTab() {
        float d = getResources().getDisplayMetrics().density;
        boolean hasContacts = SmsRepository.hasReadContactsPermission(this);

        contacts.clear();
        contacts.addAll(ContactsRepository.loadContacts(this, hasContacts, searchQuery));

        headerTitle.setText("DEX CONTACTS");
        headerSub.setText("• " + contacts.size() + " TRAINERS INDEXED • " + (hasContacts ? "S24 SYNCED" : "KANTO ROSTER"));

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        EditText search = makeDexSearchBar("🔍  Search trainers & phonebook...", d);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.setMargins(dp(12), dp(10), dp(12), dp(8));
        wrap.addView(search, sLp);

        if (!hasContacts) {
            wrap.addView(makePermissionCard("SYNC YOUR S24 ULTRA CONTACTS",
                "Grant Contacts access to view and call your full Galaxy phonebook inside DEX-OS v5.2.", d));
        }

        final ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(dp(8));
        lv.setPadding(dp(12), dp(2), dp(12), dp(14));
        lv.setClipToPadding(false);
        lv.setBackgroundColor(Color.TRANSPARENT);

        final ContactsAdapter adapter = new ContactsAdapter();
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                showTrainerContactProfile(contacts.get(position));
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString();
                contacts.clear();
                contacts.addAll(ContactsRepository.loadContacts(MainActivity.this, SmsRepository.hasReadContactsPermission(MainActivity.this), searchQuery));
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        wrap.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        contentHost.addView(wrap);
    }

    private void showTrainerContactProfile(final ContactsRepository.ContactEntry c) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0E1724);
        box.setPadding(dp(18), dp(18), dp(18), dp(14));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        CircularAvatarView av = new CircularAvatarView(this);
        av.setAvatar(c.avatarResId, c.ringColor, true, 0xFF2AE888);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        aLp.rightMargin = dp(14);
        top.addView(av, aLp);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView nm = new TextView(this);
        nm.setText(c.name.toUpperCase(Locale.US));
        nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        nm.setTextColor(0xFFFFFFFF);
        TextView sub = new TextView(this);
        sub.setText(c.region + "\n" + (c.isKantoDemo ? "KANTO DEX LINK" : c.number));
        sub.setTypeface(Typeface.SANS_SERIF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        sub.setTextColor(0xFF38D9F5);
        info.addView(nm);
        info.addView(sub);
        top.addView(info);
        box.addView(top);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(16), 0, 0);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();

        TextView chatBtn = makeDexPillButton("💬 DEX CHAT", 0xFF38D9F5, 0xFF0A1019, d);
        chatBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                dlg.dismiss();
                Intent i = new Intent(MainActivity.this, ChatActivity.class);
                i.putExtra("address", c.number);
                i.putExtra("name", c.name);
                i.putExtra("subtitle", c.tag);
                i.putExtra("avatar", c.avatarResId);
                i.putExtra("demo", c.isKantoDemo);
                startActivity(i);
            }
        });
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1Lp.rightMargin = dp(8);
        btns.addView(chatBtn, b1Lp);

        if (!c.isKantoDemo) {
            TextView callBtn = makeDexPillButton("📞 CALL", 0xFF2AE888, 0xFF0A1019, d);
            callBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(MainActivity.this);
                    dlg.dismiss();
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + c.number)));
                }
            });
            LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            b2Lp.rightMargin = dp(8);
            btns.addView(callBtn, b2Lp);

            TextView copyBtn = makeDexPillButton("COPY", 0xFF2B4158, 0xFFFFFFFF, d);
            copyBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Phone", c.number));
                    Toast.makeText(MainActivity.this, "Copied " + c.number, Toast.LENGTH_SHORT).show();
                    dlg.dismiss();
                }
            });
            btns.addView(copyBtn);
        }
        box.addView(btns);
        dlg.show();
    }

    private void addOptionRow(LinearLayout parent, String text, float d, View.OnClickListener click) {
        TextView btn = makeDexPillButton(text, 0xFF1A293B, 0xFFE8F4FC, d);
        btn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        btn.setPadding(dp(14), dp(11), dp(14), dp(11));
        btn.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        parent.addView(btn, lp);
    }

    private TextView makeDexActionBtn(String text, int bg, int fg, float d) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTextColor(fg);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(10), dp(8), dp(10));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d, fg));
        return tv;
    }

    private EditText makeDexSearchBar(String hint, float d) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(0xFF7B94AD);
        et.setTextColor(0xFFFFFFFF);
        et.setTypeface(Typeface.SANS_SERIF);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        et.setSingleLine(true);
        et.setPadding(dp(14), dp(10), dp(14), dp(10));
        et.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_SEARCH_BAR, d));
        return et;
    }

    private LinearLayout makePermissionCard(String title, String body, float d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(12), dp(2), dp(12), dp(8));
        card.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        t.setTextColor(0xFF38D9F5);
        card.addView(t);

        TextView b = new TextView(this);
        b.setText(body);
        b.setTypeface(Typeface.SANS_SERIF);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        b.setTextColor(0xFFDDEAF5);
        b.setPadding(0, dp(4), 0, dp(8));
        card.addView(b);

        TextView grant = makeDexPillButton("GRANT SMS & CONTACTS ACCESS", 0xFF38D9F5, 0xFF0A1019, d);
        grant.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                requestSmsPermissions();
            }
        });
        card.addView(grant, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private TextView makeTypePill(String text, int bgColor, float d) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        tv.setTextColor(0xFFFFFFFF);
        tv.setPadding(dp(7), dp(3), dp(7), dp(3));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, bgColor));
        return tv;
    }

    private TextView makeDexPillButton(String text, int bgColor, int txtColor, float d) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTextColor(txtColor);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, bgColor));
        return tv;
    }

    private void openThread(SmsRepository.ThreadItem item) {
        GbaSoundEngine.playMenuSelect(this);
        Intent i = new Intent(this, ChatActivity.class);
        i.putExtra("address", item.address);
        i.putExtra("name", item.displayName);
        i.putExtra("subtitle", item.subtitle);
        i.putExtra("avatar", item.avatarResId);
        i.putExtra("demo", GbaPrefs.isDemoMode(this) || (item.address != null && item.address.startsWith("KANTO_")));
        startActivity(i);
    }

    private void requestSmsPermissions() {
        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.READ_SMS);
        perms.add(Manifest.permission.SEND_SMS);
        perms.add(Manifest.permission.RECEIVE_SMS);
        perms.add(Manifest.permission.READ_CONTACTS);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        requestPermissions(perms.toArray(new String[0]), REQ_PERMS);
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
            Toast.makeText(this, "Open Settings → Apps → Default apps → SMS app → Pokédex Messenger", Toast.LENGTH_LONG).show();
        }
    }

    private void showNewMailDialog() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(8));

        activeNewNumberInput = new EditText(this);
        activeNewNumberInput.setHint("Phone number (e.g. +639171234567)");
        activeNewNumberInput.setTypeface(Typeface.SANS_SERIF);
        activeNewNumberInput.setSingleLine(true);
        box.addView(activeNewNumberInput);

        TextView pickBtn = makeDexPillButton("PICK FROM CONTACTS", 0xFF38D9F5, 0xFF0A1019, d);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.topMargin = dp(10);
        pickBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(MainActivity.this);
                startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_PICK_CONTACT);
            }
        });
        box.addView(pickBtn, pLp);

        new AlertDialog.Builder(this)
            .setTitle("NEW DEX TRANSMISSION")
            .setView(box)
            .setPositiveButton("OPEN CHAT", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    String num = activeNewNumberInput.getText().toString().trim();
                    if (TextUtils.isEmpty(num)) return;
                    GbaSoundEngine.playMenuSelect(MainActivity.this);
                    GbaPrefs.setDemoMode(MainActivity.this, false);
                    String name = SmsRepository.resolveContactName(MainActivity.this, num, null);
                    Intent i = new Intent(MainActivity.this, ChatActivity.class);
                    i.putExtra("address", num);
                    i.putExtra("name", name);
                    i.putExtra("subtitle", num);
                    i.putExtra("avatar", SmsRepository.pickAvatarForAddress(num));
                    i.putExtra("demo", false);
                    startActivity(i);
                }
            })
            .setNegativeButton("CANCEL", null)
            .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMS) renderActiveTab();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_CONTACT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Cursor c = null;
            try {
                c = getContentResolver().query(data.getData(), new String[] { ContactsContract.CommonDataKinds.Phone.NUMBER }, null, null, null);
                if (c != null && c.moveToFirst() && activeNewNumberInput != null) {
                    activeNewNumberInput.setText(c.getString(0));
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.close();
            }
        } else if (requestCode == REQ_DEFAULT_SMS) {
            renderActiveTab();
        }
    }

    private final class InboxAdapter extends BaseAdapter {
        @Override public int getCount() { return filteredThreads.size(); }
        @Override public Object getItem(int pos) { return filteredThreads.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            float d = getResources().getDisplayMetrics().density;
            SmsRepository.ThreadItem item = filteredThreads.get(position);

            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(11), dp(12), dp(11));
            card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));

            CircularAvatarView av = new CircularAvatarView(MainActivity.this);
            av.setAvatar(item.avatarResId, item.unreadCount > 0 ? 0xFFE63946 : 0xFF38D9F5, item.unreadCount > 0, 0xFFE63946);
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(dp(48), dp(48));
            aLp.rightMargin = dp(12);
            card.addView(av, aLp);

            LinearLayout mid = new LinearLayout(MainActivity.this);
            mid.setOrientation(LinearLayout.VERTICAL);

            LinearLayout top = new LinearLayout(MainActivity.this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView nm = new TextView(MainActivity.this);
            nm.setText(item.displayName == null ? "TRAINER" : item.displayName.toUpperCase(Locale.US));
            nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            nm.setTextColor(0xFFFFFFFF);
            nm.setSingleLine(true);
            nm.setEllipsize(TextUtils.TruncateAt.END);
            top.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView ts = new TextView(MainActivity.this);
            ts.setText(SmsRepository.formatTime(item.timestamp));
            ts.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            ts.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            ts.setTextColor(0xFF7B94AD);
            top.addView(ts);
            mid.addView(top);

            LinearLayout bot = new LinearLayout(MainActivity.this);
            bot.setOrientation(LinearLayout.HORIZONTAL);
            bot.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.topMargin = dp(3);

            String cleanSnippet = (item.snippet != null && item.snippet.startsWith("[HOLO_DEX_CARD]"))
                ? "⚡ Shared Holographic Pokédex Stat Card" : item.snippet;
            TextView sn = new TextView(MainActivity.this);
            sn.setText(cleanSnippet);
            sn.setTypeface(Typeface.SANS_SERIF);
            sn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            sn.setTextColor(0xFFA8C0D6);
            sn.setMaxLines(2);
            sn.setEllipsize(TextUtils.TruncateAt.END);
            bot.addView(sn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (item.unreadCount > 0) {
                TextView badge = makeTypePill(String.valueOf(item.unreadCount), 0xFFE63946, d);
                LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                uLp.leftMargin = dp(8);
                bot.addView(badge, uLp);
            }
            mid.addView(bot, bLp);

            card.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            return card;
        }
    }

    private final class ContactsAdapter extends BaseAdapter {
        @Override public int getCount() { return contacts.size(); }
        @Override public Object getItem(int pos) { return contacts.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            float d = getResources().getDisplayMetrics().density;
            final ContactsRepository.ContactEntry c = contacts.get(position);

            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(10), dp(10), dp(10));
            card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));

            CircularAvatarView av = new CircularAvatarView(MainActivity.this);
            av.setAvatar(c.avatarResId, c.ringColor, true, 0xFF2AE888);
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(dp(46), dp(46));
            aLp.rightMargin = dp(10);
            card.addView(av, aLp);

            LinearLayout mid = new LinearLayout(MainActivity.this);
            mid.setOrientation(LinearLayout.VERTICAL);

            TextView nm = new TextView(MainActivity.this);
            nm.setText(c.name.toUpperCase(Locale.US));
            nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            nm.setTextColor(0xFFFFFFFF);
            nm.setSingleLine(true);
            nm.setEllipsize(TextUtils.TruncateAt.END);
            mid.addView(nm);

            LinearLayout subRow = new LinearLayout(MainActivity.this);
            subRow.setOrientation(LinearLayout.HORIZONTAL);
            subRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sLp.topMargin = dp(3);

            subRow.addView(makeTypePill(c.tag, c.tagColor, d));
            if (!c.isKantoDemo) {
                TextView numTv = new TextView(MainActivity.this);
                numTv.setText("  " + c.number);
                numTv.setTypeface(Typeface.MONOSPACE);
                numTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                numTv.setTextColor(0xFF8CA5BE);
                numTv.setSingleLine(true);
                subRow.addView(numTv);
            }
            mid.addView(subRow, sLp);
            card.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (!c.isKantoDemo) {
                TextView callBtn = makeDexPillButton("📞", 0xFF193245, 0xFF2AE888, d);
                callBtn.setPadding(dp(9), dp(7), dp(9), dp(7));
                callBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        GbaSoundEngine.playCursorMove(MainActivity.this);
                        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + c.number)));
                    }
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.rightMargin = dp(6);
                card.addView(callBtn, clp);
            }

            TextView msgBtn = makeDexPillButton("💬", 0xFF193245, 0xFF38D9F5, d);
            msgBtn.setPadding(dp(9), dp(7), dp(9), dp(7));
            msgBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(MainActivity.this);
                    Intent i = new Intent(MainActivity.this, ChatActivity.class);
                    i.putExtra("address", c.number);
                    i.putExtra("name", c.name);
                    i.putExtra("subtitle", c.tag);
                    i.putExtra("avatar", c.avatarResId);
                    i.putExtra("demo", c.isKantoDemo);
                    startActivity(i);
                }
            });
            card.addView(msgBtn);

            return card;
        }
    }
}
