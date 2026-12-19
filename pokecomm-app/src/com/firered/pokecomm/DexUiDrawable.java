package com.firered.pokecomm;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * DEX-OS v5.2 Tactical Pokédex UI Drawables for Samsung Galaxy S24 Ultra AMOLED.
 */
public final class DexUiDrawable extends Drawable {

    public static final int TYPE_CRIMSON_HEADER = 0;
    public static final int TYPE_BOTTOM_NAV = 1;
    public static final int TYPE_DEX_CARD = 2;
    public static final int TYPE_INCOMING_BUBBLE = 3;
    public static final int TYPE_OUTGOING_BUBBLE = 4;
    public static final int TYPE_HOLO_CARD = 5;
    public static final int TYPE_SEARCH_BAR = 6;
    public static final int TYPE_TACTICAL_BG = 7;
    public static final int TYPE_AVATAR_RING = 8;
    public static final int TYPE_PILL = 9;

    private final int type;
    private final float d;
    private final int accentColor;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DexUiDrawable(int type, float density) {
        this(type, density, 0xFF38D9F5);
    }

    public DexUiDrawable(int type, float density, int accentColor) {
        this.type = type;
        this.d = density;
        this.accentColor = accentColor;
    }

    private float px(float dp) {
        return dp * d;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float l = b.left, t = b.top, r = b.right, bot = b.bottom;
        RectF rf = new RectF(l, t, r, bot);

        if (type == TYPE_CRIMSON_HEADER) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(l, t, l, bot, 0xFF6B1822, 0xFF3D0E16, Shader.TileMode.CLAMP));
            c.drawRect(rf, paint);
            paint.setShader(null);

            // Subtle tech scanlines
            paint.setColor(0x16000000);
            float step = px(4f);
            for (float y = t; y < bot; y += step * 2f) {
                c.drawRect(l, y, r, Math.min(bot, y + step), paint);
            }
            // Top subtle rim & bottom crimson accent glow line
            paint.setColor(0x55FF6B6B);
            c.drawRect(l, t, r, t + px(1.2f), paint);
            paint.setColor(0xFFD93038);
            c.drawRect(l, bot - px(2f), r, bot, paint);
            return;
        }

        if (type == TYPE_BOTTOM_NAV) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(l, t, l, bot, 0xFF4C1119, 0xFF2E0A10, Shader.TileMode.CLAMP));
            c.drawRect(rf, paint);
            paint.setShader(null);
            paint.setColor(0xFFD93038);
            c.drawRect(l, t, r, t + px(1.5f), paint);
            return;
        }

        if (type == TYPE_TACTICAL_BG) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(l, t, l, bot, 0xFF0A1019, 0xFF0E1622, Shader.TileMode.CLAMP));
            c.drawRect(rf, paint);
            paint.setShader(null);
            // Subtle Pokédex tactical grid lines
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(px(0.8f));
            paint.setColor(0x1638D9F5);
            float grid = px(28f);
            for (float x = l; x < r; x += grid) c.drawLine(x, t, x, bot, paint);
            for (float y = t; y < bot; y += grid) c.drawLine(l, y, r, y, paint);
            return;
        }

        if (type == TYPE_AVATAR_RING) {
            float cx = (l + r) * 0.5f;
            float cy = (t + bot) * 0.5f;
            float rad = Math.min(r - l, bot - t) * 0.5f - px(1.5f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF0E1724);
            c.drawCircle(cx, cy, rad, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(px(2.2f));
            paint.setColor(accentColor);
            c.drawCircle(cx, cy, rad, paint);
            return;
        }

        if (type == TYPE_PILL) {
            float rad = (bot - t) * 0.5f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(accentColor);
            c.drawRoundRect(rf, rad, rad, paint);
            return;
        }

        float inset = px(1f);
        RectF inner = new RectF(l + inset, t + inset, r - inset, bot - inset);
        float rad = px(type == TYPE_SEARCH_BAR ? 18f : 12f);

        int fillColor;
        int strokeColor;
        float strokeW = px(1.2f);

        if (type == TYPE_DEX_CARD) {
            fillColor = 0xEE111B28;
            strokeColor = 0xFF23384E;
        } else if (type == TYPE_INCOMING_BUBBLE) {
            fillColor = 0xF0131F2E;
            strokeColor = 0xFF2C4862;
        } else if (type == TYPE_OUTGOING_BUBBLE) {
            fillColor = 0xF00F2C3B;
            strokeColor = 0xFF38D9F5;
            strokeW = px(1.5f);
        } else if (type == TYPE_HOLO_CARD) {
            fillColor = 0xF20A2232;
            strokeColor = 0xFF38D9F5;
            strokeW = px(1.8f);
        } else {
            // Search bar / Input pill
            fillColor = 0xEE0D1520;
            strokeColor = 0xFF2B4158;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fillColor);
        c.drawRoundRect(inner, rad, rad, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(strokeW);
        paint.setColor(strokeColor);
        c.drawRoundRect(inner, rad, rad, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
