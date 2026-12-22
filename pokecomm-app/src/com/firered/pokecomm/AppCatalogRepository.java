package com.firered.pokecomm;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.LruCache;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads all launchable apps on the Samsung Galaxy S24 Ultra via PackageManager,
 * automatically substituting our 24 custom Gen 1 Pokémon FireRed icons (including
 * Facebook/Squirtle, YouTube/Charizard, Messenger/Pikachu, ChatGPT/Alakazam,
 * Gemini/Mew, GCash/Meowth, Phone, Camera, Messages, Contacts, etc.).
 */
public final class AppCatalogRepository {

    public static final class AppEntry {
        public String label;
        public String packageName;
        public String className;
        public int customIconResId; // 0 if using system icon
        public boolean isCustomThemed;

        public String firstLetter() {
            if (TextUtils.isEmpty(label)) return "#";
            char ch = Character.toUpperCase(label.trim().charAt(0));
            if (ch >= 'A' && ch <= 'Z') return String.valueOf(ch);
            return "#";
        }
    }

    private static final Map<String, Integer> PACKAGE_ICON_MAP = new HashMap<>();
    private static final LruCache<String, Bitmap> ICON_CACHE = new LruCache<>(160);
    private static List<AppEntry> cachedApps = null;

    static {
        // Core S24 Ultra & Android apps -> Custom Gen 1 FireRed HD Icons
        PACKAGE_ICON_MAP.put("com.samsung.android.dialer", R.drawable.ic_fr_phone);
        PACKAGE_ICON_MAP.put("com.android.dialer", R.drawable.ic_fr_phone);
        PACKAGE_ICON_MAP.put("com.google.android.dialer", R.drawable.ic_fr_phone);

        PACKAGE_ICON_MAP.put("com.samsung.android.messaging", R.drawable.ic_fr_messages);
        PACKAGE_ICON_MAP.put("com.google.android.apps.messaging", R.drawable.ic_fr_messages);

        PACKAGE_ICON_MAP.put("com.sec.android.app.camera", R.drawable.ic_fr_camera);
        PACKAGE_ICON_MAP.put("com.google.android.GoogleCamera", R.drawable.ic_fr_camera);

        PACKAGE_ICON_MAP.put("com.sec.android.gallery3d", R.drawable.ic_fr_gallery);
        PACKAGE_ICON_MAP.put("com.google.android.apps.photos", R.drawable.ic_fr_gallery);

        PACKAGE_ICON_MAP.put("com.android.settings", R.drawable.ic_fr_settings);

        PACKAGE_ICON_MAP.put("com.sec.android.app.clockpackage", R.drawable.ic_fr_clock);
        PACKAGE_ICON_MAP.put("com.google.android.deskclock", R.drawable.ic_fr_clock);

        PACKAGE_ICON_MAP.put("com.samsung.android.calendar", R.drawable.ic_fr_calendar);
        PACKAGE_ICON_MAP.put("com.google.android.calendar", R.drawable.ic_fr_calendar);

        PACKAGE_ICON_MAP.put("com.sec.android.app.myfiles", R.drawable.ic_fr_my_files);
        PACKAGE_ICON_MAP.put("com.google.android.apps.nbu.files", R.drawable.ic_fr_my_files);

        PACKAGE_ICON_MAP.put("com.sec.android.app.sbrowser", R.drawable.ic_fr_browser);
        PACKAGE_ICON_MAP.put("com.android.chrome", R.drawable.ic_fr_chrome);
        PACKAGE_ICON_MAP.put("com.chrome.beta", R.drawable.ic_fr_chrome);
        PACKAGE_ICON_MAP.put("com.chrome.dev", R.drawable.ic_fr_chrome);

        PACKAGE_ICON_MAP.put("com.android.vending", R.drawable.ic_fr_play_store);
        PACKAGE_ICON_MAP.put("com.sec.android.app.samsungapps", R.drawable.ic_fr_play_store);

        PACKAGE_ICON_MAP.put("com.sec.android.app.popupcalculator", R.drawable.ic_fr_calculator);
        PACKAGE_ICON_MAP.put("com.google.android.calculator", R.drawable.ic_fr_calculator);

        PACKAGE_ICON_MAP.put("com.samsung.android.app.contacts", R.drawable.ic_fr_contacts);
        PACKAGE_ICON_MAP.put("com.google.android.contacts", R.drawable.ic_fr_contacts);

        PACKAGE_ICON_MAP.put("com.samsung.android.app.notes", R.drawable.ic_fr_samsung_notes);
        PACKAGE_ICON_MAP.put("com.google.android.keep", R.drawable.ic_fr_samsung_notes);

        PACKAGE_ICON_MAP.put("com.sec.android.daemonapp", R.drawable.ic_fr_weather);
        PACKAGE_ICON_MAP.put("com.samsung.android.weather", R.drawable.ic_fr_weather);

        PACKAGE_ICON_MAP.put("com.sec.android.app.music", R.drawable.ic_fr_music);
        PACKAGE_ICON_MAP.put("com.google.android.apps.youtube.music", R.drawable.ic_fr_music);

        PACKAGE_ICON_MAP.put("com.google.android.apps.maps", R.drawable.ic_fr_maps);
        PACKAGE_ICON_MAP.put("com.samsung.android.lool", R.drawable.ic_fr_battery);
        PACKAGE_ICON_MAP.put("com.digibites.accubattery", R.drawable.ic_fr_battery);

        // 6 Custom Gen 1 Social, AI & Wallet Icons
        PACKAGE_ICON_MAP.put("com.facebook.katana", R.drawable.ic_fr_facebook);
        PACKAGE_ICON_MAP.put("com.facebook.lite", R.drawable.ic_fr_facebook);

        PACKAGE_ICON_MAP.put("com.google.android.youtube", R.drawable.ic_fr_youtube);

        PACKAGE_ICON_MAP.put("com.facebook.orca", R.drawable.ic_fr_messenger);
        PACKAGE_ICON_MAP.put("com.facebook.mlite", R.drawable.ic_fr_messenger);

        PACKAGE_ICON_MAP.put("com.openai.chatgpt", R.drawable.ic_fr_chatgpt);

        PACKAGE_ICON_MAP.put("com.google.android.apps.bard", R.drawable.ic_fr_gemini);
        PACKAGE_ICON_MAP.put("com.google.android.googlequicksearchbox", R.drawable.ic_fr_browser);

        PACKAGE_ICON_MAP.put("com.globe.gcash.android", R.drawable.ic_fr_gcash);

        // 6 New Custom Pokémon Icons (TikTok/Bulbasaur, Gmail/Squirtle, X/Greninja, Fili TV/Totodile, Airbnb/Pidgey, Chrome/Poliwhirl)
        PACKAGE_ICON_MAP.put("com.zhiliaoapp.musically", R.drawable.ic_fr_tiktok);
        PACKAGE_ICON_MAP.put("com.ss.android.ugc.trill", R.drawable.ic_fr_tiktok);
        PACKAGE_ICON_MAP.put("com.zhiliaoapp.musically.go", R.drawable.ic_fr_tiktok);

        PACKAGE_ICON_MAP.put("com.google.android.gm", R.drawable.ic_fr_gmail);

        PACKAGE_ICON_MAP.put("com.twitter.android", R.drawable.ic_fr_x);

        PACKAGE_ICON_MAP.put("com.filitv.mobile", R.drawable.ic_fr_fili_tv);
        PACKAGE_ICON_MAP.put("com.filitv.app", R.drawable.ic_fr_fili_tv);
        PACKAGE_ICON_MAP.put("com.playfilitv.app", R.drawable.ic_fr_fili_tv);
        PACKAGE_ICON_MAP.put("com.fili.tv", R.drawable.ic_fr_fili_tv);

        PACKAGE_ICON_MAP.put("com.airbnb.android", R.drawable.ic_fr_airbnb);
    }

