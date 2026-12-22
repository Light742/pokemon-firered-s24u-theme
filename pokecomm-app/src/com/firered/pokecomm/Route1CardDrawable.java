package com.firered.pokecomm;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/**
 * Nostalgic Pokémon FireRed Route 1 RPG App Card & Search Bar Drawable:
 *   - Dark slate-teal glass fill with warm bronze/parchment double border
 *   - Hand-crafted lush green grass tufts along bottom-left & bottom-right corners
 *   - Classic GBA-style gold "HP" label + horizontal green/amber/cyan bar on bottom-right
 *   - Smooth dynamic RED CENTER HIGHLIGHT (0..1) while scrolling through the center slot!
 */
public final class Route1CardDrawable extends Drawable {

    public static final int MODE_CARD = 0;
    public static final int MODE_SEARCH = 1;

    private final int mode;
    private final float d;
    private final float hpFraction;    // 0.25..1.00
    private final int hpColor;         // 0xFF4CD964 green, 0xFFFFB703 amber, 0xFF5CE1FF cyan
    private final boolean isThemed;

    private float redFocus = 0f;       // 0 = idle, 1 = glowing center-row FireRed highlight

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();
    private final RectF innerRect = new RectF();
    private final RectF barRect = new RectF();
    private final Path grassPath = new Path();
    private final Path cursorPath = new Path();

    public Route1CardDrawable(int mode, float density, float hpFraction, boolean isThemed) {
        this.mode = mode;
        this.d = density;
        this.hpFraction = Math.max(0.28f, Math.min(1f, hpFraction));
        this.isThemed = isThemed;
        if (isThemed) {
            this.hpColor = 0xFF52E87A; // Full-power emerald green for custom FireRed icons!
        } else if (hpFraction >= 0.72f) {
            this.hpColor = 0xFF66DE85;
        } else if (hpFraction >= 0.48f) {
            this.hpColor = 0xFFFFC857;
        } else {
            this.hpColor = 0xFFFF8844;
        }
    }

    public void setRedFocus(float focus01) {
        float clamped = Math.max(0f, Math.min(1f, focus01));
        if (Math.abs(clamped - redFocus) > 0.01f) {
            redFocus = clamped;
            invalidateSelf();
        }
    }

    public float getRedFocus() {
        return redFocus;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty()) return;

        float pad = 2f * d;
        float r = (mode == MODE_SEARCH ? 22f : 12f) * d;
        cardRect.set(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad);
        innerRect.set(cardRect.left + 2.2f * d, cardRect.top + 2.2f * d,
                      cardRect.right - 2.2f * d, cardRect.bottom - 2.2f * d);

        if (mode == MODE_SEARCH) {
            drawSearchBar(c, r);
            return;
        }

