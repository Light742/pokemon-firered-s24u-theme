package com.firered.pokecomm;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Manages the Quick Contacts strip at the top of DEX INBOX and DEX CHAT:
 *  - Auto-populates strictly with REAL PERSON saved contacts (excluding banks, digital banks,
 *    e-wallets, telecoms, SIM hotlines, shortcodes, and alphanumeric bots).
 *  - Uses real contact default photos whenever present, falling back to Pokémon Trainers only when absent.
 *  - Provides full in-app editing: Add Person, Reorder (Move First), Replace, Remove, and Auto-Fill Reset.
 */
public final class QuickContactsManager {

    public static final int MAX_QUICK_CONTACTS = 10;

    public static final class QuickItem {
        public String address;
        public String displayName;
        public String photoUri;
        public int avatarResId;
        public String statusLabel;
    }

    // Whole-word corporate / bank / digital bank / telecom / bot tokens
    private static final Set<String> BLOCKED_WORDS = new HashSet<String>(Arrays.asList(
        "bdo", "bpi", "pnb", "rcbc", "aub", "cimb", "ntc", "tm", "tnt", "pldt", "dito", "gomo",
        "otp", "gcash", "paymaya", "gotyme", "seabank", "maribank", "tonik", "unionbank",
        "metrobank", "landbank", "chinabank", "eastwest", "psbank", "maybank", "citibank", "hsbc",
        "pbcom", "unobank", "ownbank", "netbank", "komo", "diskartech", "shopeepay", "grabpay",
        "palawanpay", "paypal", "binance", "billease", "atome", "juanhand", "glife", "gsave",
        "gcredit", "ggives", "gloan", "autoload", "voicemail", "hotline", "helpline", "helpdesk",
        "noreply", "donotreply", "skycable", "cignal", "converge", "meralco", "maynilad",
        "shopee", "lazada", "foodpanda"
    ));

    // Exact full-name or multi-word system/commercial phrases
    private static final String[] BLOCKED_PHRASES = new String[] {
        "globe telecom", "globe one", "globe rewards", "globe at home",
        "smart communications", "smart bro", "sun cellular", "talk n text", "touch mobile",
        "maya bank", "security bank", "robinsons bank", "union bank", "land bank", "china bank",
        "asia united", "standard chartered", "home credit", "uno digital", "coins.ph",
        "customer care", "customer service", "customer support", "check balance", "balance inquiry",
        "sim toolkit", "sim care", "directory assistance", "voice mail", "no reply", "no-reply",
        "do not reply", "credit card", "bank alert", "verification code", "system alert",
        "manila water", "emergency"
    };

    private static final Set<String> BLOCKED_EXACT_NAMES = new HashSet<String>(Arrays.asList(
        "globe", "smart", "maya", "grab", "tiktok", "google", "apple", "facebook", "meta",
        "messenger", "whatsapp", "viber", "telegram", "netflix", "spotify", "steam", "discord",
        "alert", "advisory", "promo", "rewards", "support", "official", "info", "verify", "bank",
        "telecom", "operator", "balance", "load", "inquiry"
    ));

