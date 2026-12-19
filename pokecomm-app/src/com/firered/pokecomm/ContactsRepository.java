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
 * Loads real Samsung Galaxy S24 Ultra phonebook contacts (with real default contact photos
 * PHOTO_URI / PHOTO_THUMBNAIL_URI and Starred status, falling back strictly to Pokémon Trainer
 * portraits when a contact has no photo) + Kanto Gen 1 Trainer Directory & Party Roster.
 */
public final class ContactsRepository {

    public static final class ContactEntry {
        public String name;
        public String number;
        public String photoUri;
        public boolean isStarred;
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
        return loadContactsInternal(ctx, includePhonebook, true, query);
    }

    public static List<ContactEntry> loadPhonebookOnly(Context ctx) {
        return loadContactsInternal(ctx, true, false, "");
    }

    private static List<ContactEntry> loadContactsInternal(Context ctx, boolean includePhonebook, boolean appendKantoDemo, String query) {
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
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                        ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                        ContactsContract.CommonDataKinds.Phone.STARRED
                    },
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
                );
                if (c != null) {
                    int count = 0;
                    while (c.moveToNext() && count < 800) {
                        String name = c.getString(0);
                        String num = c.getString(1);
                        String photoFull = c.getString(2);
                        String photoThumb = c.getString(3);
                        int starred = c.getInt(4);
                        if (TextUtils.isEmpty(name) || TextUtils.isEmpty(num)) continue;
                        String norm = SmsRepository.normalizeAddress(num);
                        if (TextUtils.isEmpty(norm)) continue;

                        ContactEntry existing = dedup.get(norm);
                        String chosenPhoto = !TextUtils.isEmpty(photoThumb) ? photoThumb : photoFull;
                        if (existing != null) {
                            // Keep photo if one entry had a photo and previous didn't
                            if (TextUtils.isEmpty(existing.photoUri) && !TextUtils.isEmpty(chosenPhoto)) {
                                existing.photoUri = chosenPhoto;
                            }
                            if (starred == 1) existing.isStarred = true;
                            continue;
                        }
                        count++;
                        ContactEntry e = new ContactEntry();
                        e.name = name;
                        e.number = num;
                        e.photoUri = chosenPhoto;
                        e.isStarred = (starred == 1);
                        e.tag = e.isStarred ? "★ FAVORITE" : "S24 CONTACT";
                        e.tagColor = e.isStarred ? 0xFFD98A00 : 0xFF1D63B8;
                        e.avatarResId = SmsRepository.pickAvatarForAddress(norm);
                        e.ringColor = e.isStarred ? 0xFFFFD036 : 0xFF38D9F5;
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

        if (appendKantoDemo) {
            all.add(makeKanto("TRAINER RED", "KANTO_RED", "ELITE CLASS IV", 0xFFE63946, R.drawable.av_red, 0xFFE63946));
            all.add(makeKanto("PROF. OAK", "KANTO_OAK", "PALLET LAB", 0xFF2AE888, R.drawable.av_oak, 0xFF2AE888));
            all.add(makeKanto("MISTY", "KANTO_MISTY", "CERULEAN GYM", 0xFF38D9F5, R.drawable.av_misty, 0xFF38D9F5));
            all.add(makeKanto("RIVAL BLUE", "KANTO_BLUE", "VIRIDIAN GYM", 0xFF8C52FF, R.drawable.av_blue, 0xFFB84AE0));
            all.add(makeKanto("PIKACHU", "KANTO_PIKACHU", "ELECTRIC • READY", 0xFFE5B100, R.drawable.ic_fr_messenger, 0xFFFFD022));
        }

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
        e.photoUri = null;
        e.isStarred = false;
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
