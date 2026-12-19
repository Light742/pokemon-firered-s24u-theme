package com.firered.pokecomm;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract;
import android.provider.Telephony;
import android.telephony.SmsManager;
import android.text.TextUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SmsRepository {

    public static final String ACTION_SMS_UPDATED = "com.firered.pokecomm.SMS_UPDATED";

    public static final class ThreadItem {
        public String address;
        public String displayName;
        public String snippet;
        public long timestamp;
        public int unreadCount;
        public int avatarResId;
        public String subtitle;
    }

    public static final class MessageItem {
        public long id;
        public String address;
        public String body;
        public long timestamp;
        public boolean outgoing;
        public boolean animateNew;
    }

    private static final Map<String, List<MessageItem>> DEMO_THREADS = new LinkedHashMap<>();
    private static final Map<String, ThreadItem> DEMO_META = new LinkedHashMap<>();
    private static long demoIdSeq = 1000L;
    private static boolean demoInitialized = false;

    public static boolean hasReadSmsPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasSendSmsPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasReadContactsPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isDefaultSmsApp(Context ctx) {
        String def = Telephony.Sms.getDefaultSmsPackage(ctx);
        return ctx.getPackageName().equals(def);
    }

    public static int pickAvatarForAddress(String address) {
        if ("KANTO_OAK".equals(address)) return R.drawable.av_oak;
        if ("KANTO_BLUE".equals(address)) return R.drawable.av_blue;
        if ("KANTO_MISTY".equals(address)) return R.drawable.av_misty;
        if ("KANTO_RED".equals(address)) return R.drawable.av_red;
        if ("KANTO_CHARMANDER".equals(address)) return R.drawable.ic_fr_battery;
        if ("KANTO_PIKACHU".equals(address)) return R.drawable.ic_fr_messenger;
        int[] pool = new int[] {
            R.drawable.av_red,
            R.drawable.av_oak,
            R.drawable.av_misty,
            R.drawable.av_blue,
            R.drawable.ic_fr_youtube,
            R.drawable.ic_fr_messenger,
            R.drawable.ic_fr_facebook,
            R.drawable.ic_fr_gemini
        };
        int hash = Math.abs((address == null ? "" : address).hashCode());
        return pool[hash % pool.length];
    }

    public static String formatTime(long ts) {
        if (ts <= 0) return "";
        long diff = System.currentTimeMillis() - ts;
        if (diff < 24L * 3600L * 1000L) {
            return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts));
        }
        return new SimpleDateFormat("MMM d", Locale.getDefault()).format(new Date(ts));
    }

    private static synchronized void ensureDemoData() {
        if (demoInitialized) return;
        demoInitialized = true;
        long now = System.currentTimeMillis();

        addDemoThread("KANTO_RED", "TRAINER RED", "MT. SILVER • ACTIVE", R.drawable.av_red, 1, new Object[][] {
            { false, "Just spotted an Alpha Charizard near Mt. Ember Ridge! Scanning telemetry now...", now - 1800000L },
            { false, "[HOLO_DEX_CARD]|CHARIZARD|#0006|FIRE • FLYING|100|84|78|100|" + R.drawable.ic_fr_youtube, now - 1740000L },
            { true,  "On my way from the lower ridge. Sending Pikachu stats for reinforcement!", now - 900000L },
            { false, "Watch out, dynamic weather alert active. Bring Water or Fire support!", now - 120000L }
        });

        addDemoThread("KANTO_OAK", "PROF. OAK", "PALLET LAB • ONLINE", R.drawable.av_oak, 1, new Object[][] {
            { false, "Any updates on the Kanto Field Radar scan in Sector 3-A?", now - 3600000L * 4 },
            { true,  "Telemetry synced to DEX-OS v5.2, Professor!", now - 3600000L * 2 },
            { false, "Splendid! Your Gen 1 Pokédex telemetry is looking sharper than ever.", now - 300000L }
        });

        addDemoThread("KANTO_MISTY", "MISTY", "CERULEAN GYM • EXPLORING", R.drawable.av_misty, 1, new Object[][] {
            { false, "Need a Water-type backup for Cerulean Cave! Bringing Squirtle?", now - 3600000L * 3 }
        });

        addDemoThread("KANTO_BLUE", "RIVAL BLUE", "VIRIDIAN GYM • BATTLING", R.drawable.av_blue, 0, new Object[][] {
            { false, "Indigo League briefing is ready. Meet me at Victory Road—smell ya later!", now - 3600000L * 6 },
            { true,  "My Kanto squad is at 100% HP. Bring it on!", now - 3600000L * 5 }
        });

        addDemoThread("KANTO_PIKACHU", "PIKACHU", "PARTY LINK • READY", R.drawable.ic_fr_messenger, 0, new Object[][] {
            { false, "Pika-Pi! ⚡ High-voltage signal locked on Route 1!", now - 7200000L }
        });
    }

    private static void addDemoThread(String addr, String name, String sub, int avatar, int unread, Object[][] msgs) {
        ThreadItem meta = new ThreadItem();
        meta.address = addr;
        meta.displayName = name;
        meta.subtitle = sub;
        meta.avatarResId = avatar;
        meta.unreadCount = unread;

        List<MessageItem> list = new ArrayList<>();
        for (Object[] row : msgs) {
            MessageItem m = new MessageItem();
            m.id = ++demoIdSeq;
            m.address = addr;
            m.outgoing = (Boolean) row[0];
            m.body = (String) row[1];
            m.timestamp = (Long) row[2];
            list.add(m);
            meta.snippet = m.body;
            meta.timestamp = m.timestamp;
        }
        DEMO_META.put(addr, meta);
        DEMO_THREADS.put(addr, list);
    }

    public static synchronized List<ThreadItem> loadThreads(Context ctx, boolean demoMode) {
        if (demoMode) {
            ensureDemoData();
            List<ThreadItem> out = new ArrayList<>(DEMO_META.values());
            Collections.sort(out, new Comparator<ThreadItem>() {
                @Override
                public int compare(ThreadItem a, ThreadItem b) {
                    return Long.compare(b.timestamp, a.timestamp);
                }
            });
            return out;
        }

        List<ThreadItem> result = new ArrayList<>();
        if (!hasReadSmsPermission(ctx)) return result;

        Map<String, ThreadItem> byAddress = new LinkedHashMap<>();
        Map<String, String> nameCache = new HashMap<>();
        ContentResolver cr = ctx.getContentResolver();

        Cursor c = null;
        try {
            c = cr.query(
                Telephony.Sms.CONTENT_URI,
                new String[] { Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.READ },
                null,
                null,
                Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                int scanned = 0;
                while (c.moveToNext() && scanned < 600) {
                    scanned++;
                    String addr = c.getString(0);
                    if (TextUtils.isEmpty(addr)) continue;
                    String norm = normalizeAddress(addr);
                    String body = c.getString(1);
                    long date = c.getLong(2);
                    int read = c.getInt(3);

                    ThreadItem existing = byAddress.get(norm);
                    if (existing == null) {
                        ThreadItem ti = new ThreadItem();
                        ti.address = addr;
                        ti.displayName = resolveContactName(ctx, addr, nameCache);
                        ti.subtitle = addr.equals(ti.displayName) ? "KANTO SMS" : addr;
                        ti.snippet = body == null ? "" : body;
                        ti.timestamp = date;
                        ti.unreadCount = (read == 0) ? 1 : 0;
                        ti.avatarResId = pickAvatarForAddress(norm);
                        byAddress.put(norm, ti);
                    } else if (read == 0) {
                        existing.unreadCount++;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        result.addAll(byAddress.values());
        return result;
    }

    public static synchronized List<MessageItem> loadMessages(Context ctx, String address, boolean demoMode) {
        if (demoMode || (address != null && address.startsWith("KANTO_"))) {
            ensureDemoData();
            ThreadItem meta = DEMO_META.get(address);
            if (meta != null) meta.unreadCount = 0;
            List<MessageItem> list = DEMO_THREADS.get(address);
            return list == null ? new ArrayList<MessageItem>() : new ArrayList<>(list);
        }

        List<MessageItem> list = new ArrayList<>();
        if (!hasReadSmsPermission(ctx) || TextUtils.isEmpty(address)) return list;

        String targetNorm = normalizeAddress(address);
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                Telephony.Sms.CONTENT_URI,
                new String[] { Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE },
                null,
                null,
                Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                int scanned = 0;
                while (c.moveToNext() && scanned < 800 && list.size() < 120) {
                    scanned++;
                    String rowAddr = c.getString(1);
                    if (TextUtils.isEmpty(rowAddr)) continue;
                    if (!targetNorm.equals(normalizeAddress(rowAddr))) continue;

                    MessageItem m = new MessageItem();
                    m.id = c.getLong(0);
                    m.address = rowAddr;
                    m.body = c.getString(2);
                    m.timestamp = c.getLong(3);
                    int type = c.getInt(4);
                    m.outgoing = (type == Telephony.Sms.MESSAGE_TYPE_SENT
                        || type == Telephony.Sms.MESSAGE_TYPE_OUTBOX
                        || type == Telephony.Sms.MESSAGE_TYPE_QUEUED);
                    list.add(m);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        Collections.reverse(list);
        return list;
    }

    public static synchronized MessageItem sendMessage(Context ctx, String address, String body, boolean demoMode) throws Exception {
        MessageItem m = new MessageItem();
        m.id = ++demoIdSeq;
        m.address = address;
        m.body = body;
        m.timestamp = System.currentTimeMillis();
        m.outgoing = true;
        m.animateNew = true;

        if (demoMode || (address != null && address.startsWith("KANTO_"))) {
            ensureDemoData();
            List<MessageItem> list = DEMO_THREADS.get(address);
            if (list == null) {
                list = new ArrayList<>();
                DEMO_THREADS.put(address, list);
                ThreadItem meta = new ThreadItem();
                meta.address = address;
                meta.displayName = address;
                meta.subtitle = "KANTO TRAINER";
                meta.avatarResId = pickAvatarForAddress(address);
                DEMO_META.put(address, meta);
            }
            list.add(m);
            ThreadItem meta = DEMO_META.get(address);
            if (meta != null) {
                meta.snippet = body;
                meta.timestamp = m.timestamp;
            }
            return m;
        }

        if (!hasSendSmsPermission(ctx)) {
            throw new SecurityException("SEND_SMS permission not granted");
        }

        SmsManager sm;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            sm = ctx.getSystemService(SmsManager.class);
        } else {
            sm = SmsManager.getDefault();
        }
        ArrayList<String> parts = sm.divideMessage(body);
        if (parts.size() > 1) {
            sm.sendMultipartTextMessage(address, null, parts, null, null);
        } else {
            sm.sendTextMessage(address, null, body, null, null);
        }

        // Write sent message into system SMS provider if we are the Default SMS App
        if (isDefaultSmsApp(ctx)) {
            try {
                ContentValues cv = new ContentValues();
                cv.put(Telephony.Sms.ADDRESS, address);
                cv.put(Telephony.Sms.BODY, body);
                cv.put(Telephony.Sms.DATE, m.timestamp);
                cv.put(Telephony.Sms.READ, 1);
                cv.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT);
                ctx.getContentResolver().insert(Telephony.Sms.Sent.CONTENT_URI, cv);
            } catch (Throwable ignored) {
            }
        }
        return m;
    }

    public static synchronized MessageItem generateDemoReply(String address, String userMsg) {
        ensureDemoData();
        String lower = userMsg == null ? "" : userMsg.toLowerCase(Locale.US);
        String reply;

        if ("KANTO_RED".equals(address)) {
            reply = "Copy that! Radar lock confirmed at Mt. Ember Ridge. Stay sharp and monitor your DEX-OS scanner!";
        } else if ("KANTO_OAK".equals(address)) {
            if (lower.contains("battle") || lower.contains("gym")) {
                reply = "Excellent telemetry! Remember, type synergy is crucial across Kanto Gyms. Keep scanning!";
            } else {
                reply = "Data received at Pallet Lab! Your DEX-OS v5.2 bio-telemetry logs are looking outstanding.";
            }
        } else if ("KANTO_MISTY".equals(address)) {
            reply = "Awesome! Squirtle and Starmie are standing by at Cerulean Gym—ping me on Field Radar when you arrive!";
        } else if ("KANTO_BLUE".equals(address)) {
            if (lower.contains("smell")) {
                reply = "Hey! That's MY line! Wait till you see my Indigo League squad!";
            } else {
                reply = "Hah! Talk is cheap, Trainer! Check my stats on DEX-OS and meet me at Victory Road—smell ya later!";
            }
        } else if ("KANTO_PIKACHU".equals(address)) {
            reply = "Pika-Pika! ⚡ (High-voltage signal boosted to 100%!)";
        } else {
            reply = "DEX-OS transmission received loud and clear! Ready for field deployment.";
        }

        MessageItem m = new MessageItem();
        m.id = ++demoIdSeq;
        m.address = address;
        m.body = reply;
        m.timestamp = System.currentTimeMillis();
        m.outgoing = false;
        m.animateNew = true;

        List<MessageItem> list = DEMO_THREADS.get(address);
        if (list != null) list.add(m);
        ThreadItem meta = DEMO_META.get(address);
        if (meta != null) {
            meta.snippet = reply;
            meta.timestamp = m.timestamp;
        }
        return m;
    }

    public static String resolveContactName(Context ctx, String address, Map<String, String> cache) {
        if (TextUtils.isEmpty(address)) return "UNKNOWN";
        if (cache != null && cache.containsKey(address)) return cache.get(address);
        if (!hasReadContactsPermission(ctx)) return address;

        String name = address;
        Cursor c = null;
        try {
            Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address));
            c = ctx.getContentResolver().query(uri, new String[] { ContactsContract.PhoneLookup.DISPLAY_NAME }, null, null, null);
            if (c != null && c.moveToFirst()) {
                String found = c.getString(0);
                if (!TextUtils.isEmpty(found)) name = found;
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        if (cache != null) cache.put(address, name);
        return name;
    }

    public static String normalizeAddress(String addr) {
        if (addr == null) return "";
        String digits = addr.replaceAll("[^0-9+]", "");
        if (digits.length() >= 10) {
            return digits.substring(digits.length() - 10);
        }
        return addr.trim().toLowerCase(Locale.US);
    }
}
