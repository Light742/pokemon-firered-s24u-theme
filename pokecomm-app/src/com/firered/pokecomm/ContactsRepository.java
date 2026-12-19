package com.firered.pokecomm;

import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads real Samsung Galaxy S24 Ultra phonebook contacts + Kanto Gen 1 Trainer Directory
 * and Party Roster for the DEX-OS v5.2 Contacts & Party tabs.
 */
public final class ContactsRepository {

    public static final class ContactEntry {
        public String name;
        public String number;
        public String tag;
        public int tagColor;
        public int avatarResId;
        public int ringColor;
        public boolean isKantoDemo;
        public String region;
    }

    public static final class PartyMon {
        public String name;
        public String dexNo;
        public int level;
        public int hpPercent;
        public String type1;
        public int type1Color;
        public String type2;
        public int type2Color;
        public int avatarResId;
        public int atk;
        public int def;
        public int spd;
    }

    private static List<PartyMon> partyCache;

    public static List<ContactEntry> loadContacts(Context ctx, boolean includePhonebook, String query) {
        List<ContactEntry> all = new ArrayList<>();
        String q = (query == null) ? "" : query.trim().toLowerCase(Locale.US);

        if (includePhonebook && SmsRepository.hasReadContactsPermission(ctx)) {
            Map<String, ContactEntry> dedup = new LinkedHashMap<>();
            Cursor c = null;
            try {
                c = ctx.getContentResolver().query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[] {
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    },
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
                );
                if (c != null) {
                    int count = 0;
                    while (c.moveToNext() && count < 400) {
                        String name = c.getString(0);
                        String num = c.getString(1);
                        if (TextUtils.isEmpty(name) || TextUtils.isEmpty(num)) continue;
                        String norm = SmsRepository.normalizeAddress(num);
                        if (dedup.containsKey(norm)) continue;
                        count++;
                        ContactEntry e = new ContactEntry();
                        e.name = name;
                        e.number = num;
                        e.tag = "S24 CONTACT";
                        e.tagColor = 0xFF1D63B8;
                        e.avatarResId = SmsRepository.pickAvatarForAddress(norm);
                        e.ringColor = 0xFF38D9F5;
                        e.isKantoDemo = false;
                        e.region = "GALAXY PHONEBOOK";
                        dedup.put(norm, e);
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.close();
            }
            all.addAll(dedup.values());
        }

        // Append Modern HD Kanto Trainers so Contacts tab is always rich and alive
        all.add(makeKanto("TRAINER RED", "KANTO_RED", "ELITE CLASS IV", 0xFFE63946, R.drawable.av_red, 0xFFE63946));
        all.add(makeKanto("PROF. OAK", "KANTO_OAK", "PALLET LAB", 0xFF2AE888, R.drawable.av_oak, 0xFF2AE888));
        all.add(makeKanto("MISTY", "KANTO_MISTY", "CERULEAN GYM", 0xFF38D9F5, R.drawable.av_misty, 0xFF38D9F5));
        all.add(makeKanto("RIVAL BLUE", "KANTO_BLUE", "VIRIDIAN GYM", 0xFF8C52FF, R.drawable.av_blue, 0xFFB84AE0));
        all.add(makeKanto("PIKACHU", "KANTO_PIKACHU", "ELECTRIC • READY", 0xFFE5B100, R.drawable.ic_fr_messenger, 0xFFFFD022));

        if (TextUtils.isEmpty(q)) return all;
        List<ContactEntry> filtered = new ArrayList<>();
        for (ContactEntry e : all) {
            if ((e.name != null && e.name.toLowerCase(Locale.US).contains(q))
                || (e.number != null && e.number.toLowerCase(Locale.US).contains(q))
                || (e.tag != null && e.tag.toLowerCase(Locale.US).contains(q))) {
                filtered.add(e);
            }
        }
        return filtered;
    }

    private static ContactEntry makeKanto(String name, String addr, String tag, int tagColor, int avatar, int ring) {
        ContactEntry e = new ContactEntry();
        e.name = name;
        e.number = addr;
        e.tag = tag;
        e.tagColor = tagColor;
        e.avatarResId = avatar;
        e.ringColor = ring;
        e.isKantoDemo = true;
        e.region = "KANTO REGION • DEX LINK";
        return e;
    }

    public static synchronized List<PartyMon> getParty() {
        if (partyCache == null) {
            partyCache = new ArrayList<>();
            partyCache.add(mon("CHARIZARD", "#0006", 62, 100, "FIRE", 0xFFD92B2B, "FLYING", 0xFF5A7AD8, R.drawable.ic_fr_youtube, 84, 78, 100));
            partyCache.add(mon("PIKACHU", "#0025", 55, 92, "ELECTRIC", 0xFFD8A000, null, 0, R.drawable.ic_fr_messenger, 55, 40, 90));
            partyCache.add(mon("SQUIRTLE", "#0007", 48, 86, "WATER", 0xFF2274D8, null, 0, R.drawable.ic_fr_facebook, 48, 65, 43));
            partyCache.add(mon("ALAKAZAM", "#0065", 60, 100, "PSYCHIC", 0xFFD83B78, null, 0, R.drawable.ic_fr_chatgpt, 50, 45, 120));
            partyCache.add(mon("MEW", "#0151", 70, 100, "PSYCHIC", 0xFFB84AE0, null, 0, R.drawable.ic_fr_gemini, 100, 100, 100));
            partyCache.add(mon("MEOWTH", "#0052", 45, 78, "NORMAL", 0xFF8C7A5B, "PAY DAY", 0xFFE09F00, R.drawable.ic_fr_gcash, 45, 35, 90));
        }
        return partyCache;
    }

    public static synchronized void healAllParty() {
        for (PartyMon m : getParty()) {
            m.hpPercent = 100;
        }
    }

    private static PartyMon mon(String name, String dex, int lv, int hp, String t1, int c1, String t2, int c2, int av, int atk, int def, int spd) {
        PartyMon m = new PartyMon();
        m.name = name;
        m.dexNo = dex;
        m.level = lv;
        m.hpPercent = hp;
        m.type1 = t1;
        m.type1Color = c1;
        m.type2 = t2;
        m.type2Color = c2;
        m.avatarResId = av;
        m.atk = atk;
        m.def = def;
        m.spd = spd;
        return m;
    }
}
