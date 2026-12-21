package com.firered.pokecomm;

import android.Manifest;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentUris;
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

import org.json.JSONArray;
import org.json.JSONObject;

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

    // Zero-latency in-process listeners (immune to One UI 7 broadcast batching/delays)
    public interface LiveUpdateListener {
        void onSmsUpdated(String address, long msgId, int newStatus);
    }
    private static final List<LiveUpdateListener> LIVE_LISTENERS = new ArrayList<>();
    private static final android.os.Handler MAIN_HANDLER =
        new android.os.Handler(android.os.Looper.getMainLooper());

    public static synchronized void addLiveListener(LiveUpdateListener l) {
        if (l != null && !LIVE_LISTENERS.contains(l)) LIVE_LISTENERS.add(l);
    }

    public static synchronized void removeLiveListener(LiveUpdateListener l) {
        LIVE_LISTENERS.remove(l);
    }

    public static final int STATUS_NONE = 0;
    public static final int STATUS_SENDING = 1;
    public static final int STATUS_SENT = 2;
    public static final int STATUS_DELIVERED = 3;
    public static final int STATUS_FAILED = 4;

    public static final class ContactProfile {
        public String displayName;
        public String photoUri;
        public boolean isSavedContact;
        public boolean isStarred;
    }

    public static final class ThreadItem {
        public String address;
        public String displayName;
        public String photoUri;
        public boolean isSavedContact;
        public boolean isStarred;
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
    private static long localSeq = 1L;
    private static boolean demoInitialized = false;
    private static List<MessageItem> localSentCache = null;
    private static List<MessageItem> localIncomingCache = null;

    private static synchronized List<MessageItem> getLocalIncomingList(Context ctx) {
        if (localIncomingCache != null) return localIncomingCache;
        localIncomingCache = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(GbaPrefs.getLocalIncomingJson(ctx));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                MessageItem m = new MessageItem();
                m.id = o.optLong("id", 0L);
                m.address = o.optString("addr", "");
                m.body = o.optString("body", "");
                m.timestamp = o.optLong("ts", 0L);
                m.outgoing = false;
                m.deliveryStatus = STATUS_NONE;
                if (!TextUtils.isEmpty(m.address) && m.timestamp > 0) {
                    localIncomingCache.add(m);
                }
            }
        } catch (Throwable ignored) {
        }
        return localIncomingCache;
    }

    private static synchronized void saveLocalIncomingList(Context ctx) {
        if (localIncomingCache == null) return;
        while (localIncomingCache.size() > 250) {
            localIncomingCache.remove(0);
        }
        try {
            JSONArray arr = new JSONArray();
            for (MessageItem m : localIncomingCache) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("addr", m.address == null ? "" : m.address);
                o.put("body", m.body == null ? "" : m.body);
                o.put("ts", m.timestamp);
                arr.put(o);
            }
            GbaPrefs.setLocalIncomingJson(ctx, arr.toString());
        } catch (Throwable ignored) {
        }
    }

    /**
     * Records a brand-new incoming SMS immediately so DEX INBOX puts it at index 0 (the TOP!)
     * even before Samsung Messages / Google Messages writes it to Telephony.Sms.
     */
    public static synchronized MessageItem recordLocalIncoming(Context ctx, String address, String body, long carrierTs) {
        if (TextUtils.isEmpty(address)) return null;
        String norm = normalizeAddress(address);
        String cleanBody = body == null ? "" : body;
        long now = System.currentTimeMillis();
        // Guard against skewed carrier timestamps burying a brand-new message under old chats
        long effectiveTs = Math.max(carrierTs > 0 ? carrierTs : now, now);

        List<MessageItem> list = getLocalIncomingList(ctx);
        for (int i = list.size() - 1; i >= Math.max(0, list.size() - 20); i--) {
            MessageItem prev = list.get(i);
            if (norm.equals(normalizeAddress(prev.address))
                && cleanBody.trim().equals(prev.body == null ? "" : prev.body.trim())
                && Math.abs(effectiveTs - prev.timestamp) <= 15000L) {
                return prev; // Deduplicate SMS_DELIVER + SMS_RECEIVED
            }
        }
        MessageItem m = new MessageItem();
        m.id = -Math.abs(now);
        m.address = address;
        m.body = cleanBody;
        m.timestamp = effectiveTs;
        m.outgoing = false;
        m.deliveryStatus = STATUS_NONE;
        list.add(m);
        saveLocalIncomingList(ctx);
        return m;
    }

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
        try {
            String def = Telephony.Sms.getDefaultSmsPackage(ctx);
            return ctx.getPackageName().equals(def);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Fallback avatar picker when a contact has NO existing photo on the phone:
     * Strictly uses Pokémon Trainer portraits (Red, Prof. Oak, Misty, Rival Blue).
     */
    public static int pickAvatarForAddress(String address) {
        if ("KANTO_OAK".equals(address)) return R.drawable.av_oak;
        if ("KANTO_BLUE".equals(address)) return R.drawable.av_blue;
        if ("KANTO_MISTY".equals(address)) return R.drawable.av_misty;
        if ("KANTO_RED".equals(address)) return R.drawable.av_red;
        if ("KANTO_CHARMANDER".equals(address)) return R.drawable.ic_fr_battery;
        if ("KANTO_PIKACHU".equals(address)) return R.drawable.ic_fr_messenger;

        int[] trainers = new int[] {
            R.drawable.av_red,
            R.drawable.av_oak,
            R.drawable.av_misty,
            R.drawable.av_blue
        };
        String key = normalizeAddress(address);
        int hash = Math.abs(key.hashCode());
        return trainers[hash % trainers.length];
    }

    public static String formatTime(long ts) {
        if (ts <= 0) return "";
        long diff = System.currentTimeMillis() - ts;
        if (diff < 24L * 3600L * 1000L) {
            return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts));
        }
        return new SimpleDateFormat("MMM d", Locale.getDefault()).format(new Date(ts));
    }

    public static long getOrCreateThreadIdSafe(Context ctx, String address) {
        try {
            return Telephony.Threads.getOrCreateThreadId(ctx, address);
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    // ==================== DURABLE LOCAL SENT SMS STORE ====================

    private static synchronized List<MessageItem> getLocalSentList(Context ctx) {
        if (localSentCache != null) return localSentCache;
        localSentCache = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(GbaPrefs.getLocalSentJson(ctx));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                MessageItem m = new MessageItem();
                m.id = o.optLong("id", 0L);
                m.address = o.optString("addr", "");
                m.body = o.optString("body", "");
                m.timestamp = o.optLong("ts", 0L);
                m.outgoing = true;
                m.deliveryStatus = o.optInt("st", STATUS_SENT);
                String err = o.optString("err", "");
                m.errorDetail = TextUtils.isEmpty(err) ? null : err;
                String u = o.optString("uri", "");
                m.providerUri = TextUtils.isEmpty(u) ? null : Uri.parse(u);
                if (!TextUtils.isEmpty(m.address) && m.timestamp > 0) {
                    localSentCache.add(m);
                }
            }
        } catch (Throwable ignored) {
        }
        return localSentCache;
    }

    private static synchronized void saveLocalSentList(Context ctx) {
        if (localSentCache == null) return;
        // Keep most recent 250 sent items
        while (localSentCache.size() > 250) {
            localSentCache.remove(0);
        }
        try {
            JSONArray arr = new JSONArray();
            for (MessageItem m : localSentCache) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("addr", m.address == null ? "" : m.address);
                o.put("body", m.body == null ? "" : m.body);
                o.put("ts", m.timestamp);
                o.put("st", m.deliveryStatus);
                if (!TextUtils.isEmpty(m.errorDetail)) o.put("err", m.errorDetail);
                if (m.providerUri != null) o.put("uri", m.providerUri.toString());
                arr.put(o);
            }
            GbaPrefs.setLocalSentJson(ctx, arr.toString());
        } catch (Throwable ignored) {
        }
    }

    private static synchronized void recordLocalSent(Context ctx, MessageItem m) {
        List<MessageItem> list = getLocalSentList(ctx);
        list.add(m);
        saveLocalSentList(ctx);
    }

    private static synchronized MessageItem findLocalSentById(Context ctx, long id) {
        List<MessageItem> list = getLocalSentList(ctx);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id == id) return list.get(i);
        }
        return null;
    }

    /**
     * If Pokédex Messenger becomes the Default SMS App, backfill any locally-recorded sent
     * messages that were blocked from writing to Telephony.Sms earlier.
     */
    public static synchronized void syncLocalSentToSystemIfDefault(Context ctx) {
        if (!isDefaultSmsApp(ctx) || !hasReadSmsPermission(ctx)) return;
        List<MessageItem> local = getLocalSentList(ctx);
        if (local.isEmpty()) return;

        boolean changed = false;
        for (MessageItem lm : local) {
            if (lm.deliveryStatus == STATUS_SENDING || lm.deliveryStatus == STATUS_FAILED) continue;
            if (lm.providerUri != null && providerRowExists(ctx, lm.providerUri)) continue;
            if (systemAlreadyHasOutgoing(ctx, lm.address, lm.body, lm.timestamp)) {
                continue;
            }
            Uri inserted = insertSystemSms(
                ctx,
                PhoneNumberUtils.stripSeparators(lm.address),
                lm.body,
                lm.timestamp,
                Telephony.Sms.MESSAGE_TYPE_SENT,
                lm.deliveryStatus == STATUS_DELIVERED ? Telephony.Sms.STATUS_COMPLETE : Telephony.Sms.STATUS_NONE,
                resolveOutgoingSubId(ctx)
            );
            if (inserted != null) {
                lm.providerUri = inserted;
                changed = true;
            }
        }
        if (changed) saveLocalSentList(ctx);
    }

    private static boolean providerRowExists(Context ctx, Uri uri) {
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(uri, new String[] { Telephony.Sms._ID }, null, null, null);
            return c != null && c.moveToFirst();
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (c != null) c.close();
        }
    }

    private static boolean systemAlreadyHasOutgoing(Context ctx, String address, String body, long ts) {
        String norm = normalizeAddress(address);
        String trimBody = body == null ? "" : body.trim();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                Telephony.Sms.CONTENT_URI,
                new String[] { Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE },
                Telephony.Sms.DATE + " >= ? AND " + Telephony.Sms.DATE + " <= ?",
                new String[] { String.valueOf(ts - 120000L), String.valueOf(ts + 120000L) },
                Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                while (c.moveToNext()) {
                    int type = c.getInt(3);
                    boolean out = (type == Telephony.Sms.MESSAGE_TYPE_SENT
                        || type == Telephony.Sms.MESSAGE_TYPE_OUTBOX
                        || type == Telephony.Sms.MESSAGE_TYPE_QUEUED);
                    if (!out) continue;
                    String rAddr = c.getString(0);
                    String rBody = c.getString(1);
                    if (norm.equals(normalizeAddress(rAddr)) && trimBody.equals(rBody == null ? "" : rBody.trim())) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return false;
    }

    public static Uri insertSystemSms(Context ctx, String address, String body, long ts, int type, int status, int subId) {
        if (!isDefaultSmsApp(ctx) || TextUtils.isEmpty(address)) return null;
        try {
            ContentValues cv = new ContentValues();
            cv.put(Telephony.Sms.ADDRESS, address);
            cv.put(Telephony.Sms.BODY, body == null ? "" : body);
            cv.put(Telephony.Sms.DATE, ts);
            cv.put(Telephony.Sms.DATE_SENT, ts);
            cv.put(Telephony.Sms.READ, type == Telephony.Sms.MESSAGE_TYPE_INBOX ? 0 : 1);
            cv.put(Telephony.Sms.SEEN, type == Telephony.Sms.MESSAGE_TYPE_INBOX ? 0 : 1);
            cv.put(Telephony.Sms.TYPE, type);
            if (status >= -1) cv.put(Telephony.Sms.STATUS, status);
            long tid = getOrCreateThreadIdSafe(ctx, address);
            if (tid > 0) cv.put(Telephony.Sms.THREAD_ID, tid);
            if (subId >= 0) cv.put(Telephony.Sms.SUBSCRIPTION_ID, subId);

            Uri targetUri;
            if (type == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                targetUri = Telephony.Sms.Inbox.CONTENT_URI;
            } else if (type == Telephony.Sms.MESSAGE_TYPE_OUTBOX) {
                targetUri = Telephony.Sms.Outbox.CONTENT_URI;
            } else {
                targetUri = Telephony.Sms.Sent.CONTENT_URI;
            }
            Uri res = ctx.getContentResolver().insert(targetUri, cv);
            if (res == null) {
                res = ctx.getContentResolver().insert(Telephony.Sms.CONTENT_URI, cv);
            }
            return res;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static synchronized void markThreadAsRead(Context ctx, String address) {
        if (TextUtils.isEmpty(address) || address.startsWith("KANTO_")) return;
        String norm = normalizeAddress(address);
        GbaPrefs.setThreadReadTimestamp(ctx, norm, System.currentTimeMillis());

        // Clear any notification from this sender
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(Math.abs(address.hashCode()));
        } catch (Throwable ignored) {
        }

        if (!isDefaultSmsApp(ctx) || !hasReadSmsPermission(ctx)) return;
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                Telephony.Sms.CONTENT_URI,
                new String[] { Telephony.Sms._ID, Telephony.Sms.ADDRESS },
                Telephony.Sms.READ + " = 0",
                null,
                null
            );
            if (c != null) {
                ContentValues cv = new ContentValues();
                cv.put(Telephony.Sms.READ, 1);
                cv.put(Telephony.Sms.SEEN, 1);
                while (c.moveToNext()) {
                    long rowId = c.getLong(0);
                    String rAddr = c.getString(1);
                    if (norm.equals(normalizeAddress(rAddr))) {
                        Uri rowUri = ContentUris.withAppendedId(Telephony.Sms.CONTENT_URI, rowId);
                        ctx.getContentResolver().update(rowUri, cv, null, null);
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
    }

    // ==================== DUAL-SIM & CARRIER HELPERS ====================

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

    public static int resolveOutgoingSubId(Context ctx) {
        int subId = GbaPrefs.getPreferredSimSubId(ctx);
        if (subId < 0) {
            subId = SubscriptionManager.getDefaultSmsSubscriptionId();
        }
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
        return subId;
    }

    public static SmsManager resolveSmsManager(Context ctx) {
        int subId = resolveOutgoingSubId(ctx);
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
                new String[] { Telephony.Sms.ADDRESS, Telephony.Sms.TYPE, Telephony.Sms.READ, Telephony.Sms.DATE },
                null, null, Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                int scanned = 0;
                while (c.moveToNext() && scanned < 2500) {
                    scanned++;
                    String addr = c.getString(0);
                    int type = c.getInt(1);
                    int read = c.getInt(2);
                    long date = c.getLong(3);
                    String norm = normalizeAddress(addr);
                    if (!TextUtils.isEmpty(norm)) uniqueThreads.put(norm, Boolean.TRUE);
                    if (type == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                        st.totalReceived++;
                        long readTs = GbaPrefs.getThreadReadTimestamp(ctx, norm);
                        if (read == 0 && date > readTs) st.unreadCount++;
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

    // ==================== DEMO DATA ====================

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
            meta.snippet = m.outgoing ? "You: " + m.body : m.body;
            meta.timestamp = m.timestamp;
        }
        DEMO_META.put(addr, meta);
        DEMO_THREADS.put(addr, list);
    }

    // ==================== CONVERSATION & MESSAGE LOADING (WITH LOCAL SENT MERGE) ====================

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

        syncLocalSentToSystemIfDefault(ctx);

        List<ThreadItem> result = new ArrayList<>();
        Map<String, ThreadItem> byAddress = new LinkedHashMap<>();
        Map<String, ContactProfile> profileCache = new HashMap<>();

        if (hasReadSmsPermission(ctx)) {
            ContentResolver cr = ctx.getContentResolver();
            Cursor c = null;
            try {
                c = cr.query(
                    Telephony.Sms.CONTENT_URI,
                    new String[] { Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.READ, Telephony.Sms.TYPE },
                    null, null, Telephony.Sms.DATE + " DESC"
                );
                if (c != null) {
                    int scanned = 0;
                    while (c.moveToNext() && scanned < 3500) {
                        scanned++;
                        String addr = c.getString(0);
                        if (TextUtils.isEmpty(addr)) continue;
                        String norm = normalizeAddress(addr);
                        if (TextUtils.isEmpty(norm)) continue;
                        String body = c.getString(1);
                        long date = c.getLong(2);
                        int read = c.getInt(3);
                        int type = c.getInt(4);
                        boolean isOutgoing = (type == Telephony.Sms.MESSAGE_TYPE_SENT
                            || type == Telephony.Sms.MESSAGE_TYPE_OUTBOX
                            || type == Telephony.Sms.MESSAGE_TYPE_QUEUED
                            || type == Telephony.Sms.MESSAGE_TYPE_FAILED);

                        long localReadTs = GbaPrefs.getThreadReadTimestamp(ctx, norm);
                        boolean isUnread = (!isOutgoing && read == 0 && date > localReadTs);

                        ThreadItem existing = byAddress.get(norm);
                        if (existing == null) {
                            ContactProfile cp = resolveContactProfile(ctx, addr, profileCache);
                            ThreadItem ti = new ThreadItem();
                            ti.address = addr;
                            ti.displayName = cp.displayName;
                            ti.photoUri = cp.photoUri;
                            ti.isSavedContact = cp.isSavedContact;
                            ti.isStarred = cp.isStarred;
                            ti.subtitle = cp.isSavedContact ? addr : "S24 SMS";
                            String cleanBody = body == null ? "" : body;
                            ti.snippet = isOutgoing ? ("You: " + cleanBody) : cleanBody;
                            ti.timestamp = date;
                            ti.unreadCount = isUnread ? 1 : 0;
                            ti.avatarResId = pickAvatarForAddress(norm);
                            byAddress.put(norm, ti);
                        } else {
                            if (date > existing.timestamp) {
                                String cleanBody = body == null ? "" : body;
                                existing.timestamp = date;
                                existing.address = addr;
                                existing.snippet = isOutgoing ? ("You: " + cleanBody) : cleanBody;
                            }
                            if (isUnread) {
                                existing.unreadCount++;
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.close();
            }
        }

        // Merge durable LocalSentStore items so newly sent messages ALWAYS update or create the conversation!
        List<MessageItem> localSent = getLocalSentList(ctx);
        for (MessageItem lm : localSent) {
            if (TextUtils.isEmpty(lm.address)) continue;
            String norm = normalizeAddress(lm.address);
            if (TextUtils.isEmpty(norm)) continue;
            String prefix = (lm.deliveryStatus == STATUS_FAILED) ? "✕ Failed: " : "You: ";
            String snippet = prefix + (lm.body == null ? "" : lm.body);

            ThreadItem existing = byAddress.get(norm);
            if (existing == null) {
                ContactProfile cp = resolveContactProfile(ctx, lm.address, profileCache);
                ThreadItem ti = new ThreadItem();
                ti.address = lm.address;
                ti.displayName = cp.displayName;
                ti.photoUri = cp.photoUri;
                ti.isSavedContact = cp.isSavedContact;
                ti.isStarred = cp.isStarred;
                ti.subtitle = cp.isSavedContact ? lm.address : "S24 SMS";
                ti.snippet = snippet;
                ti.timestamp = lm.timestamp;
                ti.unreadCount = 0;
                ti.avatarResId = pickAvatarForAddress(norm);
                byAddress.put(norm, ti);
            } else if (lm.timestamp >= existing.timestamp - 1500L) {
                existing.timestamp = Math.max(existing.timestamp, lm.timestamp);
                existing.snippet = snippet;
            }
        }

        // Merge durable LocalIncomingStore items so newly received messages ALWAYS jump straight to the TOP!
        List<MessageItem> localIncoming = getLocalIncomingList(ctx);
        for (MessageItem im : localIncoming) {
            if (TextUtils.isEmpty(im.address)) continue;
            String norm = normalizeAddress(im.address);
            if (TextUtils.isEmpty(norm)) continue;
            String cleanBody = im.body == null ? "" : im.body;
            long localReadTs = GbaPrefs.getThreadReadTimestamp(ctx, norm);
            boolean isUnread = im.timestamp > localReadTs;

            ThreadItem existing = byAddress.get(norm);
            if (existing == null) {
                ContactProfile cp = resolveContactProfile(ctx, im.address, profileCache);
                ThreadItem ti = new ThreadItem();
                ti.address = im.address;
                ti.displayName = cp.displayName;
                ti.photoUri = cp.photoUri;
                ti.isSavedContact = cp.isSavedContact;
                ti.isStarred = cp.isStarred;
                ti.subtitle = cp.isSavedContact ? im.address : "S24 SMS";
                ti.snippet = cleanBody;
                ti.timestamp = im.timestamp;
                ti.unreadCount = isUnread ? 1 : 0;
                ti.avatarResId = pickAvatarForAddress(norm);
                byAddress.put(norm, ti);
            } else if (im.timestamp > existing.timestamp + 1500L) {
                // Newer incoming message not yet reflected in Telephony.Sms (or fresher timestamp)
                String prevSnip = existing.snippet == null ? "" : existing.snippet.trim();
                boolean sameAsDbRow = prevSnip.equals(cleanBody.trim())
                    && Math.abs(im.timestamp - existing.timestamp) <= 120000L;
                existing.timestamp = im.timestamp;
                existing.snippet = cleanBody;
                if (isUnread && !sameAsDbRow) existing.unreadCount++;
            } else if (Math.abs(im.timestamp - existing.timestamp) <= 1500L && existing.snippet != null && existing.snippet.startsWith("You: ")) {
                existing.snippet = cleanBody;
                existing.timestamp = Math.max(existing.timestamp, im.timestamp);
            }
        }

        result.addAll(byAddress.values());
        Collections.sort(result, new Comparator<ThreadItem>() {
            @Override
            public int compare(ThreadItem a, ThreadItem b) {
                return Long.compare(b.timestamp, a.timestamp);
            }
        });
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

        List<MessageItem> dbList = new ArrayList<>();
        if (TextUtils.isEmpty(address)) return dbList;
        String targetNorm = normalizeAddress(address);

        if (hasReadSmsPermission(ctx)) {
            Cursor c = null;
            try {
                c = ctx.getContentResolver().query(
                    Telephony.Sms.CONTENT_URI,
                    new String[] { Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.STATUS },
                    null, null, Telephony.Sms.DATE + " DESC"
                );
                if (c != null) {
                    int scanned = 0;
                    while (c.moveToNext() && scanned < 5000 && dbList.size() < 200) {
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
                        dbList.add(m);
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.close();
            }
            Collections.reverse(dbList);
        }

        // Merge durable LocalSentStore items for this conversation (deduplicating against Telephony.Sms)
        List<MessageItem> localForThread = new ArrayList<>();
        for (MessageItem lm : getLocalSentList(ctx)) {
            if (targetNorm.equals(normalizeAddress(lm.address))) {
                localForThread.add(lm);
            }
        }

        for (MessageItem lm : localForThread) {
            MessageItem matchedDb = null;
            String lmTrim = lm.body == null ? "" : lm.body.trim();
            long uriRowId = parseRowId(lm.providerUri);

            for (MessageItem dm : dbList) {
                if (!dm.outgoing) continue;
                if (uriRowId > 0 && dm.id == uriRowId) {
                    matchedDb = dm;
                    break;
                }
                String dmTrim = dm.body == null ? "" : dm.body.trim();
                if (lmTrim.equals(dmTrim) && Math.abs(dm.timestamp - lm.timestamp) <= 120000L) {
                    matchedDb = dm;
                    break;
                }
            }

            if (matchedDb != null) {
                // Upgrade status if LocalSentStore has fresher carrier confirmation (e.g., DELIVERED or FAILED)
                if (lm.deliveryStatus == STATUS_DELIVERED) {
                    matchedDb.deliveryStatus = STATUS_DELIVERED;
                } else if (lm.deliveryStatus == STATUS_FAILED) {
                    matchedDb.deliveryStatus = STATUS_FAILED;
                    matchedDb.errorDetail = lm.errorDetail;
                } else if (lm.deliveryStatus == STATUS_SENT && matchedDb.deliveryStatus == STATUS_SENDING) {
                    matchedDb.deliveryStatus = STATUS_SENT;
                }
            } else {
                MessageItem copy = new MessageItem();
                copy.id = lm.id;
                copy.address = lm.address;
                copy.body = lm.body;
                copy.timestamp = lm.timestamp;
                copy.outgoing = true;
                copy.deliveryStatus = lm.deliveryStatus;
                copy.errorDetail = lm.errorDetail;
                copy.providerUri = lm.providerUri;
                dbList.add(copy);
            }
        }

        // Merge durable LocalIncomingStore items for this thread (deduplicating against Telephony.Sms)
        for (MessageItem im : getLocalIncomingList(ctx)) {
            if (!targetNorm.equals(normalizeAddress(im.address))) continue;
            String imTrim = im.body == null ? "" : im.body.trim();
            boolean existsInDb = false;
            for (MessageItem dm : dbList) {
                if (dm.outgoing) continue;
                String dmTrim = dm.body == null ? "" : dm.body.trim();
                if (imTrim.equals(dmTrim) && Math.abs(dm.timestamp - im.timestamp) <= 120000L) {
                    existsInDb = true;
                    break;
                }
            }
            if (!existsInDb) {
                MessageItem copy = new MessageItem();
                copy.id = im.id;
                copy.address = im.address;
                copy.body = im.body;
                copy.timestamp = im.timestamp;
                copy.outgoing = false;
                copy.deliveryStatus = STATUS_NONE;
                dbList.add(copy);
            }
        }

        Collections.sort(dbList, new Comparator<MessageItem>() {
            @Override
            public int compare(MessageItem a, MessageItem b) {
                return Long.compare(a.timestamp, b.timestamp);
            }
        });
        return dbList;
    }

    private static long parseRowId(Uri uri) {
        if (uri == null) return -1L;
        try {
            return ContentUris.parseId(uri);
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    // ==================== SENDING & MANIFEST CARRIER CALLBACKS ====================

    public static synchronized MessageItem sendMessageWithStatus(Context ctx, String address, String rawBody, boolean demoMode) throws Exception {
        String body = rawBody;
        if (!demoMode && GbaPrefs.isSignatureEnabled(ctx)) {
            String sig = GbaPrefs.getSmsSignature(ctx);
            if (!TextUtils.isEmpty(sig)) body = rawBody + "\n" + sig;
        }

        long now = System.currentTimeMillis();
        MessageItem m = new MessageItem();
        m.id = now * 100L + (++localSeq % 99L);
        m.address = address;
        m.body = body;
        m.timestamp = now;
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
                meta.snippet = "You: " + body;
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
        m.address = dialDest;

        int subId = resolveOutgoingSubId(ctx);
        if (isDefaultSmsApp(ctx)) {
            m.providerUri = insertSystemSms(
                ctx, dialDest, body, m.timestamp,
                Telephony.Sms.MESSAGE_TYPE_OUTBOX, Telephony.Sms.STATUS_PENDING, subId
            );
        }

        // Persist immediately so DEX INBOX and DEX CHAT update & keep the message even before carrier callback
        recordLocalSent(ctx, m);
        notifyAppSmsUpdated(ctx, dialDest, m.id, STATUS_SENDING, null);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
            | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);
        String token = GbaPrefs.getBroadcastToken(ctx);

        // Explicit manifest BroadcastReceiver Intent — 100% compliant with Android 14/15 FLAG_MUTABLE
        // and delivered reliably by com.android.phone even if ChatActivity is backgrounded!
        Intent sentIntent = new Intent(ctx, SmsStatusReceiver.class);
        sentIntent.setAction(ACTION_SMS_SENT);
        sentIntent.putExtra("cb_token", token);
        sentIntent.putExtra("msg_id", m.id);
        sentIntent.putExtra("address", dialDest);
        sentIntent.putExtra("body", body);
        sentIntent.putExtra("ts", m.timestamp);
        sentIntent.putExtra("sub_id", subId);
        if (m.providerUri != null) sentIntent.putExtra("provider_uri", m.providerUri.toString());

        Intent delivIntent = new Intent(ctx, SmsStatusReceiver.class);
        delivIntent.setAction(ACTION_SMS_DELIVERED);
        delivIntent.putExtra("cb_token", token);
        delivIntent.putExtra("msg_id", m.id);
        delivIntent.putExtra("address", dialDest);
        if (m.providerUri != null) delivIntent.putExtra("provider_uri", m.providerUri.toString());

        int reqBase = Math.abs((int) (m.id % 15000L));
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

    public static synchronized void onCarrierSentCallback(
        Context ctx, long msgId, String address, String body, long ts, int subId, String uriStr, int resultCode
    ) {
        MessageItem local = findLocalSentById(ctx, msgId);
        if (resultCode == android.app.Activity.RESULT_OK) {
            if (local != null) {
                if (local.deliveryStatus != STATUS_DELIVERED) {
                    local.deliveryStatus = STATUS_SENT;
                }
                local.errorDetail = null;
            }
            if (isDefaultSmsApp(ctx)) {
                if (!TextUtils.isEmpty(uriStr)) {
                    updateProviderStatus(ctx, uriStr, Telephony.Sms.MESSAGE_TYPE_SENT, Telephony.Sms.STATUS_NONE);
                } else {
                    Uri ins = insertSystemSms(ctx, address, body, ts > 0 ? ts : System.currentTimeMillis(),
                        Telephony.Sms.MESSAGE_TYPE_SENT, Telephony.Sms.STATUS_NONE, subId);
                    if (local != null && ins != null) local.providerUri = ins;
                }
            }
            saveLocalSentList(ctx);
            GbaSoundEngine.playSendChime(ctx);
            notifyAppSmsUpdated(ctx, address, msgId, STATUS_SENT, null);
        } else {
            String err = describeSmsError(resultCode);
            if (local != null) {
                local.deliveryStatus = STATUS_FAILED;
                local.errorDetail = err;
            }
            if (isDefaultSmsApp(ctx) && !TextUtils.isEmpty(uriStr)) {
                updateProviderStatus(ctx, uriStr, Telephony.Sms.MESSAGE_TYPE_FAILED, Telephony.Sms.STATUS_FAILED);
            }
            saveLocalSentList(ctx);
            notifyAppSmsUpdated(ctx, address, msgId, STATUS_FAILED, err);
        }
    }

    public static synchronized void onCarrierDeliveredCallback(Context ctx, long msgId, String address, String uriStr, int resultCode) {
        if (resultCode != android.app.Activity.RESULT_OK) return;
        MessageItem local = findLocalSentById(ctx, msgId);
        String effectiveUri = uriStr;
        if (local != null) {
            local.deliveryStatus = STATUS_DELIVERED;
            local.errorDetail = null;
            if (TextUtils.isEmpty(effectiveUri) && local.providerUri != null) {
                effectiveUri = local.providerUri.toString();
            }
            saveLocalSentList(ctx);
        }
        if (isDefaultSmsApp(ctx) && !TextUtils.isEmpty(effectiveUri)) {
            updateProviderStatus(ctx, effectiveUri, -1, Telephony.Sms.STATUS_COMPLETE);
        }
        notifyAppSmsUpdated(ctx, address, msgId, STATUS_DELIVERED, null);
    }

    public static synchronized void removeLocalFailedMessage(Context ctx, long msgId) {
        List<MessageItem> list = getLocalSentList(ctx);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id == msgId) {
                list.remove(i);
                saveLocalSentList(ctx);
                break;
            }
        }
    }

    public static void notifyAppSmsUpdated(Context ctx, final String address, final long msgId, final int newStatus, String errorDetail) {
        // 1. Fire immediate in-process listeners on the main thread (0ms UI refresh!)
        final List<LiveUpdateListener> snapshot;
        synchronized (SmsRepository.class) {
            snapshot = new ArrayList<>(LIVE_LISTENERS);
        }
        if (!snapshot.isEmpty()) {
            MAIN_HANDLER.post(new Runnable() {
                @Override
                public void run() {
                    for (LiveUpdateListener l : snapshot) {
                        try { l.onSmsUpdated(address, msgId, newStatus); } catch (Throwable ignored) {}
                    }
                }
            });
        }
        // 2. Also send package-scoped broadcast for any other component
        Intent refresh = new Intent(ACTION_SMS_UPDATED);
        refresh.setPackage(ctx.getPackageName());
        if (!TextUtils.isEmpty(address)) refresh.putExtra("address", address);
        if (msgId > 0) refresh.putExtra("msg_id", msgId);
        if (newStatus > 0) refresh.putExtra("new_status", newStatus);
        if (!TextUtils.isEmpty(errorDetail)) refresh.putExtra("error_detail", errorDetail);
        ctx.sendBroadcast(refresh);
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

    // ==================== CONTACT NAME & REAL PHOTO LOOKUP ====================

    public static ContactProfile resolveContactProfile(Context ctx, String address, Map<String, ContactProfile> cache) {
        ContactProfile cp = new ContactProfile();
        cp.displayName = TextUtils.isEmpty(address) ? "UNKNOWN" : address;
        cp.photoUri = null;
        cp.isSavedContact = false;
        cp.isStarred = false;

        if (TextUtils.isEmpty(address) || address.startsWith("KANTO_")) return cp;
        String cacheKey = normalizeAddress(address);
        if (cache != null && cache.containsKey(cacheKey)) {
            return cache.get(cacheKey);
        }
        if (!hasReadContactsPermission(ctx)) return cp;

        Cursor c = null;
        try {
            Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address));
            c = ctx.getContentResolver().query(
                uri,
                new String[] {
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_URI,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI,
                    ContactsContract.PhoneLookup.STARRED
                },
                null, null, null
            );
            if (c != null && c.moveToFirst()) {
                String foundName = c.getString(0);
                String photoFull = c.getString(1);
                String photoThumb = c.getString(2);
                int starred = c.getInt(3);
                if (!TextUtils.isEmpty(foundName)) {
                    cp.displayName = foundName;
                    cp.isSavedContact = true;
                }
                cp.photoUri = !TextUtils.isEmpty(photoThumb) ? photoThumb : photoFull;
                cp.isStarred = (starred == 1);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        if (cache != null) cache.put(cacheKey, cp);
        return cp;
    }

    public static String resolveContactName(Context ctx, String address, Map<String, String> cache) {
        if (TextUtils.isEmpty(address)) return "UNKNOWN";
        if (cache != null && cache.containsKey(address)) return cache.get(address);
        ContactProfile cp = resolveContactProfile(ctx, address, null);
        if (cache != null) cache.put(address, cp.displayName);
        return cp.displayName;
    }

    public static String normalizeAddress(String addr) {
        if (addr == null) return "";
        String trimmed = addr.trim();
        // If sender is alphanumeric (e.g. "GLOBE", "GCash", "BPI"), preserve lowercase letters so they don't collapse to ""
        boolean hasLetter = false;
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isLetter(trimmed.charAt(i))) {
                hasLetter = true;
                break;
            }
        }
        if (hasLetter) {
            return trimmed.toLowerCase(Locale.US);
        }
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() >= 10) {
            return digits.substring(digits.length() - 10);
        }
        if (!digits.isEmpty()) {
            return digits;
        }
        return trimmed.toLowerCase(Locale.US);
    }
}
