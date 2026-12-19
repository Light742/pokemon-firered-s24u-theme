package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * Sleek DEX-OS v5.2 Holographic FireRed Pokédex Emblem badge for Kanto species
 * showing glowing Poké Ball geometry, elemental type aura, and Dex number.
 */
public final class PokedexCrestView extends View {

    private int dexNo = 1;
    private int primaryColor = 0xFFE63946;
    private int secondaryColor = 0xFF38D9F5;
    private String symbol = "🔥";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public PokedexCrestView(Context ctx) {
        super(ctx);
    }

    public void setEntry(int dexNo, int primaryColor, int secondaryColor, String symbol) {
        this.dexNo = dexNo;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor != 0 ? secondaryColor : primaryColor;
        this.symbol = symbol == null ? "★" : symbol;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float r = Math.min(w, h) * 0.5f - 2f * d;

        // Tactical dark radial-like gradient orb tinted with elemental type color
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w, h,
            blendDark(primaryColor, 0.55f), blendDark(secondaryColor, 0.28f), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, paint);
        paint.setShader(null);

        // Subtle tactical Poké Ball equator & center ring watermark
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * d);
        paint.setColor(0x33FFFFFF);
        c.drawLine(cx - r * 0.85f, cy, cx + r * 0.85f, cy, paint);
        c.drawCircle(cx, cy, r * 0.34f, paint);

        // Glowing neon elemental border ring
        paint.setStrokeWidth(2.1f * d);
        paint.setColor(primaryColor);
        c.drawCircle(cx, cy, r, paint);

        // Top type icon & bottom crisp monospace Dex number
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTypeface(Typeface.SANS_SERIF);
        textPaint.setTextSize(r * 0.62f);
        c.drawText(symbol, cx, cy - r * 0.05f, textPaint);

        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(r * 0.42f);
        textPaint.setColor(0xFFEBF6FF);
        String numStr = String.format(java.util.Locale.US, "#%03d", dexNo);
        c.drawText(numStr, cx, cy + r * 0.54f, textPaint);
    }

    private static int blendDark(int color, float factor) {
        int r = Math.round(((color >> 16) & 0xFF) * factor);
        int g = Math.round(((color >> 8) & 0xFF) * factor);
        int b = Math.round((color & 0xFF) * factor);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
