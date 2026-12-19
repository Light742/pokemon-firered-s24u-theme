package com.firered.pokecomm;

import android.Manifest;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract;
import android.provider.Telephony;
import android.telephony.PhoneNumberUtils;
import android.telephony.SmsManager;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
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
    public static final String ACTION_SMS_SENT = "com.firered.pokecomm.SMS_SENT_STATUS";
    public static final String ACTION_SMS_DELIVERED = "com.firered.pokecomm.SMS_DELIVERED_STATUS";

    public static final int STATUS_NONE = 0;
    public static final int STATUS_SENDING = 1;
    public static final int STATUS_SENT = 2;
    public static final int STATUS_DELIVERED = 3;
    public static final int STATUS_FAILED = 4;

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
        public int deliveryStatus = STATUS_NONE;
        public String errorDetail = null;
        public Uri providerUri = null;
    }

    public static final class SmsStats {
        public int totalReceived;
        public int totalSent;
        public int unreadCount;
        public int threadCount;
        public String carrierName;
    }

    public static final class SimChoice {
        public int subId;
        public String label;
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

    public static boolean hasPhoneStatePermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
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

    public static List<SimChoice> getAvailableSims(Context ctx) {
        List<SimChoice> out = new ArrayList<>();
        SimChoice sys = new SimChoice();
        sys.subId = -1;
        sys.label = "SYSTEM DEFAULT SIM";
        out.add(sys);

        if (hasPhoneStatePermission(ctx)) {
            try {
                SubscriptionManager sm = (SubscriptionManager) ctx.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                if (sm != null) {
                    List<SubscriptionInfo> list = sm.getActiveSubscriptionInfoList();
                    if (list != null) {
                        for (SubscriptionInfo si : list) {
                            SimChoice sc = new SimChoice();
                            sc.subId = si.getSubscriptionId();
                            CharSequence name = si.getDisplayName();
                            CharSequence carrier = si.getCarrierName();
                            sc.label = "SIM " + (si.getSimSlotIndex() + 1) + ": "
                                + (!TextUtils.isEmpty(carrier) ? carrier : (!TextUtils.isEmpty(name) ? name : "Active"));
                            out.add(sc);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    public static SmsManager resolveSmsManager(Context ctx) {
        int subId = GbaPrefs.getPreferredSimSubId(ctx);
        if (subId < 0) {
            subId = SubscriptionManager.getDefaultSmsSubscriptionId();
        }
        // Fallback: on Dual-SIM Samsung S24 Ultra, defaultSmsSubscriptionId can be INVALID (-1) when set to "Ask always"
        if (subId < 0 && hasPhoneStatePermission(ctx)) {
            try {
                SubscriptionManager subMgr = (SubscriptionManager) ctx.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
                if (subMgr != null) {
                    List<SubscriptionInfo> active = subMgr.getActiveSubscriptionInfoList();
                    if (active != null && !active.isEmpty()) {
                        subId = active.get(0).getSubscriptionId();
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager base = ctx.getSystemService(SmsManager.class);
            if (base != null && subId >= 0) {
                try {
                    return base.createForSubscriptionId(subId);
                } catch (Throwable ignored) {
                }
            }
            if (base != null) return base;
        }
        if (subId >= 0) {
            try {
                return SmsManager.getSmsManagerForSubscriptionId(subId);
            } catch (Throwable ignored) {
            }
        }
        return SmsManager.getDefault();
    }

    public static String getCarrierName(Context ctx) {
        try {
            TelephonyManager tm = (TelephonyManager) ctx.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null && !TextUtils.isEmpty(tm.getNetworkOperatorName())) {
                return tm.getNetworkOperatorName().toUpperCase(Locale.US);
            }
        } catch (Throwable ignored) {
        }
        return "KANTO NET";
    }

    public static SmsStats computeRealSmsStats(Context ctx) {
        SmsStats st = new SmsStats();
        st.carrierName = getCarrierName(ctx);
        if (!hasReadSmsPermission(ctx)) return st;

        Map<String, Boolean> uniqueThreads = new HashMap<>();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                Telephony.Sms.CONTENT_URI,
                new String[] { Telephony.Sms.ADDRESS, Telephony.Sms.TYPE, Telephony.Sms.READ },
                null, null, Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                int scanned = 0;
                while (c.moveToNext() && scanned < 1500) {
                    scanned++;
                    String addr = c.getString(0);
                    int type = c.getInt(1);
                    int read = c.getInt(2);
                    if (!TextUtils.isEmpty(addr)) uniqueThreads.put(normalizeAddress(addr), Boolean.TRUE);
                    if (type == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                        st.totalReceived++;
                        if (read == 0) st.unreadCount++;
                    } else if (type == Telephony.Sms.MESSAGE_TYPE_SENT) {
                        st.totalSent++;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        st.threadCount = uniqueThreads.size();
        return st;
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
            m.deliveryStatus = m.outgoing ? STATUS_DELIVERED : STATUS_NONE;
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
                @Override public int compare(ThreadItem a, ThreadItem b) {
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
                null, null, Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                int scanned = 0;
                while (c.moveToNext() && scanned < 700) {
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
                        ti.subtitle = addr.equals(ti.displayName) ? "S24 SMS" : addr;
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
                new String[] { Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.STATUS },
                null, null, Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                int scanned = 0;
                while (c.moveToNext() && scanned < 900 && list.size() < 120) {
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
                    int status = c.getInt(5);
                    m.outgoing = (type == Telephony.Sms.MESSAGE_TYPE_SENT
                        || type == Telephony.Sms.MESSAGE_TYPE_OUTBOX
                        || type == Telephony.Sms.MESSAGE_TYPE_QUEUED
                        || type == Telephony.Sms.MESSAGE_TYPE_FAILED);

                    if (m.outgoing) {
                        if (type == Telephony.Sms.MESSAGE_TYPE_FAILED) {
                            m.deliveryStatus = STATUS_FAILED;
                        } else if (type == Telephony.Sms.MESSAGE_TYPE_OUTBOX || type == Telephony.Sms.MESSAGE_TYPE_QUEUED) {
                            m.deliveryStatus = STATUS_SENDING;
                        } else if (status == Telephony.Sms.STATUS_COMPLETE) {
                            m.deliveryStatus = STATUS_DELIVERED;
                        } else {
                            m.deliveryStatus = STATUS_SENT;
                        }
                    }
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

    /**
     * Sends an SMS with real Samsung S24 Ultra Dual-SIM resolution and real-time
     * SENDING -> SENT -> DELIVERED / FAILED PendingIntent broadcast callbacks!
     */
    public static synchronized MessageItem sendMessageWithStatus(Context ctx, String address, String rawBody, boolean demoMode) throws Exception {
        String body = rawBody;
        if (!demoMode && GbaPrefs.isSignatureEnabled(ctx)) {
            String sig = GbaPrefs.getSmsSignature(ctx);
            if (!TextUtils.isEmpty(sig)) body = rawBody + "\n" + sig;
        }

        MessageItem m = new MessageItem();
        m.id = ++demoIdSeq;
        m.address = address;
        m.body = body;
        m.timestamp = System.currentTimeMillis();
        m.outgoing = true;
        m.animateNew = true;
        m.deliveryStatus = STATUS_SENDING;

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
            throw new SecurityException("SEND_SMS permission is required");
        }

        String dialDest = PhoneNumberUtils.stripSeparators(address == null ? "" : address.trim());
        if (TextUtils.isEmpty(dialDest)) {
            throw new IllegalArgumentException("Invalid destination number: " + address);
        }

        // If we are the Default SMS app, insert into OUTBOX first so system DB reflects SENDING state immediately
        if (isDefaultSmsApp(ctx)) {
            try {
                ContentValues cv = new ContentValues();
                cv.put(Telephony.Sms.ADDRESS, dialDest);
                cv.put(Telephony.Sms.BODY, body);
                cv.put(Telephony.Sms.DATE, m.timestamp);
                cv.put(Telephony.Sms.READ, 1);
                cv.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX);
                cv.put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_PENDING);
                m.providerUri = ctx.getContentResolver().insert(Telephony.Sms.Outbox.CONTENT_URI, cv);
            } catch (Throwable ignored) {
            }
        }

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
            | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);

        Intent sentIntent = new Intent(ACTION_SMS_SENT);
        sentIntent.setPackage(ctx.getPackageName());
        sentIntent.putExtra("msg_id", m.id);
        if (m.providerUri != null) sentIntent.putExtra("provider_uri", m.providerUri.toString());

        Intent delivIntent = new Intent(ACTION_SMS_DELIVERED);
        delivIntent.setPackage(ctx.getPackageName());
        delivIntent.putExtra("msg_id", m.id);
        if (m.providerUri != null) delivIntent.putExtra("provider_uri", m.providerUri.toString());

        int reqBase = (int) (m.id & 0x7FFF);
        PendingIntent sentPi = PendingIntent.getBroadcast(ctx, reqBase * 2, sentIntent, piFlags);
        PendingIntent delivPi = PendingIntent.getBroadcast(ctx, reqBase * 2 + 1, delivIntent, piFlags);

        SmsManager sm = resolveSmsManager(ctx);
        ArrayList<String> parts = sm.divideMessage(body);
        if (parts.size() > 1) {
            ArrayList<PendingIntent> sentList = new ArrayList<>();
            ArrayList<PendingIntent> delivList = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                sentList.add(i == parts.size() - 1 ? sentPi : null);
                delivList.add(i == parts.size() - 1 ? delivPi : null);
            }
            sm.sendMultipartTextMessage(dialDest, null, parts, sentList, delivList);
        } else {
            sm.sendTextMessage(dialDest, null, body, sentPi, delivPi);
        }
        return m;
    }

    public static void updateProviderStatus(Context ctx, String uriStr, int newType, int newStatus) {
        if (TextUtils.isEmpty(uriStr) || !isDefaultSmsApp(ctx)) return;
        try {
            ContentValues cv = new ContentValues();
            if (newType > 0) cv.put(Telephony.Sms.TYPE, newType);
            cv.put(Telephony.Sms.STATUS, newStatus);
            ctx.getContentResolver().update(Uri.parse(uriStr), cv, null, null);
        } catch (Throwable ignored) {
        }
    }

    public static String describeSmsError(int resultCode) {
        switch (resultCode) {
            case SmsManager.RESULT_ERROR_NO_SERVICE: return "No cellular signal";
            case SmsManager.RESULT_ERROR_RADIO_OFF: return "Airplane mode / Radio off";
            case SmsManager.RESULT_ERROR_NULL_PDU: return "Invalid PDU format";
            case SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED:
            case SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED: return "Carrier blocked shortcode";
            case SmsManager.RESULT_ERROR_GENERIC_FAILURE: return "Carrier rejected (check load/SIM)";
            default: return "Error code " + resultCode;
        }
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