        // 1. Dark slate-teal RPG panel fill
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(
            cardRect.left, cardRect.top, cardRect.left, cardRect.bottom,
            new int[] { 0xDD1C2A34, 0xEC16222B },
            null, Shader.TileMode.CLAMP
        ));
        c.drawRoundRect(cardRect, r, r, paint);
        paint.setShader(null);

        // 2. Dynamic Fading RED Highlight Wash (brightest when row crosses list center while scrolling!)
        if (redFocus > 0.01f) {
            int alphaCenter = Math.round(redFocus * 128f);
            int alphaEdge = Math.round(redFocus * 38f);
            paint.setShader(new LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                new int[] {
                    (alphaCenter << 24) | 0xFF283B,
                    (Math.round(redFocus * 84f) << 24) | 0xD92B2B,
                    (alphaEdge << 24) | 0x9E1B20
                },
                new float[] { 0f, 0.55f, 1f },
                Shader.TileMode.CLAMP
            ));
            c.drawRoundRect(cardRect, r, r, paint);
            paint.setShader(null);

            // Subtle glowing left FireRed energy strip
            paint.setColor((Math.round(redFocus * 235f) << 24) | 0xFF3B4D);
            c.drawRoundRect(
                new RectF(cardRect.left + 2f * d, cardRect.top + 6f * d, cardRect.left + 5.5f * d, cardRect.bottom - 6f * d),
                2f * d, 2f * d, paint
            );
        }

        // 3. Soft lush green grass tufts sprouting along bottom corners (clipped cleanly inside card!)
        c.save();
        grassPath.reset();
        grassPath.addRoundRect(cardRect, r, r, Path.Direction.CW);
        c.clipPath(grassPath);
        drawGrassTuft(c, cardRect.left + 6f * d, cardRect.bottom, 48f * d, 11f * d, true);
        drawGrassTuft(c, cardRect.right - 74f * d, cardRect.bottom, 70f * d, 10f * d, false);
        c.restore();

        // 4. Classic Pokémon FireRed HP Bar (bottom-right)
        float barW = Math.min(72f * d, cardRect.width() * 0.34f);
        float barH = 6.2f * d;
        float bx1 = cardRect.right - 12f * d;
        float bx0 = bx1 - barW;
        float by1 = cardRect.bottom - 7.5f * d;
        float by0 = by1 - barH;

        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(8.2f * d);
        textPaint.setColor(redFocus > 0.3f ? 0xFFFFEA8A : 0xFFE6C275);
        c.drawText("HP", bx0 - 4f * d, by1 + 0.5f * d, textPaint);

        // Dark frame around HP bar
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF101820);
        barRect.set(bx0 - 1f * d, by0 - 1f * d, bx1 + 1f * d, by1 + 1f * d);
        c.drawRoundRect(barRect, 3.5f * d, 3.5f * d, paint);

        paint.setColor(0xFF2B3945);
        barRect.set(bx0, by0, bx1, by1);
        c.drawRoundRect(barRect, 3f * d, 3f * d, paint);

        float fillEnd = bx0 + barW * hpFraction;
        int topCol = (redFocus > 0.35f) ? 0xFFFF6870 : hpColor;
        paint.setShader(new LinearGradient(
            bx0, by0, Math.max(bx0 + 1f, fillEnd), by0,
            new int[] { isThemed ? 0xFF34D399 : (topCol & 0x00FFFFFF) | 0xFF000000, topCol },
            null, Shader.TileMode.CLAMP
        ));
        barRect.set(bx0, by0, Math.max(bx0 + 4f * d, fillEnd), by1);
        c.drawRoundRect(barRect, 3f * d, 3f * d, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.9f * d);
        paint.setColor(0xAAFFF0C8);
        barRect.set(bx0 - 0.6f * d, by0 - 0.6f * d, bx1 + 0.6f * d, by1 + 0.6f * d);
        c.drawRoundRect(barRect, 3.5f * d, 3.5f * d, paint);

        // 5. Classic GBA FireRed selection cursor "▶" subtly fading in on right when focused!
        if (redFocus > 0.12f) {
            float cy = cardRect.centerY() - 5f * d;
            float cx = cardRect.right - 13f * d;
            cursorPath.reset();
            cursorPath.moveTo(cx - 5f * d, cy - 5.5f * d);
            cursorPath.lineTo(cx + 3f * d, cy);
            cursorPath.lineTo(cx - 5f * d, cy + 5.5f * d);
            cursorPath.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((Math.round(redFocus * 235f) << 24) | 0xFFFF5462);
            c.drawPath(cursorPath, paint);
        }

        // 6. Warm bronze/parchment double border (shifts to glowing FireRed crimson when centered!)
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.0f * d);
        paint.setColor(0x66402B24);
        c.drawRoundRect(innerRect, r - 1.5f * d, r - 1.5f * d, paint);

        int baseBorder = isThemed ? 0xFFE5B594 : 0xFFC5967F;
        int blendedBorder = blendColor(baseBorder, 0xFFFF3B4E, redFocus);
        paint.setStrokeWidth((1.5f + redFocus * 1.1f) * d);
        paint.setColor(blendedBorder);
        c.drawRoundRect(cardRect, r, r, paint);
    }

    private void drawSearchBar(Canvas c, float r) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xD626323C);
        c.drawRoundRect(cardRect, r, r, paint);

        // Grass tufts peeking along bottom-right of search pill
        c.save();
        grassPath.reset();
        grassPath.addRoundRect(cardRect, r, r, Path.Direction.CW);
        c.clipPath(grassPath);
        drawGrassTuft(c, cardRect.right - 78f * d, cardRect.bottom, 64f * d, 9f * d, false);
        c.restore();

        // Tiny grass tuft peeking above top-left corner of search bar
        drawGrassTuft(c, cardRect.left + 12f * d, cardRect.top + 3f * d, 24f * d, 8f * d, true);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.25f * d);
        paint.setColor(0xAA8DA2B5);
        c.drawRoundRect(cardRect, r, r, paint);
    }

    private void drawGrassTuft(Canvas c, float startX, float baseY, float width, float maxH, boolean leftCluster) {
        paint.setStyle(Paint.Style.FILL);
        int[] cols = { 0xCC2C5E36, 0xE6428A48, 0xFF69B557 };
        int blades = Math.max(5, Math.round(width / (7.5f * d)));
        for (int i = 0; i < blades; i++) {
            float fx = i / (float) Math.max(1, blades - 1);
            float bx = startX + fx * width;
            float arch = (float) Math.sin(fx * Math.PI);
            float bh = maxH * (0.38f + 0.62f * arch) * (((i % 3) == 0) ? 1.1f : 0.78f);
            float lean = (leftCluster ? 1f : -1f) * (((i % 2) == 0) ? 2.5f : -2.0f) * d;

            grassPath.reset();
            grassPath.moveTo(bx - 3.6f * d, baseY + 1f * d);
            grassPath.lineTo(bx + lean, baseY - bh);
            grassPath.lineTo(bx + 3.6f * d, baseY + 1f * d);
            grassPath.close();

            paint.setColor(cols[i % cols.length]);
            c.drawPath(grassPath, paint);
        }
    }

    private static int blendColor(int c1, int c2, float t) {
        int a = Math.round(((c1 >>> 24) & 0xFF) * (1f - t) + ((c2 >>> 24) & 0xFF) * t);
        int r = Math.round(((c1 >>> 16) & 0xFF) * (1f - t) + ((c2 >>> 16) & 0xFF) * t);
        int g = Math.round(((c1 >>> 8) & 0xFF) * (1f - t) + ((c2 >>> 8) & 0xFF) * t);
        int b = Math.round((c1 & 0xFF) * (1f - t) + (c2 & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter colorFilter) { paint.setColorFilter(colorFilter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
