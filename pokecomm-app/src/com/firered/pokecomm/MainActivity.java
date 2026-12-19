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
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
 * POKÉDEX MESSENGER // DEX-OS v5.2 Pro for Samsung Galaxy S24 Ultra.
 * All 5 navigation tabs are real, everyday messaging power-tools:
 *   TAB 0 = DEX CHAT (Inbox + Quick-Status HD Avatars + Live Search + S24 SMS / Kanto)
 *   TAB 1 = SCANNER (Real SMS OTP Vault w/ 1-Tap Copy + Team Rocket Spam/Phishing Shield)
 *   TAB 2 = PARTY (6-Slot Pinned VIP Favorite Contacts w/ 1-Tap Call & Chat)
 *   TAB 3 = RADAR (Real S24 Live GPS Location SMS Sharer + Quick Dispatch Templates)
 *   TAB 4 = TRAINER ID (Editable Trainer Name, Real SMS Stats, Dual-SIM Picker, SMS Signature & OTA)
 *   TAB 5 = DEX CONTACTS (Overhauled Tactical Phonebook Directory)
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
    private static final int REQ_PICK_CONTACT_NEW = 102;
    private static final int REQ_DEFAULT_SMS = 103;
    private static final int REQ_PICK_VIP_CONTACT = 104;
    private static final int REQ_LOC_PERM = 105;
    private static final int REQ_PICK_DISPATCH_TARGET = 106;

    private int activeTab = TAB_INBOX;
    private String searchQuery = "";
    private boolean scannerShowSpam = false;
    private int pendingVipSlot = -1;
    private String pendingDispatchDraft = null;
    private String lastGpsSummary = null;
    private String lastGpsShareMsg = null;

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
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private final Runnable debouncedInboxRefresh = new Runnable() {
        @Override
        public void run() {
            if (!isFinishing() && (activeTab == TAB_INBOX || activeTab == TAB_SCANNER || activeTab == TAB_TRAINER)) {
                renderActiveTab();
            }
        }
    };

    private final ContentObserver smsDbObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            uiHandler.removeCallbacks(debouncedInboxRefresh);
            uiHandler.postDelayed(debouncedInboxRefresh, 320L);
        }
    };

    private final BroadcastReceiver smsRefreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            uiHandler.removeCallbacks(debouncedInboxRefresh);
            if (activeTab == TAB_INBOX || activeTab == TAB_SCANNER || activeTab == TAB_TRAINER) {
                renderActiveTab();
            }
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
        try {
            getContentResolver().registerContentObserver(Telephony.Sms.CONTENT_URI, true, smsDbObserver);
        } catch (Throwable ignored) {
        }
        renderActiveTab();
    }

    @Override
    protected void onPause() {
        super.onPause();
        uiHandler.removeCallbacks(debouncedInboxRefresh);
        try { unregisterReceiver(smsRefreshReceiver); } catch (Throwable ignored) {}
        try { getContentResolver().unregisterContentObserver(smsDbObserver); } catch (Throwable ignored) {}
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

        // 1. Brushed Crimson Pokédex Top Header Bar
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
        headerSub.setText("• DEX-OS v5.2 PRO");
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

        // 3. Brushed Crimson Pokédex 5-Tab Bottom Navigation Bar
        LinearLayout navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_BOTTOM_NAV, d));
        navBar.setPadding(dp(4), dp(6), dp(4), dp(8));

        String[] navTexts = { "💬\nDEX CHAT", "◎\nSCANNER", "⚡\nPARTY", "📍\nRADAR", "🪪\nTRAINER ID" };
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
        headerSub.setText("• " + unread + " UNREAD • " + (demo ? "KANTO DEMO" : (SmsRepository.isDefaultSmsApp(this) ? "DEFAULT SMS" : SmsRepository.getCarrierName(this) + " SMS")));

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        EditText search = makeDexSearchBar("🔍  Search chats...", d);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.setMargins(dp(12), dp(10), dp(12), dp(6));
        wrap.addView(search, sLp);

        // Quick Contacts Section Header (with 1-tap EDIT button in real S24 SMS mode)
        if (!demo) {
            LinearLayout qcHdr = new LinearLayout(this);
            qcHdr.setOrientation(LinearLayout.HORIZONTAL);
            qcHdr.setGravity(Gravity.CENTER_VERTICAL);
            qcHdr.setPadding(dp(14), dp(2), dp(14), dp(4));

            TextView qcLbl = new TextView(this);
            qcLbl.setText("QUICK CONTACTS  •  REAL PEOPLE");
            qcLbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            qcLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            qcLbl.setTextColor(0xFF7FA2C2);
            qcHdr.addView(qcLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView qcEdit = new TextView(this);
            qcEdit.setText("✎ EDIT QUICK CONTACTS");
            qcEdit.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            qcEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            qcEdit.setTextColor(0xFFFFD036);
            qcEdit.setPadding(dp(9), dp(4), dp(9), dp(4));
            qcEdit.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, 0xFF1A293B));
            qcEdit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(MainActivity.this);
                    QuickContactsManager.showManageQuickContactsDialog(MainActivity.this, allThreads, new Runnable() {
                        @Override public void run() { renderInboxTab(); }
                    });
                }
            });
            qcHdr.addView(qcEdit);
            wrap.addView(qcHdr);
        }

        // Real-Person Quick Contacts Strip (uses contact default photo first; Pokémon Trainer fallback only if no photo)
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(12), dp(2), dp(12), dp(8));

        int[] rings = { 0xFF2AE888, 0xFF38D9F5, 0xFFFFB703, 0xFFB84AE0, 0xFFE63946 };
        List<QuickContactsManager.QuickItem> quickItems = QuickContactsManager.getQuickContacts(this, allThreads, demo);
        for (int i = 0; i < quickItems.size(); i++) {
            final QuickContactsManager.QuickItem qi = quickItems.get(i);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(68), ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = dp(8);

            CircularAvatarView av = new CircularAvatarView(this);
            av.setContactAvatar(qi.photoUri, qi.avatarResId, rings[i % rings.length], true, rings[i % rings.length]);
            col.addView(av, new LinearLayout.LayoutParams(dp(54), dp(54)));

            TextView nm = new TextView(this);
            String shortName = qi.displayName != null && qi.displayName.length() > 9
                ? qi.displayName.substring(0, 9) : qi.displayName;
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
            st.setText(TextUtils.isEmpty(qi.statusLabel) ? "contact" : qi.statusLabel);
            st.setTypeface(Typeface.SANS_SERIF);
            st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            st.setTextColor(rings[i % rings.length]);
            st.setGravity(Gravity.CENTER);
            col.addView(st);

            final Runnable openQuickChat = new Runnable() {
                @Override
                public void run() {
                    GbaSoundEngine.playMenuSelect(MainActivity.this);
                    Intent ci = new Intent(MainActivity.this, ChatActivity.class);
                    ci.putExtra("address", qi.address);
                    ci.putExtra("name", qi.displayName);
                    ci.putExtra("photo_uri", qi.photoUri);
                    ci.putExtra("subtitle", demo ? "KANTO LINK" : qi.address);
                    ci.putExtra("avatar", qi.avatarResId);
                    ci.putExtra("demo", demo);
                    startActivity(ci);
                }
            };

            col.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openQuickChat.run(); }
            });

            if (!demo) {
                col.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        GbaSoundEngine.playMenuSelect(MainActivity.this);
                        QuickContactsManager.showQuickItemOptionsDialog(MainActivity.this, qi, allThreads, openQuickChat, new Runnable() {
                            @Override public void run() { renderInboxTab(); }
                        });
                        return true;
                    }
                });
            }
            strip.addView(col, cLp);
        }

        // Trailing "+ / ✎ Edit" Circular Tile inside the Quick Contacts strip
        if (!demo) {
            LinearLayout editTile = new LinearLayout(this);
            editTile.setOrientation(LinearLayout.VERTICAL);
            editTile.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT);

            TextView eCircle = new TextView(this);
            eCircle.setText("＋");
            eCircle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
            eCircle.setTextColor(0xFFFFD036);
            eCircle.setGravity(Gravity.CENTER);
            eCircle.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_AVATAR_RING, d, 0xCCFFD036));
            editTile.addView(eCircle, new LinearLayout.LayoutParams(dp(54), dp(54)));

            TextView eNm = new TextView(this);
            eNm.setText("Edit");
            eNm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            eNm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            eNm.setTextColor(0xFFFFD036);
            eNm.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams enLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            enLp.topMargin = dp(4);
            editTile.addView(eNm, enLp);

            TextView eSub = new TextView(this);
            eSub.setText("customize");
            eSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
            eSub.setTextColor(0xFF8CA5BE);
            eSub.setGravity(Gravity.CENTER);
            editTile.addView(eSub);

            editTile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(MainActivity.this);
                    QuickContactsManager.showManageQuickContactsDialog(MainActivity.this, allThreads, new Runnable() {
                        @Override public void run() { renderInboxTab(); }
                    });
                }
            });
            strip.addView(editTile, eLp);
        }

        hsv.addView(strip);
        wrap.addView(hsv);

        if (!demo && (!SmsRepository.hasReadSmsPermission(this) || !SmsRepository.hasSendSmsPermission(this))) {
            wrap.addView(makePermissionCard("ENABLE REAL S24 ULTRA SMS",
                "Grant SMS, Contacts & Phone State permissions to read and send live texts with delivery status.", d));
        } else if (!demo && !SmsRepository.isDefaultSmsApp(this)) {
            LinearLayout defBar = new LinearLayout(this);
            defBar.setOrientation(LinearLayout.HORIZONTAL);
            defBar.setGravity(Gravity.CENTER_VERTICAL);
            defBar.setPadding(dp(12), dp(8), dp(10), dp(8));
            defBar.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
            LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dbLp.setMargins(dp(12), 0, dp(12), dp(8));

            TextView dbTxt = new TextView(this);
            dbTxt.setText("⚡ Set as Default SMS to sync sent messages across all phone SMS apps");
            dbTxt.setTypeface(Typeface.SANS_SERIF);
            dbTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            dbTxt.setTextColor(0xFFC8E2F4);
            defBar.addView(dbTxt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView dbBtn = makeDexPillButton("SET DEFAULT", 0xFF38D9F5, 0xFF0A1019, d);
            dbBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
            dbBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            dbBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(MainActivity.this);
                    requestDefaultSmsRole();
                }
            });
            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            btnLp.leftMargin = dp(8);
            defBar.addView(dbBtn, btnLp);
            wrap.addView(defBar, dbLp);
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

    // ==================== 02 | DEX SCANNER: REAL OTP VAULT + TEAM ROCKET SPAM SHIELD ====================
    private void renderScannerTab() {
        final float d = getResources().getDisplayMetrics().density;
        SmsScannerEngine.ScanReport rep = SmsScannerEngine.scanInbox(this);

        headerTitle.setText("DEX SMS SCANNER");
        headerSub.setText("// OTP VAULT (" + rep.otps.size() + ") • SPAM SHIELD (" + rep.threats.size() + " FLAGGED)");

        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(18));

        // Compact Holographic Alakazam Scanner Telemetry Card
        LinearLayout hud = new LinearLayout(this);
        hud.setOrientation(LinearLayout.HORIZONTAL);
        hud.setGravity(Gravity.CENTER_VERTICAL);
        hud.setPadding(dp(12), dp(10), dp(12), dp(10));
        hud.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));

        DexScannerView miniRadar = new DexScannerView(this);
        miniRadar.setTarget(scannerShowSpam ? R.drawable.ic_fr_youtube : R.drawable.ic_fr_chatgpt, 100, true);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(dp(84), dp(84));
        rLp.rightMargin = dp(12);
        hud.addView(miniRadar, rLp);

        LinearLayout hInfo = new LinearLayout(this);
        hInfo.setOrientation(LinearLayout.VERTICAL);
        TextView h1 = new TextView(this);
        h1.setText("SCANNED " + rep.totalScanned + " MESSAGES");
        h1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        h1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        h1.setTextColor(0xFF38D9F5);
        TextView h2 = new TextView(this);
        h2.setText("OTP CODES FOUND: " + rep.otps.size() + "\nTEAM ROCKET THREATS: " + rep.threats.size()
            + "\nSHIELD STATUS: " + (rep.threats.isEmpty() ? "CLEAN ✓" : "ALERT ⚠"));
        h2.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        h2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        h2.setTextColor(rep.threats.isEmpty() ? 0xFF2AE888 : 0xFFFFD036);
        h2.setPadding(0, dp(3), 0, 0);
        hInfo.addView(h1);
        hInfo.addView(h2);
        hud.addView(hInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(hud);

        // Mode Toggle Pills: [OTP VAULT] | [SPAM SHIELD] | [↻ RESCAN]
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(10);
        tLp.bottomMargin = dp(10);

        TextView bOtp = makeDexPillButton("🔑 OTP VAULT (" + rep.otps.size() + ")",
            !scannerShowSpam ? 0xFF38D9F5 : 0xFF162638, !scannerShowSpam ? 0xFF0A1019 : 0xFFC8E2F4, d);
        bOtp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { GbaSoundEngine.playCursorMove(MainActivity.this); scannerShowSpam = false; renderScannerTab(); }
        });
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p1.rightMargin = dp(6);
        tabs.addView(bOtp, p1);

        TextView bSpam = makeDexPillButton("🛡 SPAM (" + rep.threats.size() + ")",
            scannerShowSpam ? 0xFFE63946 : 0xFF162638, 0xFFFFFFFF, d);
        bSpam.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { GbaSoundEngine.playCursorMove(MainActivity.this); scannerShowSpam = true; renderScannerTab(); }
        });
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p2.rightMargin = dp(6);
        tabs.addView(bSpam, p2);

        TextView bRescan = makeDexPillButton("↻", 0xFF162638, 0xFFFFD036, d);
        bRescan.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { GbaSoundEngine.playMenuSelect(MainActivity.this); renderScannerTab(); }
        });
        tabs.addView(bRescan);
        col.addView(tabs, tLp);

        if (!scannerShowSpam) {
            if (rep.otps.isEmpty()) {
                col.addView(makeEmptyInfoCard("NO RECENT OTP CODES", "Verification codes from GCash, Banks, Google, and apps will appear here automatically for 1-tap copying!", d));
            } else {
                for (final SmsScannerEngine.OtpHit hit : rep.otps) {
                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.HORIZONTAL);
                    card.setGravity(Gravity.CENTER_VERTICAL);
                    card.setPadding(dp(12), dp(10), dp(12), dp(10));
                    card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
                    LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    cLp.bottomMargin = dp(8);

                    LinearLayout left = new LinearLayout(this);
                    left.setOrientation(LinearLayout.VERTICAL);
                    TextView codeTv = new TextView(this);
                    codeTv.setText(hit.code);
                    codeTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                    codeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
                    codeTv.setTextColor(0xFF38D9F5);
                    TextView metaTv = new TextView(this);
                    metaTv.setText(hit.sender.toUpperCase(Locale.US) + "  •  " + SmsRepository.formatTime(hit.timestamp));
                    metaTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                    metaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                    metaTv.setTextColor(0xFFFFD036);
                    TextView snTv = new TextView(this);
                    snTv.setText(hit.snippet);
                    snTv.setTypeface(Typeface.SANS_SERIF);
                    snTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    snTv.setTextColor(0xFFA8C0D6);
                    snTv.setMaxLines(2);
                    snTv.setEllipsize(TextUtils.TruncateAt.END);
                    left.addView(codeTv);
                    left.addView(metaTv);
                    left.addView(snTv);
                    card.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView copyBtn = makeDexPillButton("📋 COPY", 0xFF38D9F5, 0xFF0A1019, d);
                    copyBtn.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            GbaSoundEngine.playSendChime(MainActivity.this);
                            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("OTP", hit.code));
                            Toast.makeText(MainActivity.this, "Copied OTP: " + hit.code, Toast.LENGTH_SHORT).show();
                        }
                    });
                    LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    bLp.leftMargin = dp(8);
                    card.addView(copyBtn, bLp);
                    col.addView(card, cLp);
                }
            }
        } else {
            if (rep.threats.isEmpty()) {
                col.addView(makeEmptyInfoCard("TEAM ROCKET SHIELD: ALL CLEAR ✓", "Zero phishing links or suspicious scam texts found across your last " + rep.totalScanned + " incoming messages!", d));
            } else {
                for (SmsScannerEngine.SpamHit sp : rep.threats) {
                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(12), dp(10), dp(12), dp(10));
                    card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
                    LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    cLp.bottomMargin = dp(8);

                    TextView t1 = new TextView(this);
                    t1.setText("⚠ " + sp.reason);
                    t1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                    t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    t1.setTextColor(0xFFFF5A66);
                    TextView t2 = new TextView(this);
                    t2.setText("FROM: " + sp.sender + "  •  " + SmsRepository.formatTime(sp.timestamp));
                    t2.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                    t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                    t2.setTextColor(0xFFFFD036);
                    TextView t3 = new TextView(this);
                    t3.setText(sp.snippet);
                    t3.setTypeface(Typeface.SANS_SERIF);
                    t3.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    t3.setTextColor(0xFFC8DAE8);
                    t3.setMaxLines(3);
                    t3.setEllipsize(TextUtils.TruncateAt.END);
                    card.addView(t1);
                    card.addView(t2);
                    card.addView(t3);
                    col.addView(card, cLp);
                }
            }
        }

        sc.addView(col);
        contentHost.addView(sc);
    }

    // ==================== 03 | PARTY: 6-SLOT PINNED VIP FAVORITE CONTACTS ====================
    private void renderPartyTab() {
        final float d = getResources().getDisplayMetrics().density;
        List<ContactsRepository.PartyMon> partners = ContactsRepository.getParty();
        int assigned = 0;
        for (int i = 0; i < 6; i++) {
            if (!TextUtils.isEmpty(GbaPrefs.getVipSlotNumber(this, i))) assigned++;
        }

        headerTitle.setText("VIP PARTY SQUAD");
        headerSub.setText("// PINNED FAVORITES (" + assigned + "/6) • 1-TAP CALL & CHAT");

        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(16));

        for (int i = 0; i < 6; i++) {
            final int slotIdx = i;
            final ContactsRepository.PartyMon partner = partners.get(i % partners.size());
            final String vipName = GbaPrefs.getVipSlotName(this, i);
            final String vipNum  = GbaPrefs.getVipSlotNumber(this, i);
            final boolean isBound = !TextUtils.isEmpty(vipNum);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(10), dp(10), dp(10));
            card.setBackground(new DexUiDrawable(isBound ? DexUiDrawable.TYPE_HOLO_CARD : DexUiDrawable.TYPE_DEX_CARD, d));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = dp(8);

            final SmsRepository.ContactProfile vipProfile = isBound
                ? SmsRepository.resolveContactProfile(this, vipNum, null) : null;
            final String vipPhotoUri = vipProfile != null ? vipProfile.photoUri : null;

            CircularAvatarView av = new CircularAvatarView(this);
            av.setContactAvatar(vipPhotoUri, partner.avatarResId, isBound ? partner.type1Color : 0xFF3E5266, isBound, 0xFF2AE888);
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(dp(52), dp(52));
            aLp.rightMargin = dp(12);
            card.addView(av, aLp);

            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);

            TextView titleTv = new TextView(this);
            titleTv.setText(isBound ? vipName.toUpperCase(Locale.US) : "SLOT #" + (i + 1) + " • " + partner.name);
            titleTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            titleTv.setTextColor(isBound ? 0xFFFFFFFF : 0xFF9EB5CA);
            titleTv.setSingleLine(true);
            mid.addView(titleTv);

            TextView subTv = new TextView(this);
            subTv.setText(isBound ? partner.name + " PARTNER • " + vipNum : "Tap '+ PIN' to assign a VIP contact here");
            subTv.setTypeface(Typeface.MONOSPACE);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            subTv.setTextColor(isBound ? 0xFF38D9F5 : 0xFF6E849A);
            subTv.setSingleLine(true);
            mid.addView(subTv);
            card.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (isBound) {
                TextView callBtn = makeDexPillButton("📞", 0xFF193245, 0xFF2AE888, d);
                callBtn.setPadding(dp(9), dp(7), dp(9), dp(7));
                callBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        GbaSoundEngine.playCursorMove(MainActivity.this);
                        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + vipNum)));
                    }
                });
                LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                b1.rightMargin = dp(5);
                card.addView(callBtn, b1);

                TextView chatBtn = makeDexPillButton("💬", 0xFF193245, 0xFF38D9F5, d);
                chatBtn.setPadding(dp(9), dp(7), dp(9), dp(7));
                chatBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        GbaSoundEngine.playMenuSelect(MainActivity.this);
                        Intent ci = new Intent(MainActivity.this, ChatActivity.class);
                        ci.putExtra("address", vipNum);
                        ci.putExtra("name", vipName);
                        ci.putExtra("photo_uri", vipPhotoUri);
                        ci.putExtra("subtitle", "VIP PARTY #" + (slotIdx + 1));
                        ci.putExtra("avatar", SmsRepository.pickAvatarForAddress(vipNum));
                        ci.putExtra("demo", false);
                        startActivity(ci);
                    }
                });
                LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                b2.rightMargin = dp(5);
                card.addView(chatBtn, b2);

                TextView editBtn = makeDexPillButton("✎", 0xFF2B2230, 0xFFFFD036, d);
                editBtn.setPadding(dp(8), dp(7), dp(8), dp(7));
                editBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showVipSlotMenu(slotIdx, vipName); }
                });
                card.addView(editBtn);
            } else {
                TextView pinBtn = makeDexPillButton("+ PIN", 0xFF38D9F5, 0xFF0A1019, d);
                pinBtn.setPadding(dp(11), dp(7), dp(11), dp(7));
                pinBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        GbaSoundEngine.playMenuSelect(MainActivity.this);
                        pendingVipSlot = slotIdx;
                        startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_PICK_VIP_CONTACT);
                    }
                });
                card.addView(pinBtn);
            }

            col.addView(card, cLp);
        }

        sc.addView(col);
        contentHost.addView(sc);
    }

    private void showVipSlotMenu(final int slotIdx, String currentName) {
        new AlertDialog.Builder(this)
            .setTitle("VIP SLOT #" + (slotIdx + 1) + " — " + currentName)
            .setItems(new String[] { "Change VIP Contact", "Clear Slot" }, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    if (which == 0) {
                        pendingVipSlot = slotIdx;
                        startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_PICK_VIP_CONTACT);
                    } else {
                        GbaPrefs.setVipSlot(MainActivity.this, slotIdx, "", "");
                        renderPartyTab();
                    }
                }
            })
            .show();
    }

    // ==================== 04 | RADAR (MAP): LIVE S24 GPS LOCATION SHARE + QUICK TEMPLATES ====================
    private void renderMapTab() {
        final float d = getResources().getDisplayMetrics().density;
        headerTitle.setText("FIELD RADAR");
        headerSub.setText("// LIVE GPS PING & QUICK SMS DISPATCH");

        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(18));

        // Interactive Radar Map Panel
        FrameLayout mapBox = new FrameLayout(this);
        final DexRadarMapView mapView = new DexRadarMapView(this);
        if (lastGpsSummary != null) {
            mapView.setBeacon("GPS LOCK ACQUIRED", lastGpsSummary);
        } else {
            mapView.setBeacon("TAP 'LOCK MY GPS'", "Ready to ping live coordinates via SMS");
        }
        mapBox.addView(mapView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        LinearLayout zoomCol = new LinearLayout(this);
        zoomCol.setOrientation(LinearLayout.VERTICAL);
        TextView zIn = makeHeaderCircleBtn("＋", d);
        zIn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { mapView.zoomIn(); } });
        TextView zOut = makeHeaderCircleBtn("－", d);
        zOut.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { mapView.zoomOut(); } });
        LinearLayout.LayoutParams zLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        zLp.bottomMargin = dp(6);
        zoomCol.addView(zIn, zLp);
        zoomCol.addView(zOut, new LinearLayout.LayoutParams(dp(34), dp(34)));
        FrameLayout.LayoutParams zfLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zfLp.gravity = Gravity.END | Gravity.BOTTOM;
        zfLp.setMargins(0, 0, dp(10), dp(10));
        mapBox.addView(zoomCol, zfLp);
        col.addView(mapBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        // Live GPS Actions Card
        LinearLayout gpsCard = new LinearLayout(this);
        gpsCard.setOrientation(LinearLayout.VERTICAL);
        gpsCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        gpsCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gLp.topMargin = dp(10);

        TextView gTitle = new TextView(this);
        gTitle.setText("📍 LIVE GPS LOCATION SMS");
        gTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        gTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        gTitle.setTextColor(0xFF38D9F5);
        gpsCard.addView(gTitle);

        TextView gSub = new TextView(this);
        gSub.setText(lastGpsSummary != null
            ? "Locked Coordinates: " + lastGpsSummary + "\nTap SEND LOCATION to text a Google Maps link!"
            : "Fetch your Galaxy S24 Ultra's real GPS coordinates and text a 1-tap Google Maps pin to anyone.");
        gSub.setTypeface(Typeface.SANS_SERIF);
        gSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        gSub.setTextColor(0xFFD6EAF8);
        gSub.setPadding(0, dp(4), 0, dp(10));
        gpsCard.addView(gSub);

        LinearLayout gBtns = new LinearLayout(this);
        gBtns.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnLock = makeDexPillButton("◎ LOCK MY GPS", 0xFF38D9F5, 0xFF0A1019, d);
        btnLock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playMenuSelect(MainActivity.this);
                fetchLiveGpsLocation();
            }
        });
        LinearLayout.LayoutParams gb1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gb1.rightMargin = dp(8);
        gBtns.addView(btnLock, gb1);

        TextView btnShare = makeDexPillButton("📤 SEND LOCATION", 0xFF2AE888, 0xFF0A1019, d);
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playSendChime(MainActivity.this);
                if (TextUtils.isEmpty(lastGpsShareMsg)) {
                    fetchLiveGpsLocation();
                    if (TextUtils.isEmpty(lastGpsShareMsg)) return;
                }
                startQuickDispatch(lastGpsShareMsg);
            }
        });
        gBtns.addView(btnShare, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        gpsCard.addView(gBtns);
        col.addView(gpsCard, gLp);

        // Quick Dispatch SMS Templates Card
        LinearLayout tplCard = new LinearLayout(this);
        tplCard.setOrientation(LinearLayout.VERTICAL);
        tplCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        tplCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(10);

        TextView tHdr = new TextView(this);
        tHdr.setText("⚡ QUICK DISPATCH TEMPLATES (TAP TO SEND)");
        tHdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tHdr.setTextColor(0xFFFFD036);
        tHdr.setPadding(0, 0, 0, dp(6));
        tplCard.addView(tHdr);

        String[] templates = {
            "📍 On my way! ETA about 15 mins.",
            "✅ Just arrived safely!",
            "📞 Busy right now — I'll call you back soon.",
            "⚡ Running low on battery, texting from Pokédex Messenger!"
        };
        for (final String tpl : templates) {
            addOptionRow(tplCard, tpl, d, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    GbaSoundEngine.playCursorMove(MainActivity.this);
                    startQuickDispatch(tpl);
                }
            });
        }
        col.addView(tplCard, tLp);

        sc.addView(col);
        contentHost.addView(sc);
    }

    private void fetchLiveGpsLocation() {
        boolean fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) {
            requestPermissions(new String[] {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQ_LOC_PERM);
            return;
        }
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            Location best = null;
            if (lm != null) {
                for (String prov : lm.getProviders(true)) {
                    Location loc = lm.getLastKnownLocation(prov);
                    if (loc != null && (best == null || loc.getTime() > best.getTime())) {
                        best = loc;
                    }
                }
            }
            if (best != null) {
                double lat = best.getLatitude();
                double lng = best.getLongitude();
                lastGpsSummary = String.format(Locale.US, "%.5f, %.5f (±%.0fm)", lat, lng, best.getAccuracy());
                lastGpsShareMsg = String.format(Locale.US,
                    "📍 [DEX-OS LOCATION PING] Here is my current location: https://maps.google.com/?q=%.6f,%.6f", lat, lng);
                GbaSoundEngine.playReceiveChime(this);
                Toast.makeText(this, "GPS Locked: " + lastGpsSummary, Toast.LENGTH_SHORT).show();
                renderMapTab();
            } else {
                Toast.makeText(this, "Turn on Location/GPS in Quick Panel and try Lock GPS again.", Toast.LENGTH_LONG).show();
            }
        } catch (Throwable e) {
            Toast.makeText(this, "GPS error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void startQuickDispatch(String draftMessage) {
        pendingDispatchDraft = draftMessage;
        Toast.makeText(this, "Pick a recipient to send this dispatch!", Toast.LENGTH_SHORT).show();
        startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_PICK_DISPATCH_TARGET);
    }

    // ==================== 05 | TRAINER ID: REAL STATS, DUAL-SIM PICKER & SIGNATURE ====================
    private void renderTrainerIdTab() {
        final float d = getResources().getDisplayMetrics().density;
        SmsRepository.SmsStats stats = SmsRepository.computeRealSmsStats(this);

        headerTitle.setText("TRAINER CARD");
        headerSub.setText("// " + GbaPrefs.getTrainerName(this).toUpperCase(Locale.US) + " • " + stats.carrierName);

        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(12), dp(12), dp(20));

        // Editable Trainer Profile + Real S24 SMS Analytics Card
        LinearLayout idCard = new LinearLayout(this);
        idCard.setOrientation(LinearLayout.VERTICAL);
        idCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        idCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));

        LinearLayout idTop = new LinearLayout(this);
        idTop.setOrientation(LinearLayout.HORIZONTAL);
        idTop.setGravity(Gravity.CENTER_VERTICAL);

        CircularAvatarView red = new CircularAvatarView(this);
        red.setAvatar(R.drawable.av_red, 0xFFE63946, true, 0xFF2AE888);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(dp(60), dp(60));
        rLp.rightMargin = dp(12);
        idTop.addView(red, rLp);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView n = new TextView(this);
        n.setText(GbaPrefs.getTrainerName(this).toUpperCase(Locale.US));
        n.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        n.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        n.setTextColor(0xFFFFFFFF);
        TextView rk = new TextView(this);
        rk.setText("CARRIER: " + stats.carrierName + " • " + (SmsRepository.isDefaultSmsApp(this) ? "DEFAULT SMS ✓" : "LINKED SMS"));
        rk.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        rk.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        rk.setTextColor(0xFF38D9F5);
        info.addView(n);
        info.addView(rk);
        idTop.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView editNm = makeDexPillButton("✎ NAME", 0xFF193245, 0xFFFFD036, d);
        editNm.setPadding(dp(9), dp(7), dp(9), dp(7));
        editNm.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showEditTrainerNameDialog(); }
        });
        idTop.addView(editNm);
        idCard.addView(idTop);

        // Real SMS Telemetry Stats Grid
        TextView statTv = new TextView(this);
        statTv.setText("REAL S24 TELEMETRY:   " + stats.totalReceived + " RECEIVED  •  " + stats.totalSent + " SENT  •  " + stats.threadCount + " CHATS");
        statTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        statTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        statTv.setTextColor(0xFFFFD036);
        statTv.setPadding(0, dp(12), 0, 0);
        idCard.addView(statTv);
        col.addView(idCard);

        // Messaging Controls (Dual-SIM Picker + Auto Signature + Audio + Default SMS + OTA)
        LinearLayout optCard = new LinearLayout(this);
        optCard.setOrientation(LinearLayout.VERTICAL);
        optCard.setPadding(dp(14), dp(12), dp(14), dp(14));
        optCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oLp.topMargin = dp(10);

        TextView oTitle = new TextView(this);
        oTitle.setText("MESSAGING & DEX-OS CONTROLS");
        oTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        oTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        oTitle.setTextColor(0xFF38D9F5);
        oTitle.setPadding(0, 0, 0, dp(6));
        optCard.addView(oTitle);

        int prefSub = GbaPrefs.getPreferredSimSubId(this);
        String simLabel = "SYSTEM DEFAULT SIM";
        for (SmsRepository.SimChoice scChoice : SmsRepository.getAvailableSims(this)) {
            if (scChoice.subId == prefSub) simLabel = scChoice.label;
        }
        addOptionRow(optCard, "OUTGOING SIM: " + simLabel, d, new View.OnClickListener() {
            @Override public void onClick(View v) { showSimPickerDialog(); }
        });

        boolean sigOn = GbaPrefs.isSignatureEnabled(this);
        addOptionRow(optCard, "AUTO SMS SIGNATURE: " + (sigOn ? "ON (" + GbaPrefs.getSmsSignature(this) + ")" : "OFF"), d, new View.OnClickListener() {
            @Override public void onClick(View v) { showSignatureDialog(); }
        });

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

    private void showEditTrainerNameDialog() {
        final EditText et = new EditText(this);
        et.setText(GbaPrefs.getTrainerName(this));
        et.setSingleLine(true);
        new AlertDialog.Builder(this)
            .setTitle("EDIT TRAINER NAME")
            .setView(et)
            .setPositiveButton("SAVE", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    GbaPrefs.setTrainerName(MainActivity.this, et.getText().toString());
                    renderTrainerIdTab();
                }
            })
            .setNegativeButton("CANCEL", null)
            .show();
    }

    private void showSimPickerDialog() {
        if (!SmsRepository.hasPhoneStatePermission(this)) {
            requestPermissions(new String[] { Manifest.permission.READ_PHONE_STATE }, REQ_PERMS);
            return;
        }
        final List<SmsRepository.SimChoice> sims = SmsRepository.getAvailableSims(this);
        String[] labels = new String[sims.size()];
        for (int i = 0; i < sims.size(); i++) labels[i] = sims.get(i).label;
        new AlertDialog.Builder(this)
            .setTitle("SELECT OUTGOING SMS SIM")
            .setItems(labels, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    GbaPrefs.setPreferredSimSubId(MainActivity.this, sims.get(which).subId);
                    Toast.makeText(MainActivity.this, "Outgoing SMS set to: " + sims.get(which).label, Toast.LENGTH_SHORT).show();
                    renderTrainerIdTab();
                }
            })
            .show();
    }

    private void showSignatureDialog() {
        final EditText et = new EditText(this);
        et.setText(GbaPrefs.getSmsSignature(this));
        et.setHint("e.g. — Sent via DEX-OS");
        new AlertDialog.Builder(this)
            .setTitle("AUTO SMS SIGNATURE")
            .setMessage("Appends a short trainer signature to outgoing SMS.")
            .setView(et)
            .setPositiveButton("ENABLE & SAVE", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    GbaPrefs.setSmsSignature(MainActivity.this, et.getText().toString());
                    GbaPrefs.setSignatureEnabled(MainActivity.this, true);
                    renderTrainerIdTab();
                }
            })
            .setNeutralButton("TURN OFF", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    GbaPrefs.setSignatureEnabled(MainActivity.this, false);
                    renderTrainerIdTab();
                }
            })
            .setNegativeButton("CANCEL", null)
            .show();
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
                "Grant Contacts access to view and call your full Galaxy phonebook inside DEX-OS.", d));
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
        av.setContactAvatar(c.photoUri, c.avatarResId, c.ringColor, true, 0xFF2AE888);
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
                i.putExtra("photo_uri", c.photoUri);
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

    private LinearLayout makeEmptyInfoCard(String title, String desc, float d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        t.setTextColor(0xFF2AE888);
        TextView b = new TextView(this);
        b.setText(desc);
        b.setTypeface(Typeface.SANS_SERIF);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        b.setTextColor(0xFFA8C0D6);
        b.setPadding(0, dp(4), 0, 0);
        card.addView(t);
        card.addView(b);
        return card;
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
        i.putExtra("photo_uri", item.photoUri);
        i.putExtra("subtitle", item.subtitle);
        i.putExtra("avatar", item.avatarResId);
        i.putExtra("demo", item.address != null && item.address.startsWith("KANTO_"));
        startActivity(i);
    }

    private void requestSmsPermissions() {
        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.READ_SMS);
        perms.add(Manifest.permission.SEND_SMS);
        perms.add(Manifest.permission.RECEIVE_SMS);
        perms.add(Manifest.permission.READ_CONTACTS);
        perms.add(Manifest.permission.READ_PHONE_STATE);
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
                startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_PICK_CONTACT_NEW);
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
        if (requestCode == REQ_PERMS) {
            if (SmsRepository.hasReadSmsPermission(this)) {
                GbaPrefs.setDemoMode(this, false);
            }
            renderActiveTab();
        } else if (requestCode == REQ_LOC_PERM) {
            fetchLiveGpsLocation();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            if (requestCode == REQ_DEFAULT_SMS) renderActiveTab();
            return;
        }
        if (data.getData() != null && (requestCode == REQ_PICK_CONTACT_NEW || requestCode == REQ_PICK_VIP_CONTACT || requestCode == REQ_PICK_DISPATCH_TARGET)) {
            Cursor c = null;
            try {
                c = getContentResolver().query(data.getData(), new String[] {
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                }, null, null, null);
                if (c != null && c.moveToFirst()) {
                    String num = c.getString(0);
                    String name = c.getString(1);
                    if (TextUtils.isEmpty(name)) name = num;
                    if (requestCode == REQ_PICK_CONTACT_NEW && activeNewNumberInput != null) {
                        activeNewNumberInput.setText(num);
                    } else if (requestCode == REQ_PICK_VIP_CONTACT && pendingVipSlot >= 0) {
                        GbaPrefs.setVipSlot(this, pendingVipSlot, name, num);
                        pendingVipSlot = -1;
                        GbaSoundEngine.playSendChime(this);
                        renderPartyTab();
                    } else if (requestCode == REQ_PICK_DISPATCH_TARGET && !TextUtils.isEmpty(pendingDispatchDraft)) {
                        String draft = pendingDispatchDraft;
                        pendingDispatchDraft = null;
                        GbaPrefs.setDemoMode(this, false);
                        Intent ci = new Intent(this, ChatActivity.class);
                        ci.putExtra("address", num);
                        ci.putExtra("name", name);
                        ci.putExtra("subtitle", num);
                        ci.putExtra("avatar", SmsRepository.pickAvatarForAddress(num));
                        ci.putExtra("demo", false);
                        ci.putExtra(ChatActivity.EXTRA_DRAFT_TEXT, draft);
                        startActivity(ci);
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.close();
            }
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
            av.setContactAvatar(item.photoUri, item.avatarResId, item.unreadCount > 0 ? 0xFFE63946 : 0xFF38D9F5, item.unreadCount > 0, 0xFFE63946);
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
            av.setContactAvatar(c.photoUri, c.avatarResId, c.ringColor, true, 0xFF2AE888);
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
                    i.putExtra("photo_uri", c.photoUri);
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