    public static synchronized void invalidateCache() {
        cachedApps = null;
    }

    public static int resolveCustomIcon(String pkgName, String className) {
        return resolveCustomIcon(pkgName, className, null);
    }

    public static int resolveCustomIcon(String pkgName, String className, String label) {
        if ("com.firered.pokecomm".equals(pkgName)) {
            if (className != null && className.contains("ThemeSetupActivity")) return R.drawable.ic_fr_settings;
            if (className != null && className.contains("ContactsLauncherActivity")) return R.drawable.ic_fr_contacts;
            return R.drawable.ic_fr_messages;
        }
        Integer res = PACKAGE_ICON_MAP.get(pkgName);
        if (res != null) return res;

        // Smart label-based fallback for sideloaded apps (like Fili TV Mobile) with custom package IDs
        if (!TextUtils.isEmpty(label)) {
            String low = label.trim().toLowerCase(Locale.US);
            if (low.contains("fili tv") || low.contains("filitv")) return R.drawable.ic_fr_fili_tv;
            if (low.equals("tiktok") || low.contains("tiktok lite")) return R.drawable.ic_fr_tiktok;
            if (low.equals("gmail")) return R.drawable.ic_fr_gmail;
            if (low.equals("x") || low.equals("twitter")) return R.drawable.ic_fr_x;
            if (low.equals("airbnb")) return R.drawable.ic_fr_airbnb;
            if (low.equals("chrome")) return R.drawable.ic_fr_chrome;
        }
        if (pkgName != null) {
            String pl = pkgName.toLowerCase(Locale.US);
            if (pl.contains("filitv") || pl.contains("fili.tv")) return R.drawable.ic_fr_fili_tv;
        }
        return 0;
    }