    /**
     * Returns true ONLY if (name, number) represents a real person contact and NOT a bank,
     * digital bank, e-wallet, telecom, SIM service entry, shortcode, or alphanumeric sender ID.
     */
    public static boolean isRealPersonContact(String name, String number, boolean requireNamedPerson) {
        if (TextUtils.isEmpty(number)) return false;
        String trimmedNum = number.trim();
        if (trimmedNum.startsWith("KANTO_")) return false;
        if (trimmedNum.startsWith("*") || trimmedNum.startsWith("#")) return false;

        // Reject alphanumeric sender IDs (e.g., "GLOBE", "GCash", "BPI", "Maya")
        String stripped = trimmedNum.replaceAll("[\\s\\-().+]", "");
        for (int i = 0; i < stripped.length(); i++) {
            if (Character.isLetter(stripped.charAt(i))) {
                return false;
            }
        }

        // Personal phone numbers have 7..15 digits (rejects 4-6 digit shortcodes like 8080, 2882, 4438)
        String digits = stripped.replaceAll("[^0-9]", "");
        if (digits.length() < 7 || digits.length() > 15) return false;
        if (digits.startsWith("1800") || digits.startsWith("0800")) return false;

        if (TextUtils.isEmpty(name)) return !requireNamedPerson;
        String cleanName = name.trim();
        String lowName = cleanName.toLowerCase(Locale.US);

        // Must contain at least one letter when requireNamedPerson is true
        boolean hasLetter = false;
        for (int i = 0; i < cleanName.length(); i++) {
            if (Character.isLetter(cleanName.charAt(i))) {
                hasLetter = true;
                break;
            }
        }
        if (requireNamedPerson && !hasLetter) return false;
        if (requireNamedPerson && SmsRepository.normalizeAddress(cleanName).equals(SmsRepository.normalizeAddress(trimmedNum))) {
            return false;
        }

        if (BLOCKED_EXACT_NAMES.contains(lowName)) return false;
        for (String phrase : BLOCKED_PHRASES) {
            if (lowName.contains(phrase)) return false;
        }

        String[] tokens = lowName.split("[^a-z0-9]+");
        for (String tok : tokens) {
            if (!tok.isEmpty() && BLOCKED_WORDS.contains(tok)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Resolves the Quick Contacts list for either Demo mode or Real S24 SMS mode.
     */
    public static List<QuickItem> getQuickContacts(Context ctx, List<SmsRepository.ThreadItem> threads, boolean demoMode) {
        List<QuickItem> out = new ArrayList<>();
        if (demoMode) {
            List<SmsRepository.ThreadItem> src = threads != null ? threads : SmsRepository.loadThreads(ctx, true);
            String[] tags = { "active", "online", "gym", "rival", "partner" };
            for (int i = 0; i < Math.min(6, src.size()); i++) {
                SmsRepository.ThreadItem t = src.get(i);
                QuickItem qi = new QuickItem();
                qi.address = t.address;
                qi.displayName = t.displayName;
                qi.photoUri = null;
                qi.avatarResId = t.avatarResId;
                qi.statusLabel = tags[i % tags.length];
                out.add(qi);
            }
            return out;
        }

        Map<String, SmsRepository.ContactProfile> cache = new HashMap<>();

        if (GbaPrefs.isQuickContactsCustomized(ctx)) {
            List<QuickItem> saved = loadSavedQuickItems(ctx, cache);
            return saved;
        }

        return buildAutoRealPersonQuickContacts(ctx, threads, cache);
    }

    public static List<QuickItem> buildAutoRealPersonQuickContacts(
        Context ctx,
        List<SmsRepository.ThreadItem> threads,
        Map<String, SmsRepository.ContactProfile> cache
    ) {
        Map<String, QuickItem> picked = new LinkedHashMap<>();

        // 1. First priority: real saved person contacts you actually text recently
        List<SmsRepository.ThreadItem> srcThreads = threads != null ? threads : SmsRepository.loadThreads(ctx, false);
        for (SmsRepository.ThreadItem t : srcThreads) {
            if (picked.size() >= 8) break;
            if (!t.isSavedContact) continue;
            if (!isRealPersonContact(t.displayName, t.address, true)) continue;
            String norm = SmsRepository.normalizeAddress(t.address);
            if (picked.containsKey(norm)) continue;

            QuickItem qi = new QuickItem();
            qi.address = t.address;
            qi.displayName = t.displayName;
            qi.photoUri = t.photoUri;
            qi.avatarResId = SmsRepository.pickAvatarForAddress(norm);
            qi.statusLabel = t.isStarred ? "favorite" : "recent";
            picked.put(norm, qi);
        }

        // 2. Second priority: Starred / Favorite real-person contacts from S24 phonebook
        if (picked.size() < 8 && SmsRepository.hasReadContactsPermission(ctx)) {
            List<ContactsRepository.ContactEntry> phonebook = ContactsRepository.loadPhonebookOnly(ctx);
            for (ContactsRepository.ContactEntry ce : phonebook) {
                if (picked.size() >= 8) break;
                if (!ce.isStarred) continue;
                if (!isRealPersonContact(ce.name, ce.number, true)) continue;
                String norm = SmsRepository.normalizeAddress(ce.number);
                if (picked.containsKey(norm)) continue;

                QuickItem qi = new QuickItem();
                qi.address = ce.number;
                qi.displayName = ce.name;
                qi.photoUri = ce.photoUri;
                qi.avatarResId = SmsRepository.pickAvatarForAddress(norm);
                qi.statusLabel = "favorite";
                picked.put(norm, qi);
            }

            // 3. Third priority: Alphabetical real-person contacts from S24 phonebook
            for (ContactsRepository.ContactEntry ce : phonebook) {
                if (picked.size() >= 8) break;
                if (!isRealPersonContact(ce.name, ce.number, true)) continue;
                String norm = SmsRepository.normalizeAddress(ce.number);
                if (picked.containsKey(norm)) continue;

                QuickItem qi = new QuickItem();
                qi.address = ce.number;
                qi.displayName = ce.name;
                qi.photoUri = ce.photoUri;
                qi.avatarResId = SmsRepository.pickAvatarForAddress(norm);
                qi.statusLabel = "contact";
                picked.put(norm, qi);
            }
        }

        return new ArrayList<>(picked.values());
    }

    private static List<QuickItem> loadSavedQuickItems(Context ctx, Map<String, SmsRepository.ContactProfile> cache) {
        List<QuickItem> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(GbaPrefs.getQuickContactsJson(ctx));
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String addr = o.optString("addr", "");
                String savedName = o.optString("name", "");
                if (TextUtils.isEmpty(addr)) continue;
                String norm = SmsRepository.normalizeAddress(addr);
                if (seen.contains(norm)) continue;
                seen.add(norm);

                SmsRepository.ContactProfile cp = SmsRepository.resolveContactProfile(ctx, addr, cache);
                QuickItem qi = new QuickItem();
                qi.address = addr;
                qi.displayName = cp.isSavedContact ? cp.displayName : (!TextUtils.isEmpty(savedName) ? savedName : addr);
                qi.photoUri = cp.photoUri;
                qi.avatarResId = SmsRepository.pickAvatarForAddress(norm);
                qi.statusLabel = cp.isStarred ? "favorite" : "pinned";
                out.add(qi);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static void persistQuickItems(Context ctx, List<QuickItem> items, boolean customized) {
        try {
            JSONArray arr = new JSONArray();
            if (items != null) {
                for (int i = 0; i < Math.min(MAX_QUICK_CONTACTS, items.size()); i++) {
                    QuickItem qi = items.get(i);
                    JSONObject o = new JSONObject();
                    o.put("addr", qi.address == null ? "" : qi.address);
                    o.put("name", qi.displayName == null ? "" : qi.displayName);
                    arr.put(o);
                }
            }
            GbaPrefs.saveQuickContactsJson(ctx, arr.toString(), customized);
        } catch (Throwable ignored) {
        }
    }

    // ==================== INTERACTIVE QUICK CONTACTS EDITOR DIALOGS ====================

    private static int dp(Context ctx, float v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public static void showQuickItemOptionsDialog(
        final Activity activity,
        final QuickItem target,
        final List<SmsRepository.ThreadItem> currentThreads,
        final Runnable onOpenChat,
        final Runnable onChanged
    ) {
        String[] actions = new String[] {
            "💬 Open Chat with " + target.displayName,
            "★ Move to First Position",
            "⇄ Replace with Another Person",
            "✕ Remove from Quick Contacts",
            "✎ Manage All Quick Contacts..."
        };
        new AlertDialog.Builder(activity)
            .setTitle(target.displayName)
            .setItems(actions, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    List<QuickItem> list = new ArrayList<>(getQuickContacts(activity, currentThreads, false));
                    int idx = indexOfNorm(list, target.address);
                    if (which == 0) {
                        if (onOpenChat != null) onOpenChat.run();
                    } else if (which == 1) {
                        if (idx > 0) {
                            QuickItem moved = list.remove(idx);
                            list.add(0, moved);
                            persistQuickItems(activity, list, true);
                            if (onChanged != null) onChanged.run();
                        }
                    } else if (which == 2) {
                        final int replaceIdx = idx;
                        showRealPersonPickerDialog(activity, new PersonPickCallback() {
                            @Override
                            public void onPersonPicked(ContactsRepository.ContactEntry ce) {
                                List<QuickItem> cur = new ArrayList<>(getQuickContacts(activity, currentThreads, false));
                                int existing = indexOfNorm(cur, ce.number);
                                if (existing >= 0 && existing != replaceIdx) cur.remove(existing);
                                QuickItem qi = fromContactEntry(ce);
                                if (replaceIdx >= 0 && replaceIdx < cur.size()) {
                                    cur.set(replaceIdx, qi);
                                } else {
                                    cur.add(qi);
                                }
                                persistQuickItems(activity, cur, true);
                                if (onChanged != null) onChanged.run();
                            }
                        });
                    } else if (which == 3) {
                        if (idx >= 0) {
                            list.remove(idx);
                            persistQuickItems(activity, list, true);
                            if (onChanged != null) onChanged.run();
                        }
                    } else if (which == 4) {
                        showManageQuickContactsDialog(activity, currentThreads, onChanged);
                    }
                }
            })
            .show();
    }

    public static void showManageQuickContactsDialog(
        final Activity activity,
        final List<SmsRepository.ThreadItem> currentThreads,
        final Runnable onChanged
    ) {
        final float d = activity.getResources().getDisplayMetrics().density;
        final List<QuickItem> working = new ArrayList<>(getQuickContacts(activity, currentThreads, false));

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0E1724);
        root.setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 10));

        TextView title = new TextView(activity);
        title.setText("EDIT QUICK CONTACTS");
        title.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        title.setTextColor(0xFF38D9F5);
        root.addView(title);

        TextView sub = new TextView(activity);
        sub.setText("Real people only (banks, telecoms & shortcodes auto-filtered). Up to " + MAX_QUICK_CONTACTS + " contacts.");
        sub.setTypeface(Typeface.SANS_SERIF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        sub.setTextColor(0xFFA8C0D6);
        sub.setPadding(0, dp(activity, 3), 0, dp(activity, 10));
        root.addView(sub);

        ScrollView scroll = new ScrollView(activity);
        final LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 270)));

        final AlertDialog dlg = new AlertDialog.Builder(activity).setView(root).create();

        final Runnable[] rebuildRows = new Runnable[1];
        rebuildRows[0] = new Runnable() {
            @Override
            public void run() {
                listContainer.removeAllViews();
                if (working.isEmpty()) {
                    TextView empty = new TextView(activity);
                    empty.setText("No quick contacts pinned. Tap '＋ ADD PERSON' or '↻ AUTO-FILL' below.");
                    empty.setTextColor(0xFF9EB5CA);
                    empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                    empty.setPadding(dp(activity, 8), dp(activity, 18), dp(activity, 8), dp(activity, 18));
                    listContainer.addView(empty);
                    return;
                }

                for (int i = 0; i < working.size(); i++) {
                    final int idx = i;
                    final QuickItem item = working.get(i);

                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 8), dp(activity, 8));
                    row.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.bottomMargin = dp(activity, 6);

                    CircularAvatarView av = new CircularAvatarView(activity);
                    av.setContactAvatar(item.photoUri, item.avatarResId, 0xFF38D9F5, false, 0);
                    LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(dp(activity, 38), dp(activity, 38));
                    aLp.rightMargin = dp(activity, 10);
                    row.addView(av, aLp);

                    LinearLayout info = new LinearLayout(activity);
                    info.setOrientation(LinearLayout.VERTICAL);
                    TextView nm = new TextView(activity);
                    nm.setText(item.displayName);
                    nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                    nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                    nm.setTextColor(0xFFFFFFFF);
                    nm.setSingleLine(true);
                    TextView num = new TextView(activity);
                    num.setText(item.address);
                    num.setTypeface(Typeface.MONOSPACE);
                    num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
                    num.setTextColor(0xFF8CA5BE);
                    num.setSingleLine(true);
                    info.addView(nm);
                    info.addView(num);
                    row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    if (idx > 0) {
                        TextView upBtn = makeSmallBtn(activity, "▲", 0xFF193245, 0xFF38D9F5, d);
                        upBtn.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                GbaSoundEngine.playCursorMove(activity);
                                QuickItem m = working.remove(idx);
                                working.add(idx - 1, m);
                                persistQuickItems(activity, working, true);
                                rebuildRows[0].run();
                                if (onChanged != null) onChanged.run();
                            }
                        });
                        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        uLp.rightMargin = dp(activity, 5);
                        row.addView(upBtn, uLp);
                    }

                    TextView delBtn = makeSmallBtn(activity, "✕", 0xFF3B1A22, 0xFFFF6B78, d);
                    delBtn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            GbaSoundEngine.playCursorMove(activity);
                            working.remove(idx);
                            persistQuickItems(activity, working, true);
                            rebuildRows[0].run();
                            if (onChanged != null) onChanged.run();
                        }
                    });
                    row.addView(delBtn);

                    listContainer.addView(row, rLp);
                }
            }
        };
        rebuildRows[0].run();

        LinearLayout btnBar = new LinearLayout(activity);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setPadding(0, dp(activity, 10), 0, 0);

        TextView addBtn = makeSmallBtn(activity, "＋ ADD PERSON", 0xFF38D9F5, 0xFF0A1019, d);
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (working.size() >= MAX_QUICK_CONTACTS) {
                    Toast.makeText(activity, "Maximum " + MAX_QUICK_CONTACTS + " quick contacts reached.", Toast.LENGTH_SHORT).show();
                    return;
                }
                GbaSoundEngine.playMenuSelect(activity);
                showRealPersonPickerDialog(activity, new PersonPickCallback() {
                    @Override
                    public void onPersonPicked(ContactsRepository.ContactEntry ce) {
                        if (indexOfNorm(working, ce.number) >= 0) {
                            Toast.makeText(activity, ce.name + " is already in Quick Contacts.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        working.add(fromContactEntry(ce));
                        persistQuickItems(activity, working, true);
                        rebuildRows[0].run();
                        if (onChanged != null) onChanged.run();
                    }
                });
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f);
        b1.rightMargin = dp(activity, 6);
        btnBar.addView(addBtn, b1);

        TextView autoBtn = makeSmallBtn(activity, "↻ AUTO-FILL", 0xFF193245, 0xFFFFD036, d);
        autoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playSendChime(activity);
                GbaPrefs.saveQuickContactsJson(activity, "[]", false);
                working.clear();
                working.addAll(buildAutoRealPersonQuickContacts(activity, currentThreads, new HashMap<String, SmsRepository.ContactProfile>()));
                rebuildRows[0].run();
                if (onChanged != null) onChanged.run();
                Toast.makeText(activity, "Auto-filled with real contacts!", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.95f);
        b2.rightMargin = dp(activity, 6);
        btnBar.addView(autoBtn, b2);

        TextView doneBtn = makeSmallBtn(activity, "DONE", 0xFF2AE888, 0xFF0A1019, d);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        btnBar.addView(doneBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.7f));

        root.addView(btnBar);
        dlg.show();
    }

    public interface PersonPickCallback {
        void onPersonPicked(ContactsRepository.ContactEntry entry);
    }

    public static void showRealPersonPickerDialog(final Activity activity, final PersonPickCallback callback) {
        if (!SmsRepository.hasReadContactsPermission(activity)) {
            Toast.makeText(activity, "Please grant Contacts permission first to pick real contacts.", Toast.LENGTH_LONG).show();
            return;
        }

        final float d = activity.getResources().getDisplayMetrics().density;
        List<ContactsRepository.ContactEntry> rawAll = ContactsRepository.loadPhonebookOnly(activity);
        final List<ContactsRepository.ContactEntry> realPeople = new ArrayList<>();
        for (ContactsRepository.ContactEntry ce : rawAll) {
            if (isRealPersonContact(ce.name, ce.number, true)) {
                realPeople.add(ce);
            }
        }
        final List<ContactsRepository.ContactEntry> filtered = new ArrayList<>(realPeople);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0E1724);
        root.setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 10));

        TextView hdr = new TextView(activity);
        hdr.setText("SELECT REAL CONTACT (" + realPeople.size() + ")");
        hdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        hdr.setTextColor(0xFF38D9F5);
        root.addView(hdr);

        EditText search = new EditText(activity);
        search.setHint("🔍 Search person name or number...");
        search.setHintTextColor(0xFF7B94AD);
        search.setTextColor(0xFFFFFFFF);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        search.setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9));
        search.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_SEARCH_BAR, d));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(activity, 8);
        sLp.bottomMargin = dp(activity, 8);
        root.addView(search, sLp);

        ListView lv = new ListView(activity);
        lv.setDivider(null);
        lv.setDividerHeight(dp(activity, 6));
        lv.setBackgroundColor(Color.TRANSPARENT);

        final AlertDialog pickerDlg = new AlertDialog.Builder(activity)
            .setView(root)
            .setNegativeButton("CANCEL", null)
            .create();

        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public Object getItem(int position) { return filtered.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                ContactsRepository.ContactEntry c = filtered.get(position);
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8));
                row.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));

                CircularAvatarView av = new CircularAvatarView(activity);
                av.setContactAvatar(c.photoUri, c.avatarResId, c.ringColor, false, 0);
                LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(dp(activity, 38), dp(activity, 38));
                aLp.rightMargin = dp(activity, 10);
                row.addView(av, aLp);

                LinearLayout info = new LinearLayout(activity);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView nm = new TextView(activity);
                nm.setText((c.isStarred ? "★ " : "") + c.name);
                nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                nm.setTextColor(0xFFFFFFFF);
                nm.setSingleLine(true);

                TextView num = new TextView(activity);
                num.setText(c.number);
                num.setTypeface(Typeface.MONOSPACE);
                num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                num.setTextColor(0xFF8CA5BE);
                num.setSingleLine(true);

                info.addView(nm);
                info.addView(num);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                return row;
            }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                GbaSoundEngine.playSendChime(activity);
                ContactsRepository.ContactEntry picked = filtered.get(position);
                pickerDlg.dismiss();
                if (callback != null) callback.onPersonPicked(picked);
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s == null ? "" : s.toString().trim().toLowerCase(Locale.US);
                filtered.clear();
                for (ContactsRepository.ContactEntry ce : realPeople) {
                    if (q.isEmpty()
                        || (ce.name != null && ce.name.toLowerCase(Locale.US).contains(q))
                        || (ce.number != null && ce.number.toLowerCase(Locale.US).contains(q))) {
                        filtered.add(ce);
                    }
                }
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        root.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 310)));
        pickerDlg.show();
    }

    private static QuickItem fromContactEntry(ContactsRepository.ContactEntry ce) {
        QuickItem qi = new QuickItem();
        qi.address = ce.number;
        qi.displayName = ce.name;
        qi.photoUri = ce.photoUri;
        qi.avatarResId = SmsRepository.pickAvatarForAddress(ce.number);
        qi.statusLabel = ce.isStarred ? "favorite" : "pinned";
        return qi;
    }

    private static int indexOfNorm(List<QuickItem> list, String addr) {
        String norm = SmsRepository.normalizeAddress(addr);
        for (int i = 0; i < list.size(); i++) {
            if (norm.equals(SmsRepository.normalizeAddress(list.get(i).address))) {
                return i;
            }
        }
        return -1;
    }

    private static TextView makeSmallBtn(Context ctx, String text, int bg, int fg, float d) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setTextColor(fg);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, bg));
        return tv;
    }
}
