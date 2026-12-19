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
        return sp(c).getBoolean("demo_mode", true);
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
}