    public static synchronized List<AppEntry> loadAllApps(Context ctx, boolean forceRefresh) {
        if (!forceRefresh && cachedApps != null && !cachedApps.isEmpty()) {
            return new ArrayList<>(cachedApps);
        }

        PackageManager pm = ctx.getPackageManager();
        Intent queryIntent = new Intent(Intent.ACTION_MAIN);
        queryIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(queryIntent, 0);
        List<AppEntry> out = new ArrayList<>();

        if (resolved != null) {
            for (ResolveInfo ri : resolved) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                String cls = ri.activityInfo.name;
                // Don't list our own FireRedHomeActivity inside the drawer
                if (cls != null && cls.endsWith("FireRedHomeActivity")) continue;

                CharSequence lblSeq = ri.loadLabel(pm);
                String lbl = lblSeq == null ? pkg : lblSeq.toString().trim();
                if (lbl.isEmpty()) lbl = pkg;

                AppEntry e = new AppEntry();
                e.label = lbl;
                e.packageName = pkg;
                e.className = cls;
                e.customIconResId = resolveCustomIcon(pkg, cls, lbl);
                e.isCustomThemed = e.customIconResId != 0;
                out.add(e);
            }
        }

        Collections.sort(out, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.toLowerCase(Locale.US).compareTo(b.label.toLowerCase(Locale.US));
            }
        });

        cachedApps = out;
        return new ArrayList<>(out);
    }

    public static Bitmap loadAppIconBitmap(Context ctx, AppEntry entry, int pxSize) {
        String key = entry.packageName + "/" + entry.className + "@" + pxSize;
        Bitmap cached = ICON_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) return cached;

        Bitmap result = null;
        try {
            if (entry.customIconResId != 0) {
                Drawable d = ctx.getDrawable(entry.customIconResId);
                result = drawableToBitmap(d, pxSize);
            } else {
                PackageManager pm = ctx.getPackageManager();
                Drawable d = pm.getActivityIcon(new ComponentName(entry.packageName, entry.className));
                result = drawableToBitmap(d, pxSize);
            }
        } catch (Throwable ignored) {
        }

        if (result != null) {
            ICON_CACHE.put(key, result);
        }
        return result;
    }

    public static void launchApp(Context ctx, AppEntry entry) {
        try {
            Intent launch = new Intent(Intent.ACTION_MAIN);
            launch.addCategory(Intent.CATEGORY_LAUNCHER);
            launch.setComponent(new ComponentName(entry.packageName, entry.className));
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(launch);
        } catch (Throwable ignored) {
            try {
                Intent fallback = ctx.getPackageManager().getLaunchIntentForPackage(entry.packageName);
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(fallback);
                }
            } catch (Throwable ignored2) {
            }
        }
    }

    private static Bitmap drawableToBitmap(Drawable drawable, int pxSize) {
        if (drawable == null) return null;
        if (drawable instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) drawable).getBitmap();
            if (b != null && !b.isRecycled()) {
                return Bitmap.createScaledBitmap(b, pxSize, pxSize, true);
            }
        }
        Bitmap bmp = Bitmap.createBitmap(pxSize, pxSize, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        drawable.setBounds(0, 0, pxSize, pxSize);
        drawable.draw(c);
        return bmp;
    }
}
