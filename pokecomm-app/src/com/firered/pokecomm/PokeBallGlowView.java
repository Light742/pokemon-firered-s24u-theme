package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * Real-time GPU-friendly Poké Ball Glow Shader overlay aligned to wall_homescreen_amoled.jpg.
 * Replaces Samsung One UI Home's default fade-out when swiping up:
 *   p = 0.00 -> subtle breathing idle core pulse
 *   p = 0.00..0.30 -> center button wakes up with crimson-amber glow
 *   p = 0.30..0.70 -> expanding radiant aura + glowing equator ring + rising fire embers
 *   p = 0.70..1.00 -> dramatic FireRed Gold bloom crystallizing into the App List Drawer
 */
public final class PokeBallGlowView extends View {

    private float progress = 0f; // 0.0 (home) -> 1.0 (drawer open)
    private float idlePhase = 0f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static final int EMBER_COUNT = 24;
    private final float[] emberX = new float[EMBER_COUNT];
    private final float[] emberSeedY = new float[EMBER_COUNT];
    private final float[] emberSize = new float[EMBER_COUNT];
    private final float[] emberSpeed = new float[EMBER_COUNT];

    public PokeBallGlowView(Context ctx) {
        super(ctx);
        for (int i = 0; i < EMBER_COUNT; i++) {
            float t = (i * 0.6180339f) % 1f;
            emberX[i] = 0.14f + t * 0.72f;
            emberSeedY[i] = ((i * 0.371f) % 1f);
            emberSize[i] = 2.0f + (i % 4) * 1.15f;
            emberSpeed[i] = 0.45f + (i % 5) * 0.18f;
        }
    }

    public void setGlowProgress(float p) {
        float clamped = Math.max(0f, Math.min(1f, p));
        if (Math.abs(clamped - progress) > 0.002f) {
            progress = clamped;
            invalidate();
        }
    }

    public float getGlowProgress() {
        return progress;
    }

    public void setIdlePhase(float phase) {
        idlePhase = phase;
        if (progress < 0.05f) invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        // Measured pixel-accurately from emulator screenshot of wall_homescreen_amoled.jpg
        float cx = w * 0.50f;
        float cy = h * 0.491f;
        float ballR = w * 0.308f;

        float breath = (float) (0.5 + 0.5 * Math.sin(idlePhase));
        float p = progress;

        // 1. Ambient atmospheric crimson darkening + glow bed rising smoothly with swipe progress
        float bgDim = p * 0.72f;
        if (bgDim > 0.005f) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(argb(bgDim, 0x09, 0x07, 0x0D));
            c.drawRect(0, 0, w, h, paint);
        }

        // 2. Massive outer radial crimson-orange energy bloom
        float outerAlpha = 0.10f * breath + p * 0.68f;
        float outerR = ballR * (1.15f + p * 2.15f);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(
            cx, cy, outerR,
            new int[] {
                argb(Math.min(0.95f, outerAlpha * 0.95f), 0xFF, 0xB7, 0x03),
                argb(Math.min(0.85f, outerAlpha * 0.80f), 0xFF, 0x47, 0x1A),
                argb(Math.min(0.55f, outerAlpha * 0.45f), 0xB8, 0x15, 0x20),
                0x00000000
            },
            new float[] { 0f, 0.28f, 0.58f, 1f },
            Shader.TileMode.CLAMP
        ));
        c.drawCircle(cx, cy, outerR, paint);
        paint.setShader(null);

        // Hide horizontal seam when idle so wallpaper looks pure; ignite softly as user swipes up!
        if (p > 0.01f) {
            float barAlpha = Math.min(1f, p * 1.4f) * 0.90f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((4f + p * 10f) * d);
            paint.setColor(argb(barAlpha * 0.55f, 0xFF, 0x55, 0x18));
            c.drawLine(cx - ballR * 0.98f, cy, cx + ballR * 0.98f, cy, paint);
            paint.setStrokeWidth((1.5f + p * 3.5f) * d);
            paint.setColor(argb(barAlpha, 0xFF, 0xD8, 0x66));
            c.drawLine(cx - ballR * 0.96f, cy, cx + ballR * 0.96f, cy, paint);
        }

        // 4. Expanding outer Poké Ball halo rings
        paint.setStrokeWidth((2.0f + p * 6.0f) * d);
        paint.setColor(argb(0.14f * breath + p * 0.82f, 0xFF, 0x6B, 0x1A));
        c.drawCircle(cx, cy, ballR * (1.0f + p * 0.14f), paint);

        paint.setStrokeWidth((1.2f + p * 2.5f) * d);
        paint.setColor(argb(p * 0.90f, 0xFF, 0xD0, 0x36));
        c.drawCircle(cx, cy, ballR * (1.0f + p * 0.02f), paint);

        if (p > 0.25f) {
            float wave = (p - 0.25f) / 0.75f;
            paint.setStrokeWidth((1.5f + (1f - wave) * 3f) * d);
            paint.setColor(argb((1f - wave) * 0.65f, 0xFF, 0xD8, 0x7A));
            c.drawCircle(cx, cy, ballR * (1.0f + wave * 0.95f), paint);
        }

        // 5. Center Poké Ball Core Button Ignition Flare
        float coreR = ballR * (0.20f + p * 0.24f);
        float coreAlpha = 0.18f * breath + p * 0.82f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(
            cx, cy, coreR,
            new int[] {
                argb(Math.min(1f, coreAlpha), 0xFF, 0xFA, 0xDD),
                argb(Math.min(0.95f, coreAlpha * 0.88f), 0xFF, 0xB7, 0x03),
                argb(Math.min(0.50f, coreAlpha * 0.45f), 0xE6, 0x39, 0x46),
                0x00000000
            },
            new float[] { 0f, 0.35f, 0.70f, 1f },
            Shader.TileMode.CLAMP
        ));
        c.drawCircle(cx, cy, coreR, paint);
        paint.setShader(null);

        // 6. Rising FireRed Ember Particles driven by swipe progress
        if (p > 0.06f) {
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < EMBER_COUNT; i++) {
                float ex = emberX[i] * w;
                float travel = p * emberSpeed[i] * 0.55f;
                float ey = (0.88f - ((emberSeedY[i] * 0.55f + travel) % 0.82f)) * h;
                float eAlpha = p * (0.35f + 0.55f * (1f - (ey / h)));
                int col = (i % 3 == 0)
                    ? argb(eAlpha, 0xFF, 0xE0, 0x72)
                    : argb(eAlpha, 0xFF, 0x6B, 0x1A);
                paint.setColor(col);
                c.drawCircle(ex, ey, emberSize[i] * d * (0.65f + p * 0.65f), paint);
            }
        }
    }

    private static int argb(float alpha01, int r, int g, int b) {
        int a = Math.max(0, Math.min(255, Math.round(alpha01 * 255f)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
