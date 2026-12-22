package com.firered.pokecomm;

import android.content.Context;
import android.content.SharedPreferences;

public final class GbaPrefs {
    private static final String PREFS = "pokecomm_firered_prefs";
    public static final int SPEED_INSTANT = 0;
    public static final int SPEED_FAST = 1;
    public static final int SPEED_CLASSIC = 2;

    public static final int FRAME_FIRERED = 0;
    public static final int FRAME_CHARIZARD = 1;
    public static final int FRAME_OLED_DARK = 2;

    public static final int SCENE_PALLET = 0;
    public static final int SCENE_OLED_KANTO = 1;
    public static final int SCENE_MENU_CREAM = 2;

    public static final int BAR_THEME_FIRERED = 0;
    public static final int BAR_THEME_HP_GREEN = 1;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isSfxEnabled(Context c) {
        return sp(c).getBoolean("sfx", true);
    }

    public static void setSfxEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("sfx", v).apply();
    }

    public static int getTextSpeed(Context c) {
        return sp(c).getInt("text_speed", SPEED_FAST);
    }

    public static void setTextSpeed(Context c, int v) {
        sp(c).edit().putInt("text_speed", v).apply();
    }

    public static int getFrameStyle(Context c) {
        return sp(c).getInt("frame_style", FRAME_FIRERED);
    }

    public static void setFrameStyle(Context c, int v) {
        sp(c).edit().putInt("frame_style", v).apply();
    }

    public static int getChatScene(Context c) {
        return sp(c).getInt("chat_scene", SCENE_OLED_KANTO);
    }

    public static void setChatScene(Context c, int v) {
        sp(c).edit().putInt("chat_scene", v).apply();
    }

    public static boolean isDemoMode(Context c) {
        if (!sp(c).contains("demo_mode")) {
            // Auto-default to real S24 SMS mode whenever SMS permission is already granted
            boolean hasSms = c.checkSelfPermission(android.Manifest.permission.READ_SMS)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
            return !hasSms;
        }
        return sp(c).getBoolean("demo_mode", false);
    }

    public static void setDemoMode(Context c, boolean v) {
        sp(c).edit().putBoolean("demo_mode", v).apply();
    }

    public static boolean isNotifBatteryEnabled(Context c) {
        return sp(c).getBoolean("notif_battery_enabled", false);
    }

    public static void setNotifBatteryEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("notif_battery_enabled", v).apply();
    }

    public static int getNotifBatteryStyle(Context c) {
        return sp(c).getInt("notif_battery_style", CharmanderBatteryRenderer.ICON_STYLE_CHARMANDER);
    }

    public static void setNotifBatteryStyle(Context c, int v) {
        sp(c).edit().putInt("notif_battery_style", v).apply();
    }

    // Status Bar Overlay Calibration (defaults measured directly from Galaxy S24 Ultra One UI 7!)
    public static float getOverlayWidthDp(Context c) {
        return sp(c).getFloat("sb_width_dp", 36.0f);
    }

    public static void setOverlayWidthDp(Context c, float v) {
        sp(c).edit().putFloat("sb_width_dp", Math.max(22f, Math.min(64f, v))).apply();
    }

    public static float getOverlayRightDp(Context c) {
        return sp(c).getFloat("sb_right_dp", 10.5f);
    }

    public static void setOverlayRightDp(Context c, float v) {
        sp(c).edit().putFloat("sb_right_dp", Math.max(0f, Math.min(60f, v))).apply();
    }

    public static float getOverlayTopDp(Context c) {
        return sp(c).getFloat("sb_top_dp", 1.0f);
    }

    public static void setOverlayTopDp(Context c, float v) {
        sp(c).edit().putFloat("sb_top_dp", Math.max(-10f, Math.min(30f, v))).apply();
    }

    public static boolean isOverlayMaskStock(Context c) {
        return sp(c).getBoolean("sb_mask_stock", true);
    }

    public static void setOverlayMaskStock(Context c, boolean v) {
        sp(c).edit().putBoolean("sb_mask_stock", v).apply();
    }

    public static int getOverlayBarTheme(Context c) {
        return sp(c).getInt("sb_bar_theme", BAR_THEME_FIRERED);
    }

    public static void setOverlayBarTheme(Context c, int v) {
        sp(c).edit().putInt("sb_bar_theme", v).apply();
    }

    public static void resetOverlayDefaults(Context c) {
        sp(c).edit()
            .putFloat("sb_width_dp", 36.0f)
            .putFloat("sb_right_dp", 10.5f)
            .putFloat("sb_top_dp", 1.0f)
            .putBoolean("sb_mask_stock", true)
            .apply();
    }

    public static String getUpdateJsonUrl(Context c) {
        return sp(c).getString("update_json_url", "");
    }

    public static void setUpdateJsonUrl(Context c, String url) {
        sp(c).edit().putString("update_json_url", url == null ? "" : url.trim()).apply();
    }

    public static long getLastUpdateCheckMs(Context c) {
        return sp(c).getLong("last_update_check_ms", 0L);
    }

    public static void setLastUpdateCheckMs(Context c, long ms) {
        sp(c).edit().putLong("last_update_check_ms", ms).apply();
    }

    // Trainer Profile, Signature & Dual-SIM Preferences
    public static String getTrainerName(Context c) {
        return sp(c).getString("trainer_name", "TRAINER RED");
    }

    public static void setTrainerName(Context c, String name) {
        sp(c).edit().putString("trainer_name", (name == null || name.trim().isEmpty()) ? "TRAINER RED" : name.trim()).apply();
    }

    public static boolean isSignatureEnabled(Context c) {
        return sp(c).getBoolean("sms_sig_enabled", false);
    }

    public static void setSignatureEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("sms_sig_enabled", v).apply();
    }

    public static String getSmsSignature(Context c) {
        return sp(c).getString("sms_sig_text", "— Sent via DEX-OS");
    }

    public static void setSmsSignature(Context c, String s) {
        sp(c).edit().putString("sms_sig_text", s == null ? "" : s.trim()).apply();
    }

    public static int getPreferredSimSubId(Context c) {
        return sp(c).getInt("preferred_sim_sub_id", -1);
    }

    public static void setPreferredSimSubId(Context c, int subId) {
        sp(c).edit().putInt("preferred_sim_sub_id", subId).apply();
    }

    // 6-Slot VIP Party Contacts (slot 0..5 -> "name|number")
    public static String getVipSlotName(Context c, int slot) {
        return sp(c).getString("vip_name_" + slot, "");
    }

    public static String getVipSlotNumber(Context c, int slot) {
        return sp(c).getString("vip_num_" + slot, "");
    }

    public static void setVipSlot(Context c, int slot, String name, String number) {
        sp(c).edit()
            .putString("vip_name_" + slot, name == null ? "" : name.trim())
            .putString("vip_num_" + slot, number == null ? "" : number.trim())
            .apply();
    }

    // Durable Local Sent SMS Store (guarantees outgoing messages persist & update threads immediately
    // even if Pokédex Messenger is not currently set as the Android Default SMS App)
    public static String getLocalSentJson(Context c) {
        return sp(c).getString("local_sent_sms_v1", "[]");
    }

    public static void setLocalSentJson(Context c, String json) {
        sp(c).edit().putString("local_sent_sms_v1", json == null ? "[]" : json).apply();
    }

    // Durable store for newly received SMS so incoming messages appear INSTANTLY at the top
    // of DEX INBOX even before the stock SMS app writes them to Telephony.Sms!
    public static String getLocalIncomingJson(Context c) {
        return sp(c).getString("local_incoming_sms_v1", "[]");
    }

    public static void setLocalIncomingJson(Context c, String json) {
        sp(c).edit().putString("local_incoming_sms_v1", json == null ? "[]" : json).apply();
    }

    // Per-thread local "last read timestamp" so unread badges clear even when not Default SMS App
    public static long getThreadReadTimestamp(Context c, String normAddr) {
        if (normAddr == null || normAddr.isEmpty()) return 0L;
        return sp(c).getLong("read_ts_" + normAddr, 0L);
    }

    public static void setThreadReadTimestamp(Context c, String normAddr, long ts) {
        if (normAddr == null || normAddr.isEmpty()) return;
        sp(c).edit().putLong("read_ts_" + normAddr, ts).apply();
    }

    // Editable Quick Contacts bar (above Inbox & Chat)
    public static boolean isQuickContactsCustomized(Context c) {
        return sp(c).getBoolean("quick_contacts_customized", false);
    }

    public static String getQuickContactsJson(Context c) {
        return sp(c).getString("quick_contacts_v1", "[]");
    }

    public static void saveQuickContactsJson(Context c, String json, boolean customized) {
        sp(c).edit()
            .putString("quick_contacts_v1", json == null ? "[]" : json)
            .putBoolean("quick_contacts_customized", customized)
            .apply();
    }

    // Per-install secret token for verifying PendingIntent carrier callbacks in SmsStatusReceiver
    public static synchronized String getBroadcastToken(Context c) {
        String tok = sp(c).getString("sms_cb_token", "");
        if (tok == null || tok.isEmpty()) {
            tok = Long.toHexString(Double.doubleToLongBits(Math.random())) + "_" + System.currentTimeMillis();
            sp(c).edit().putString("sms_cb_token", tok).apply();
        }
        return tok;
    }

    // FireRed Home Launcher Runner Mode (Option C: Dynamic Evolution default!)
    public static final int RUNNER_DYNAMIC = 0;     // Charmander -> Charmeleon -> Charizard
    public static final int RUNNER_CHARMANDER = 1;
    public static final int RUNNER_CHARIZARD = 2;

    public static int getLauncherRunnerMode(Context c) {
        return sp(c).getInt("launcher_runner_mode", RUNNER_DYNAMIC);
    }

    public static void setLauncherRunnerMode(Context c, int mode) {
        sp(c).edit().putInt("launcher_runner_mode", mode).apply();
    }

    // Route 1 Quick Panel Global Edge Pull Handle (enabled by default!)
    public static boolean isQuickPanelHandleEnabled(Context c) {
        return sp(c).getBoolean("qp_handle_enabled", true);
    }

    public static void setQuickPanelHandleEnabled(Context c, boolean enabled) {
        sp(c).edit().putBoolean("qp_handle_enabled", enabled).apply();
    }

    public static float getQuickPanelHandleTopDp(Context c) {
        return sp(c).getFloat("qp_handle_top_dp", 128f);
    }

    public static void setQuickPanelHandleTopDp(Context c, float dpVal) {
        sp(c).edit().putFloat("qp_handle_top_dp", Math.max(48f, Math.min(480f, dpVal))).apply();
    }

    public static float getQuickPanelHandleHeightDp(Context c) {
        return sp(c).getFloat("qp_handle_height_dp", 96f);
    }

    public static void setQuickPanelHandleHeightDp(Context c, float dpVal) {
        sp(c).edit().putFloat("qp_handle_height_dp", Math.max(56f, Math.min(180f, dpVal))).apply();
    }

    // 0 = left edge, 1 = right edge (default)
    public static int getQuickPanelHandleSide(Context c) {
        return sp(c).getInt("qp_handle_side", 1);
    }

    public static void setQuickPanelHandleSide(Context c, int side) {
        sp(c).edit().putInt("qp_handle_side", side == 0 ? 0 : 1).apply();
    }
}
