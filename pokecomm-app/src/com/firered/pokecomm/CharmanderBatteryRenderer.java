package com.firered.pokecomm;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;

/**
 * Renders:
 *  1) Vivid full-color HD Charmander holding the horizontal FireRed battery (for the Notification Shade & Setup Preview)
 *  2) Crisp alpha-masked Status/Notification Bar icons (live % + horizontal battery bar, or Charmander silhouette)
 */
public final class CharmanderBatteryRenderer {

    public static final int ICON_STYLE_NUM_BAR = 0;      // Crisp live % + horizontal battery bar + flame spark
    public static final int ICON_STYLE_CHARMANDER = 1;   // Iconic Charmander chibi + horizontal battery silhouette

    public static int getLiveBatteryLevel(Context ctx) {
        try {
            BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                int cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (cap >= 0 && cap <= 100) return cap;
            }
        } catch (Throwable ignored) {
        }
        Intent sticky = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) {
            int level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, 100);
            int scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (scale > 0) return Math.max(0, Math.min(100, (level * 100) / scale));
        }
        return 100;
    }

    public static boolean isCharging(Context ctx) {
        Intent sticky = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) {
            int status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        }
        return false;
    }

    public static float getTemperatureC(Context ctx) {
        Intent sticky = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) {
            int tenths = sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300);
            return tenths / 10f;
        }
        return 30.0f;
    }

    /**
     * Full-color HD Charmander holding horizontal battery with vivid glowing FireRed lava bars & live %.
     */
    public static Bitmap renderFullColorBattery(Context ctx, int level, boolean charging) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        Bitmap base = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.ic_fr_battery_blank, opts);
        if (base == null) return null;

        int w = base.getWidth();
        int h = base.getHeight();
        float sx = w / 512f;
        float sy = h / 512f;

        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(base, 0f, 0f, null);
        base.recycle();

        float winL = 113f * sx;
        float winT = 289f * sy;
        float winR = 255f * sx;
        float winB = 340f * sy;
        float winW = winR - winL;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);

        // Clean dark obsidian screen backing so the glowing FireRed bars pop vividly
        p.setColor(0xFF140F18);
        c.drawRoundRect(new RectF(winL, winT, winR, winB), 6f * sx, 6f * sy, p);

        int segments = 5;
        float gap = 3.5f * sx;
        float pad = 4f * sx;
        float innerW = winW - pad * 2f;
        float segW = (innerW - gap * (segments - 1)) / segments;
        float segT = winT + pad;
        float segB = winB - pad;
        float corner = 4f * sx;

        // Unfilled dark slots
        p.setColor(0xFF2B2230);
        for (int i = 0; i < segments; i++) {
            float sl = winL + pad + i * (segW + gap);
            c.drawRoundRect(new RectF(sl, segT, sl + segW, segB), corner, corner, p);
        }

        // Vivid FireRed lava gradient fill across active horizontal segments
        float exactSegs = (Math.max(0, Math.min(100, level)) / 100f) * segments;
        int cStart = 0xFFFF2424;
        int cMid   = (level <= 20) ? 0xFFFF4D1A : 0xFFFF7A00;
        int cEnd   = (level <= 20) ? 0xFFFF7A1A : 0xFFFFD819;

        p.setShader(new LinearGradient(
            winL + pad, segT, winR - pad, segB,
            new int[] { cStart, cMid, cEnd },
            new float[] { 0f, 0.5f, 1f },
            Shader.TileMode.CLAMP
        ));

        for (int i = 0; i < segments; i++) {
            float frac = Math.max(0f, Math.min(1f, exactSegs - i));
            if (frac <= 0.02f) continue;
            float sl = winL + pad + i * (segW + gap);
            float sr = sl + segW * frac;
            c.drawRoundRect(new RectF(sl, segT, sr, segB), corner, corner, p);
        }
        p.setShader(null);

        // Crisp subtle top glass gleam
        p.setColor(0x40FFFFFF);
        c.drawRoundRect(new RectF(winL + pad, segT, winR - pad, segT + (segB - segT) * 0.28f), corner, corner, p);

        // Bold high-contrast outlined live percentage
        String label = level + "%" + (charging ? "⚡" : "");
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextSize((label.length() >= 5 ? 25f : 30f) * sx);

        Paint.FontMetrics fm = txt.getFontMetrics();
        float cx = (winL + winR) * 0.5f;
        float cy = (winT + winB) * 0.5f - (fm.ascent + fm.descent) * 0.5f;

        txt.setStyle(Paint.Style.STROKE);
        txt.setStrokeWidth(6.2f * sx);
        txt.setStrokeJoin(Paint.Join.ROUND);
        txt.setColor(0xFF1A1018);
        c.drawText(label, cx, cy, txt);

        txt.setStyle(Paint.Style.FILL);
        txt.setColor(Color.WHITE);
        c.drawText(label, cx, cy, txt);

        return out;
    }

    /**
     * Renders the cute HD Peeking Charmander Status Bar Battery (320x236 aspect)
     * designed to sit directly over Samsung One UI 7's top-right status bar battery pill!
     */
    public static Bitmap renderPeekingStatusBarBattery(Context ctx, int level, boolean charging, boolean maskStockPill, int barTheme) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        Bitmap base = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.status_charmander_peeker, opts);
        if (base == null) return null;

        int w = base.getWidth();   // 320
        int h = base.getHeight();  // 236
        float sx = w / 320f;
        float sy = h / 236f;

        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Optional dark status-bar mask strictly behind the bottom battery capsule so Samsung's stock white pill disappears completely
        if (maskStockPill) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF100F12);
            c.drawRoundRect(new RectF(4f * sx, 102f * sy, 304f * sx, 233f * sy), 24f * sx, 24f * sy, p);
        }

        // Draw Charmander + glossy crimson/gold horizontal battery frame
        c.drawBitmap(base, 0f, 0f, null);

        // Screen window inside 320x236: x=23..278, y=117..215
        float winL = 23f * sx;
        float winT = 117f * sy;
        float winR = 278f * sx;
        float winB = 215f * sy;
        float winW = winR - winL;
        float corner = 12f * sx;

        // Clean dark obsidian screen interior
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF16121A);
        c.drawRoundRect(new RectF(winL, winT, winR, winB), corner, corner, p);

        // Proportional continuous glowing fill bar
        int clamped = Math.max(0, Math.min(100, level));
        float fillW = Math.max(12f * sx, winW * (clamped / 100f));

        int cStart, cEnd;
        if (barTheme == GbaPrefs.BAR_THEME_HP_GREEN) {
            if (clamped <= 20) {
                cStart = 0xFFE52521; cEnd = 0xFFFF6B1A;
            } else if (clamped <= 50) {
                cStart = 0xFFFF8800; cEnd = 0xFFFFD819;
            } else {
                cStart = 0xFF18B848; cEnd = 0xFF74F050;
            }
        } else {
            if (clamped <= 20) {
                cStart = 0xFFD91818; cEnd = 0xFFFF551A;
            } else {
                cStart = 0xFFFF3418; cEnd = 0xFFFFCE22;
            }
        }

        p.setShader(new LinearGradient(
            winL, winT, winL + fillW, winT,
            cStart, cEnd,
            Shader.TileMode.CLAMP
        ));
        c.drawRoundRect(new RectF(winL, winT, winL + fillW, winB), corner, corner, p);
        p.setShader(null);

        // Glossy top specular sheen across the battery meter
        p.setColor(0x44FFFFFF);
        c.drawRoundRect(new RectF(winL, winT, winL + fillW, winT + (winB - winT) * 0.32f), corner, corner, p);

        // Re-stamp Charmander's cute orange paw-tips IN FRONT OF the glowing battery fill for real 3D depth!
        int pyStart = Math.max(0, Math.round(104f * sy));
        int pyEnd   = Math.min(h, Math.round(133f * sy));
        int pxStart = Math.max(0, Math.round(60f * sx));
        int pxEnd   = Math.min(w, Math.round(260f * sx));
        for (int py = pyStart; py < pyEnd; py++) {
            for (int px = pxStart; px < pxEnd; px++) {
                int argb = base.getPixel(px, py);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                if (a > 180 && (r - b) > 65 && g > 55) {
                    out.setPixel(px, py, argb);
                }
            }
        }
        base.recycle();

        // Ultra-crisp bold outlined percentage text (readable even at 26dp status-bar height!)
        String label = clamped + "%" + (charging ? "⚡" : "");
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextSize((label.length() >= 5 ? 52f : 58f) * sx);

        Paint.FontMetrics fm = txt.getFontMetrics();
        float cx = (winL + winR) * 0.5f;
        float cy = (winT + winB) * 0.5f - (fm.ascent + fm.descent) * 0.5f;

        txt.setStyle(Paint.Style.STROKE);
        txt.setStrokeWidth(9.5f * sx);
        txt.setStrokeJoin(Paint.Join.ROUND);
        txt.setColor(0xFF180E14);
        c.drawText(label, cx, cy, txt);

        txt.setStyle(Paint.Style.FILL);
        txt.setColor(Color.WHITE);
        c.drawText(label, cx, cy, txt);

        return out;
    }

    /**
     * Crisp 96x96 monochrome alpha-mask icon rendered directly into the Galaxy S24 Ultra
     * top Notification Bar (Android tints opaque pixels cleanly to match the status bar).
     */
    public static Bitmap renderStatusBarIcon(int level, boolean charging, int style) {
        int size = 96;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(Color.WHITE);
        fill.setStyle(Paint.Style.FILL);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setColor(Color.WHITE);
        stroke.setStyle(Paint.Style.STROKE);

        Paint punch = new Paint(Paint.ANTI_ALIAS_FLAG);
        punch.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));

        if (style == ICON_STYLE_CHARMANDER) {
            // Iconic Charmander head + tail flame above a live horizontal battery bar
            // Charmander chibi head silhouette (top-center-left)
            c.drawCircle(42f, 26f, 20f, fill);
            // Cute eyes punched clear
            c.drawCircle(35f, 24f, 3.8f, punch);
            c.drawCircle(49f, 24f, 3.8f, punch);
            // Happy smile punched clear
            Paint smile = new Paint(Paint.ANTI_ALIAS_FLAG);
            smile.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            smile.setStyle(Paint.Style.STROKE);
            smile.setStrokeWidth(3.2f);
            smile.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(new RectF(34f, 28f, 50f, 39f), 15f, 150f, false, smile);

            // Tail flame teardrop on upper right
            Path flame = new Path();
            flame.moveTo(78f, 8f);
            flame.quadTo(90f, 24f, 84f, 38f);
            flame.quadTo(78f, 46f, 70f, 38f);
            flame.quadTo(66f, 26f, 78f, 8f);
            flame.close();
            c.drawPath(flame, fill);

            // Horizontal battery held across bottom half (with right terminal nub & live fill)
            stroke.setStrokeWidth(5.5f);
            c.drawRoundRect(new RectF(8f, 52f, 80f, 88f), 8f, 8f, stroke);
            c.drawRoundRect(new RectF(82f, 62f, 90f, 78f), 3f, 3f, fill);

            // Proportional live horizontal fill inside battery
            float maxW = 60f;
            float fillW = Math.max(4f, maxW * (Math.max(0, Math.min(100, level)) / 100f));
            c.drawRoundRect(new RectF(14f, 58f, 14f + fillW, 82f), 4f, 4f, fill);
            return bmp;
        }

        // DEFAULT STYLE: Bold live battery % on top + Charmander flame + horizontal live level bar on bottom!
        // Ultra-legible even at 24dp in One UI 7's top notification bar!
        Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
        num.setColor(Color.WHITE);
        num.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        num.setTextAlign(Paint.Align.CENTER);
        String txt = (level >= 100) ? "100" : String.valueOf(level);
        num.setTextSize(level >= 100 ? 42f : 48f);
        c.drawText(txt, charging ? 38f : 42f, 46f, num);

        // Mini Charmander tail flame (or lightning bolt if charging) on upper-right
        Path spark = new Path();
        if (charging) {
            spark.moveTo(84f, 6f);
            spark.lineTo(71f, 28f);
            spark.lineTo(80f, 28f);
            spark.lineTo(73f, 48f);
            spark.lineTo(92f, 22f);
            spark.lineTo(82f, 22f);
            spark.close();
        } else {
            spark.moveTo(83f, 8f);
            spark.quadTo(93f, 24f, 88f, 37f);
            spark.quadTo(82f, 45f, 75f, 37f);
            spark.quadTo(71f, 26f, 83f, 8f);
            spark.close();
        }
        c.drawPath(spark, fill);

        // Crisp horizontal battery capsule across bottom showing live level bar!
        stroke.setStrokeWidth(5.5f);
        c.drawRoundRect(new RectF(6f, 56f, 82f, 88f), 7f, 7f, stroke);
        // Right terminal nub
        c.drawRoundRect(new RectF(84f, 65f, 92f, 79f), 3f, 3f, fill);

        // Live horizontal level fill
        float barMax = 64f;
        float barFill = Math.max(4f, barMax * (Math.max(0, Math.min(100, level)) / 100f));
        c.drawRoundRect(new RectF(12f, 62f, 12f + barFill, 82f), 3.5f, 3.5f, fill);

        return bmp;
    }
}
