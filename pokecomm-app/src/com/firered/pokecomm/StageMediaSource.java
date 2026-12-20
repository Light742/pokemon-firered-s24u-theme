package com.firered.pokecomm;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/**
 * Dual-state media resolver & preferences for the Charmander Evolution Live Wallpaper
 * and Charging Screensaver.
 *
 * Asset resolution priority per state ("charging" vs "idle"):
 *   1. User-imported custom file in filesDir/stages/<stage>_<state>.(mp4|webp|gif|png|jpg)
 *   2. User-imported single fallback in filesDir/stages/<stage>.(mp4|webp|gif|png|jpg)
 *   3. APK asset in assets/stages/<stage>_<state>.(mp4|webp|gif|png|jpg) or <stage>.(...)
 *   4. Bundled flat HD artwork assets/lwp_<stage>_<state>.jpg (guaranteed present, zero backslash issues)
 */
public final class StageMediaSource {

    public static final int STAGE_COUNT = 4;
    public static final int KIND_IMAGE = 0; // Static PNG/JPG -> GL_TEXTURE_2D
    public static final int KIND_ANIM  = 1; // Animated WebP/GIF -> GL_TEXTURE_2D (ImageDecoder API 28+)
    public static final int KIND_VIDEO = 2; // Looping MP4 -> GL_TEXTURE_EXTERNAL_OES (MediaPlayer)

    private static final String PREF_NAME = "lwp_evo_prefs";
    private static final String[] EXTS = { "mp4", "webp", "gif", "png", "jpg" };

    public static final String[] STAGE_KEYS = {
        "charmander", "charmeleon", "charizard", "mega_charizard_x"
    };
    public static final String[] STAGE_NAMES = {
        "CHARMANDER", "CHARMELEON", "CHARIZARD", "MEGA CHARIZARD X"
    };
    public static final float[] BASE_SCALES = { 0.65f, 0.85f, 1.05f, 1.25f };
    public static final int[] AURA_COLORS = {
        0xFFFF6B00, // Charmander orange
        0xFFFF3B00, // Charmeleon crimson-orange
        0xFFFF5500, // Charizard intense orange
        0xFF00AAFF  // Mega Charizard X electric blue
    };
    public static final boolean[] IS_BLUE_PLASMA = { false, false, false, true };

    // Pre-calibrated directly to the 4 uploaded 9:16 artworks (verified visually!)
    public static final float[] DEFAULT_TAIL_X = { 0.285f, 0.275f, 0.205f, 0.145f };
    public static final float[] DEFAULT_TAIL_Y = { 0.585f, 0.555f, 0.575f, 0.560f };

    public static final class ResolvedMedia {
        public final boolean isFile; // true = File on disk, false = APK asset
        public final String path;    // absolute path or asset path
        public final int kind;
        public final boolean isStateSpecific;

        public ResolvedMedia(boolean isFile, String path, int kind, boolean isStateSpecific) {
            this.isFile = isFile;
            this.path = path;
            this.kind = kind;
            this.isStateSpecific = isStateSpecific;
        }

        public String uniqueKey() {
            return (isFile ? "F:" : "A:") + path;
        }
    }

    private StageMediaSource() {}

