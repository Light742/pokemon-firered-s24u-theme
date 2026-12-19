package com.firered.pokecomm;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 02 | DEX CHAT (ACTIVE) — Full Modern DEX-OS v5.2 Pokédex Chat Interface
 * featuring the glowing blue Pokédex lens header, quick-switch HD Trainer avatar strip,
 * circular inline avatars, glowing Holo-Cyan outgoing bubbles, interactive Holographic
 * Gen 1 Stat Cards (with cyan progress bars), amber Field Alert bar, & Poké Ball send button.
 */
public class ChatActivity extends Activity {

    private static final String HOLO_PREFIX = "[HOLO_DEX_CARD]";

    private String address;
    private String contactName;
    private String subtitle;
    private int avatarResId;
    private boolean demoMode;

    private ListView msgListView;
    private MessageAdapter adapter;
    private final List<SmsRepository.MessageItem> messages = new ArrayList<>();
    private EditText inputBox;
    private LinearLayout quickTray;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int holoIndex = 0;

    private final BroadcastReceiver smsRefreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!demoMode) reloadMessages(true);
        }
    };

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        parseLaunchIntent(getIntent());
        buildUi();
        reloadMessages(false);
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
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(smsRefreshReceiver); } catch (Throwable ignored) {}
    }

    private void parseLaunchIntent(Intent intent) {
        address = intent.getStringExtra("address");
        contactName = intent.getStringExtra("name");
        subtitle = intent.getStringExtra("subtitle");
        avatarResId = intent.getIntExtra("avatar", 0);
        demoMode = intent.getBooleanExtra("demo", false);

        if (TextUtils.isEmpty(address) && intent.getData() != null) {
            String ssp = intent.getData().getSchemeSpecificPart();
            if (!TextUtils.isEmpty(ssp)) {
                address = ssp.split("\\?")[0];
                demoMode = false;
            }
        }
        if (TextUtils.isEmpty(address)) {
            address = "KANTO_RED";
            demoMode = true;
        }
        if (TextUtils.isEmpty(contactName)) {
            contactName = SmsRepository.resolveContactName(this, address, null);
        }
        if (TextUtils.isEmpty(subtitle)) {
            subtitle = demoMode ? "DEX-OS LINK • ACTIVE" : address;
        }
        if (avatarResId == 0) {
            avatarResId = SmsRepository.pickAvatarForAddress(address);
        }
    }

    private void buildUi() {
        float d = getResources().getDisplayMetrics().density;

        FrameLayout outer = new FrameLayout(this);
        outer.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_TACTICAL_BG, d));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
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

        // 1. Brushed Crimson Pokédex Chat Header (with glowing blue Pokédex camera orb!)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), dp(10), dp(10), dp(11));
        header.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_CRIMSON_HEADER, d));

        TextView backBtn = new TextView(this);
        backBtn.setText("◀");
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        backBtn.setTextColor(0xFF38D9F5);
        backBtn.setPadding(dp(6), dp(6), dp(8), dp(6));
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ChatActivity.this);
                finish();
            }
        });
        header.addView(backBtn);

        CircularAvatarView av = new CircularAvatarView(this);
        av.setAvatar(avatarResId, 0xFF38D9F5, true, 0xFF2AE888);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        avLp.rightMargin = dp(10);
        header.addView(av, avLp);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView tvName = new TextView(this);
        tvName.setText("POKÉDEX CHAT");
        tvName.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tvName.setTextColor(0xFFFFFFFF);
        tvName.setSingleLine(true);

        TextView tvSub = new TextView(this);
        tvSub.setText(contactName.toUpperCase(Locale.US) + "  •  ACTIVE");
        tvSub.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        tvSub.setTextColor(0xFF38D9F5);
        tvSub.setSingleLine(true);

        info.addView(tvName);
        info.addView(tvSub);
        header.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!demoMode && !address.startsWith("KANTO_")) {
            TextView callBtn = makeHeaderIconBtn("📞", d);
            callBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(ChatActivity.this);
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + address)));
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(6);
            header.addView(callBtn, clp);
        }

        TextView holoBtn = makeHeaderIconBtn("⚡ DEX", d);
        holoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playSendChime(ChatActivity.this);
                sendHoloStatCard();
            }
        });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.rightMargin = dp(6);
        header.addView(holoBtn, hlp);

        TextView cmdBtn = makeHeaderIconBtn("CMD", d);
        cmdBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GbaSoundEngine.playCursorMove(ChatActivity.this);
                quickTray.setVisibility(quickTray.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        });
        header.addView(cmdBtn);
        content.addView(header);

        // 2. Horizontal Quick-Switch Avatar Strip (matches 02 | DEX CHAT!)
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(0xCC0C141F);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(12), dp(8), dp(12), dp(8));

        List<SmsRepository.ThreadItem> peers = SmsRepository.loadThreads(this, demoMode);
        int[] rings = { 0xFF2AE888, 0xFF38D9F5, 0xFFFFB703, 0xFFB84AE0, 0xFFE63946 };
        for (int i = 0; i < Math.min(6, peers.size()); i++) {
            final SmsRepository.ThreadItem p = peers.get(i);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = dp(8);

            boolean isCurrent = p.address != null && p.address.equals(address);
            CircularAvatarView pav = new CircularAvatarView(this);
            pav.setAvatar(p.avatarResId, isCurrent ? 0xFFFFD036 : rings[i % rings.length], true, rings[i % rings.length]);
            col.addView(pav, new LinearLayout.LayoutParams(dp(44), dp(44)));

            TextView pn = new TextView(this);
            String sn = p.displayName != null && p.displayName.length() > 8 ? p.displayName.substring(0, 8) : p.displayName;
            pn.setText(sn);
            pn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            pn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            pn.setTextColor(isCurrent ? 0xFFFFD036 : 0xFFB0C6DA);
            pn.setSingleLine(true);
            pn.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nLp.topMargin = dp(3);
            col.addView(pn, nLp);

            col.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (p.address != null && !p.address.equals(address)) {
                        GbaSoundEngine.playCursorMove(ChatActivity.this);
                        Intent sw = new Intent(ChatActivity.this, ChatActivity.class);
                        sw.putExtra("address", p.address);
                        sw.putExtra("name", p.displayName);
                        sw.putExtra("subtitle", p.subtitle);
                        sw.putExtra("avatar", p.avatarResId);
                        sw.putExtra("demo", demoMode);
                        startActivity(sw);
                        finish();
                    }
                }
            });
            strip.addView(col, cLp);
        }
        hsv.addView(strip);
        content.addView(hsv);

        // 3. Modern DEX-OS Message Stream
        msgListView = new ListView(this);
        msgListView.setDivider(null);
        msgListView.setDividerHeight(dp(10));
        msgListView.setPadding(dp(12), dp(10), dp(12), dp(10));
        msgListView.setClipToPadding(false);
        msgListView.setTranscriptMode(ListView.TRANSCRIPT_MODE_ALWAYS_SCROLL);
        msgListView.setStackFromBottom(true);
        msgListView.setBackgroundColor(Color.TRANSPARENT);

        adapter = new MessageAdapter();
        msgListView.setAdapter(adapter);
        content.addView(msgListView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 4. Amber Field Alert Strip (matches 02 | DEX CHAT!)
        LinearLayout alertStrip = new LinearLayout(this);
        alertStrip.setOrientation(LinearLayout.HORIZONTAL);
        alertStrip.setGravity(Gravity.CENTER_VERTICAL);
        alertStrip.setPadding(dp(12), dp(6), dp(12), dp(6));
        alertStrip.setBackgroundColor(0xEE111B28);
        TextView alertTv = new TextView(this);
        alertTv.setText("⚠ FIELD ALERT: DEX-OS v5.2 SECURE TELEMETRY LINK • TAP ⚡ DEX TO SHARE STATS");
        alertTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        alertTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        alertTv.setTextColor(0xFFFFD036);
        alertTv.setSingleLine(true);
        alertStrip.addView(alertTv);
        content.addView(alertStrip);

        // 5. Collapsible Quick-Reply Command Tray
        quickTray = new LinearLayout(this);
        quickTray.setOrientation(LinearLayout.VERTICAL);
        quickTray.setPadding(dp(10), dp(6), dp(10), dp(4));
        quickTray.setBackgroundColor(0xEE0B121C);
        quickTray.setVisibility(View.GONE);

        String[][] quickRows = {
            { "I choose you!", "Let's battle!" },
            { "On my way!", "Sending telemetry now!" }
        };
        for (String[] rowPhrases : quickRows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(3), 0, dp(3));
            for (final String phrase : rowPhrases) {
                TextView qb = new TextView(this);
                qb.setText("▸ " + phrase);
                qb.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                qb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                qb.setTextColor(0xFF38D9F5);
                qb.setPadding(dp(12), dp(9), dp(12), dp(9));
                qb.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
                qb.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        quickTray.setVisibility(View.GONE);
                        sendText(phrase);
                    }
                });
                LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                qLp.setMargins(dp(4), 0, dp(4), 0);
                row.addView(qb, qLp);
            }
            quickTray.addView(row);
        }
        content.addView(quickTray);

        // 6. Modern DEX-OS Tactical Composer ("Transmit message..." + Glossy Poké Ball Send)
        LinearLayout composer = new LinearLayout(this);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(10), dp(8), dp(10), dp(10));
        composer.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_BOTTOM_NAV, d));

        inputBox = new EditText(this);
        inputBox.setHint("Transmit message...");
        inputBox.setHintTextColor(0xFF7B94AD);
        inputBox.setTextColor(0xFFFFFFFF);
        inputBox.setTypeface(Typeface.SANS_SERIF);
        inputBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        inputBox.setMaxLines(4);
        inputBox.setPadding(dp(14), dp(11), dp(14), dp(11));
        inputBox.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_SEARCH_BAR, d));

        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inLp.rightMargin = dp(8);
        composer.addView(inputBox, inLp);

        CircularAvatarView sendBall = new CircularAvatarView(this);
        sendBall.setAvatar(R.drawable.ic_fr_messages, 0xFF38D9F5, false, 0);
        sendBall.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String txt = inputBox.getText().toString().trim();
                if (!TextUtils.isEmpty(txt)) {
                    inputBox.setText("");
                    sendText(txt);
                }
            }
        });
        composer.addView(sendBall, new LinearLayout.LayoutParams(dp(44), dp(44)));

        content.addView(composer);
        outer.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(outer);
    }

    private TextView makeHeaderIconBtn(String text, float d) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTextColor(0xFFFFFFFF);
        tv.setPadding(dp(9), dp(7), dp(9), dp(7));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, 0xFF192C3E));
        return tv;
    }

    private void sendHoloStatCard() {
        List<ContactsRepository.PartyMon> party = ContactsRepository.getParty();
        ContactsRepository.PartyMon m = party.get(holoIndex % party.size());
        holoIndex++;

        if (demoMode || address.startsWith("KANTO_")) {
            SmsRepository.MessageItem cardMsg = new SmsRepository.MessageItem();
            cardMsg.id = System.currentTimeMillis();
            cardMsg.address = address;
            cardMsg.body = HOLO_PREFIX + "|" + m.name + "|" + m.dexNo + "|" + m.type1 + "|" + m.hpPercent + "|" + m.atk + "|" + m.def + "|" + m.spd + "|" + m.avatarResId;
            cardMsg.timestamp = System.currentTimeMillis();
            cardMsg.outgoing = false;
            messages.add(cardMsg);
            adapter.notifyDataSetChanged();
            msgListView.setSelection(messages.size() - 1);
        } else {
            sendText("[DEX-OS] " + m.name + " " + m.dexNo + " (" + m.type1 + ") • Lv." + m.level + " • HP:" + m.hpPercent + "% ATK:" + m.atk + " DEF:" + m.def + " SPD:" + m.spd);
        }
    }

    private void reloadMessages(boolean playChimeIfGrew) {
        int prevCount = messages.size();
        messages.clear();
        messages.addAll(SmsRepository.loadMessages(this, address, demoMode));
        if (playChimeIfGrew && messages.size() > prevCount) {
            messages.get(messages.size() - 1).animateNew = true;
            GbaSoundEngine.playReceiveChime(this);
        }
        adapter.notifyDataSetChanged();
        if (!messages.isEmpty()) msgListView.setSelection(messages.size() - 1);
    }

    private void sendText(final String body) {
        try {
            SmsRepository.MessageItem sent = SmsRepository.sendMessage(this, address, body, demoMode);
            GbaSoundEngine.playSendChime(this);
            messages.add(sent);
            adapter.notifyDataSetChanged();
            msgListView.setSelection(messages.size() - 1);

            if (demoMode || address.startsWith("KANTO_")) {
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        SmsRepository.MessageItem reply = SmsRepository.generateDemoReply(address, body);
                        GbaSoundEngine.playReceiveChime(ChatActivity.this);
                        messages.add(reply);
                        adapter.notifyDataSetChanged();
                        msgListView.setSelection(messages.size() - 1);
                    }
                }, 1000L);
            }
        } catch (SecurityException se) {
            Toast.makeText(this, "Grant SEND_SMS permission in Inbox to send real SMS.", Toast.LENGTH_LONG).show();
        } catch (Throwable e) {
            Toast.makeText(this, "Transmission failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void runTypewriter(final TextView tv, final String fullText) {
        int speed = GbaPrefs.getTextSpeed(this);
        if (speed == GbaPrefs.SPEED_INSTANT || fullText == null || fullText.length() < 2) {
            tv.setText(fullText == null ? "" : fullText);
            return;
        }
        final long delayMs = (speed == GbaPrefs.SPEED_FAST) ? 14L : 28L;
        final int[] idx = { 0 };
        tv.setText("");
        Runnable step = new Runnable() {
            @Override public void run() {
                idx[0] += (speed == GbaPrefs.SPEED_FAST ? 3 : 1);
                if (idx[0] >= fullText.length()) {
                    tv.setText(fullText);
                } else {
                    tv.setText(fullText.substring(0, idx[0]));
                    if (idx[0] % 5 == 0) GbaSoundEngine.playTextTick(ChatActivity.this);
                    handler.postDelayed(this, delayMs);
                }
            }
        };
        handler.post(step);
    }

    private final class MessageAdapter extends BaseAdapter {
        @Override public int getCount() { return messages.size(); }
        @Override public Object getItem(int position) { return messages.get(position); }
        @Override public long getItemId(int position) { return messages.get(position).id; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            float d = getResources().getDisplayMetrics().density;
            SmsRepository.MessageItem m = messages.get(position);

            if (m.body != null && m.body.startsWith(HOLO_PREFIX)) {
                return buildHoloStatCardView(m.body, d);
            }

            LinearLayout row = new LinearLayout(ChatActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(m.outgoing ? Gravity.END : Gravity.START);
            row.setPadding(m.outgoing ? dp(44) : dp(2), dp(2), m.outgoing ? dp(2) : dp(34), dp(2));

            // Mini circular avatar next to incoming message (exact match to 02 | DEX CHAT!)
            if (!m.outgoing) {
                CircularAvatarView miniAv = new CircularAvatarView(ChatActivity.this);
                miniAv.setAvatar(avatarResId, 0xFF38D9F5, false, 0);
                LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(30), dp(30));
                mLp.rightMargin = dp(8);
                mLp.topMargin = dp(4);
                row.addView(miniAv, mLp);
            }

            LinearLayout bubble = new LinearLayout(ChatActivity.this);
            bubble.setOrientation(LinearLayout.VERTICAL);
            bubble.setPadding(dp(13), dp(9), dp(13), dp(9));
            bubble.setBackground(new DexUiDrawable(
                m.outgoing ? DexUiDrawable.TYPE_OUTGOING_BUBBLE : DexUiDrawable.TYPE_INCOMING_BUBBLE,
                d
            ));

            TextView speaker = new TextView(ChatActivity.this);
            speaker.setText((m.outgoing ? "TRAINER • SENT" : contactName.toUpperCase(Locale.US)) + "  •  " + SmsRepository.formatTime(m.timestamp));
            speaker.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            speaker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            speaker.setTextColor(m.outgoing ? 0xFF38D9F5 : 0xFFFFD036);
            bubble.addView(speaker);

            TextView bodyTv = new TextView(ChatActivity.this);
            bodyTv.setTypeface(Typeface.SANS_SERIF);
            bodyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            bodyTv.setLineSpacing(dp(2.5f), 1f);
            bodyTv.setTextColor(0xFFF2F8FC);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.topMargin = dp(3);
            bubble.addView(bodyTv, bLp);

            if (m.animateNew) {
                m.animateNew = false;
                runTypewriter(bodyTv, m.body);
            } else {
                bodyTv.setText(m.body == null ? "" : m.body);
            }

            row.addView(bubble, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return row;
        }

        private View buildHoloStatCardView(String encoded, float d) {
            String[] p = encoded.split("\\|");
            String name = p.length > 1 ? p[1] : "CHARIZARD";
            String dex  = p.length > 2 ? p[2] : "#0006";
            String type = p.length > 3 ? p[3] : "FIRE • FLYING";
            int hp   = parseIntSafe(p, 4, 100);
            int atk  = parseIntSafe(p, 5, 84);
            int def  = parseIntSafe(p, 6, 78);
            int spd  = parseIntSafe(p, 7, 100);
            int iconRes = parseIntSafe(p, 8, R.drawable.ic_fr_youtube);

            LinearLayout card = new LinearLayout(ChatActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));

            LinearLayout topRow = new LinearLayout(ChatActivity.this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView hdr = new TextView(ChatActivity.this);
            hdr.setText(name + " " + dex);
            hdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            hdr.setTextColor(0xFF38D9F5);
            topRow.addView(hdr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView badge = new TextView(ChatActivity.this);
            badge.setText(type);
            badge.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            badge.setTextColor(0xFFFFFFFF);
            badge.setPadding(dp(7), dp(3), dp(7), dp(3));
            badge.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, 0xFFD92B2B));
            topRow.addView(badge);
            card.addView(topRow);

            LinearLayout mid = new LinearLayout(ChatActivity.this);
            mid.setOrientation(LinearLayout.HORIZONTAL);
            mid.setGravity(Gravity.CENTER_VERTICAL);
            mid.setPadding(0, dp(10), 0, dp(6));

            ImageView sprite = new ImageView(ChatActivity.this);
            sprite.setImageResource(iconRes);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(74), dp(74));
            sLp.rightMargin = dp(12);
            mid.addView(sprite, sLp);

            LinearLayout statCol = new LinearLayout(ChatActivity.this);
            statCol.setOrientation(LinearLayout.VERTICAL);
            addStatBarRow(statCol, "HP", hp, 100, 0xFF2AE888);
            addStatBarRow(statCol, "ATK", atk, 120, 0xFF38D9F5);
            addStatBarRow(statCol, "DEF", def, 120, 0xFF38D9F5);
            addStatBarRow(statCol, "SPD", spd, 120, 0xFFFFD036);
            mid.addView(statCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(mid);

            TextView foot = new TextView(ChatActivity.this);
            foot.setText("◎ LIVE BIO-TELEMETRY VERIFIED  •  DEX-OS v5.2");
            foot.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            foot.setTextColor(0xFF7B94AD);
            card.addView(foot);

            return card;
        }

        private void addStatBarRow(LinearLayout parent, String label, int val, int max, int color) {
            LinearLayout row = new LinearLayout(ChatActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(2), 0, dp(2));

            TextView l = new TextView(ChatActivity.this);
            l.setText(label);
            l.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            l.setTextColor(0xFF9EB5CA);
            row.addView(l, new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout bar = new LinearLayout(ChatActivity.this);
            bar.setBackgroundColor(0xFF1A2B3D);
            float frac = Math.max(0.08f, Math.min(1f, val / (float) max));
            View fill = new View(ChatActivity.this);
            fill.setBackgroundColor(color);
            bar.addView(fill, new LinearLayout.LayoutParams(0, dp(5), frac));
            if (frac < 1f) bar.addView(new View(ChatActivity.this), new LinearLayout.LayoutParams(0, dp(5), 1f - frac));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(5), 1f);
            bLp.rightMargin = dp(8);
            row.addView(bar, bLp);

            TextView v = new TextView(ChatActivity.this);
            v.setText(String.valueOf(val));
            v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            v.setTextColor(0xFFFFFFFF);
            row.addView(v, new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));

            parent.addView(row);
        }

        private int parseIntSafe(String[] arr, int idx, int defVal) {
            try { return arr.length > idx ? Integer.parseInt(arr[idx]) : defVal; }
            catch (Throwable ignored) { return defVal; }
        }
    }
}