    public static File getUserStagesDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "stages");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static int kindForExt(String ext) {
        String e = ext.toLowerCase(Locale.US);
        if ("mp4".equals(e)) return KIND_VIDEO;
        if ("webp".equals(e) || "gif".equals(e)) return KIND_ANIM;
        return KIND_IMAGE;
    }

    private static boolean assetExists(AssetManager am, String assetPath) {
        InputStream is = null;
        try {
            is = am.open(assetPath);
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (is != null) try { is.close(); } catch (Throwable ignored) {}
        }
    }

    public static boolean hasCustomChargingVideo(Context ctx, int stage) {
        if (stage < 0 || stage >= STAGE_COUNT) return false;
        String key = STAGE_KEYS[stage];
        File dir = getUserStagesDir(ctx);
        if (new File(dir, key + "_charging.mp4").exists()) return true;
        if (assetExists(ctx.getAssets(), "stages/" + key + "_charging.mp4")) return true;
        return assetExists(ctx.getAssets(), "lwp_" + key + "_charging.mp4");
    }

    public static ResolvedMedia resolve(Context ctx, int stage, boolean isCharging) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        String key = STAGE_KEYS[s];
        String state = isCharging ? "charging" : "idle";
        File userDir = getUserStagesDir(ctx);
        AssetManager am = ctx.getAssets();

        // 1. User-imported state-specific file
        for (String ext : EXTS) {
            File f = new File(userDir, key + "_" + state + "." + ext);
            if (f.exists() && f.length() > 0) {
                return new ResolvedMedia(true, f.getAbsolutePath(), kindForExt(ext), true);
            }
        }
        // 2. User-imported single fallback file
        for (String ext : EXTS) {
            File f = new File(userDir, key + "." + ext);
            if (f.exists() && f.length() > 0) {
                return new ResolvedMedia(true, f.getAbsolutePath(), kindForExt(ext), false);
            }
        }
        // 3. APK assets/stages/ state-specific or single fallback
        for (String ext : EXTS) {
            String ap = "stages/" + key + "_" + state + "." + ext;
            if (assetExists(am, ap)) {
                return new ResolvedMedia(false, ap, kindForExt(ext), true);
            }
        }
        for (String ext : EXTS) {
            String ap = "stages/" + key + "." + ext;
            if (assetExists(am, ap)) {
                return new ResolvedMedia(false, ap, kindForExt(ext), false);
            }
        }
        // 4. Guaranteed built-in flat HD looping MP4s (idle & luminous-aura charging pairs!)
        String builtInMp4 = "lwp_" + key + "_" + state + ".mp4";
        if (assetExists(am, builtInMp4)) {
            return new ResolvedMedia(false, builtInMp4, KIND_VIDEO, true);
        }
        String fallbackMp4 = "lwp_" + key + "_idle.mp4";
        if (assetExists(am, fallbackMp4)) {
            return new ResolvedMedia(false, fallbackMp4, KIND_VIDEO, false);
        }
        String builtIn = "lwp_" + key + "_" + state + ".jpg";
        if (assetExists(am, builtIn)) {
            return new ResolvedMedia(false, builtIn, KIND_IMAGE, true);
        }
        return new ResolvedMedia(false, "lwp_" + key + "_idle.jpg", KIND_IMAGE, false);
    }

    public static void clearCustomStage(Context ctx, int stage) {
        if (stage < 0 || stage >= STAGE_COUNT) return;
        String key = STAGE_KEYS[stage];
        File dir = getUserStagesDir(ctx);
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            String n = f.getName();
            if (n.startsWith(key + "_") || n.startsWith(key + ".")) {
                f.delete();
            }
        }
    }

    public static boolean copyStreamToUserStage(Context ctx, InputStream in, int stage, boolean isCharging, String ext) {
        if (stage < 0 || stage >= STAGE_COUNT || in == null) return false;
        String key = STAGE_KEYS[stage];
        String state = isCharging ? "charging" : "idle";
        File dir = getUserStagesDir(ctx);
        // Remove previous files for this exact stage+state slot so new format wins immediately
        for (String e : EXTS) {
            File old = new File(dir, key + "_" + state + "." + e);
            if (old.exists()) old.delete();
        }
        File out = new File(dir, key + "_" + state + "." + ext.toLowerCase(Locale.US));
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.flush();
            return out.length() > 0;
        } catch (Throwable ignored) {
            if (out.exists()) out.delete();
            return false;
        } finally {
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    // ---- SharedPreferences: tail coordinates, HUD, procedural flame, thresholds ----

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static float getTailX(Context ctx, int stage) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        return prefs(ctx).getFloat("tail_x_" + s, DEFAULT_TAIL_X[s]);
    }

    public static float getTailY(Context ctx, int stage) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        return prefs(ctx).getFloat("tail_y_" + s, DEFAULT_TAIL_Y[s]);
    }

    public static void setTailPos(Context ctx, int stage, float nx, float ny) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        float cx = Math.max(0.02f, Math.min(0.98f, nx));
        float cy = Math.max(0.02f, Math.min(0.98f, ny));
        prefs(ctx).edit().putFloat("tail_x_" + s, cx).putFloat("tail_y_" + s, cy).apply();
    }

    public static void resetTailPos(Context ctx, int stage) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        prefs(ctx).edit().remove("tail_x_" + s).remove("tail_y_" + s).apply();
    }

    public static boolean isProceduralFlameEnabled(Context ctx, int stage) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        SharedPreferences p = prefs(ctx);
        String key = "proc_flame_" + s;
        if (p.contains(key)) return p.getBoolean(key, true);
        // Smart default: auto-disable when a custom _charging.mp4 (baked flame!) is present
        return !hasCustomChargingVideo(ctx, s);
    }

    public static void setProceduralFlameEnabled(Context ctx, int stage, boolean enabled) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        prefs(ctx).edit().putBoolean("proc_flame_" + s, enabled).apply();
    }

    public static boolean showHudOnLiveWallpaper(Context ctx) {
        return prefs(ctx).getBoolean("hud_on_lwp", false);
    }

    public static void setShowHudOnLiveWallpaper(Context ctx, boolean show) {
        prefs(ctx).edit().putBoolean("hud_on_lwp", show).apply();
    }

    /** false = 0-29/30-59/60-89/90-100% (default), true = 0-25/26-50/51-80/81-100% */
    public static boolean useArtMatchedThresholds(Context ctx) {
        return prefs(ctx).getBoolean("alt_thresholds", false);
    }

    public static void setUseArtMatchedThresholds(Context ctx, boolean alt) {
        prefs(ctx).edit().putBoolean("alt_thresholds", alt).apply();
    }

    public static int resolveStage(Context ctx, int level) {
        int lv = Math.max(0, Math.min(100, level));
        if (useArtMatchedThresholds(ctx)) {
            if (lv <= 25) return 0;
            if (lv <= 50) return 1;
            if (lv <= 80) return 2;
            return 3;
        }
        if (lv <= 29) return 0;
        if (lv <= 59) return 1;
        if (lv <= 89) return 2;
        return 3;
    }
}
