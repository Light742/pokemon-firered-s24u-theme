package com.firered.pokecomm;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * Pixel-crisp Game Boy Advance Pokémon FireRed double-bordered dialogue box,
 * menu card, header bar, and battle command button drawable.
 */
public final class GbaFrameDrawable extends Drawable {
    public static final int TYPE_INCOMING = 0;
    public static final int TYPE_OUTGOING = 1;
    public static final int TYPE_MENU_CARD = 2;
    public static final int TYPE_HEADER = 3;
    public static final int TYPE_BUTTON = 4;

    private final int type;
    private final int frameStyle;
    private final float density;
    private final Paint paint = new Paint();

    public GbaFrameDrawable(int type, int frameStyle, float density) {
        this.type = type;
        this.frameStyle = frameStyle;
        this.density = density;
        this.paint.setAntiAlias(false);
        this.paint.setStyle(Paint.Style.FILL);
    }

    private int px(float dp) {
        return Math.max(1, Math.round(dp * density));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int l = b.left, t = b.top, r = b.right, bot = b.bottom;
        int p = px(2.5f); // Crisp GBA pixel unit

        if (type == TYPE_HEADER) {
            // Iconic FireRed crimson header bar with subtle GBA scanlines & bevel
            paint.setColor(0xFFC83028);
            canvas.drawRect(l, t, r, bot, paint);

            paint.setColor(0x22000000);
            int step = px(4f);
            for (int y = t; y < bot; y += step * 2) {
                canvas.drawRect(l, y, r, Math.min(bot, y + step), paint);
            }

            // Top bright highlight & bottom dark obsidian pixel bar
            paint.setColor(0xFFEF5848);
            canvas.drawRect(l, t, r, t + p, paint);
            paint.setColor(0xFF781818);
            canvas.drawRect(l, bot - p * 2, r, bot - p, paint);
            paint.setColor(0xFF1C1824);
            canvas.drawRect(l, bot - p, r, bot, paint);
            return;
        }

        int outerBorder = 0xFF1C1824;
        int midAccent;
        int innerHighlight;
        int fill;
        int jewel;

        if (type == TYPE_BUTTON) {
            midAccent = 0xFFD92B2B;
            innerHighlight = 0xFFFFB703;
            fill = 0xFFB82220;
            jewel = 0xFFFFD166;
        } else if (type == TYPE_OUTGOING) {
            if (frameStyle == GbaPrefs.FRAME_OLED_DARK) {
                midAccent = 0xFFD92B2B;
                innerHighlight = 0xFF3A1A20;
                fill = 0xFF261217;
                jewel = 0xFFFFB703;
            } else {
                midAccent = 0xFFD92B2B;
                innerHighlight = 0xFFF8D0B0;
                fill = 0xFFFFF2E6;
                jewel = 0xFFFFB703;
            }
        } else {
            // Incoming dialogue box or Menu card
            if (frameStyle == GbaPrefs.FRAME_CHARIZARD) {
                midAccent = 0xFFD94020;
                innerHighlight = 0xFFFFB703;
                fill = 0xFFFCF8EE;
                jewel = 0xFFFF6B1A;
            } else if (frameStyle == GbaPrefs.FRAME_OLED_DARK) {
                midAccent = 0xFF5A6894;
                innerHighlight = 0xFF2E354C;
                fill = 0xFF1A1D28;
                jewel = 0xFFFFB703;
            } else {
                // Authentic Pokémon FireRed Frame #1 (Navy steel + crimson corner jewels + cream paper)
                midAccent = 0xFF486088;
                innerHighlight = 0xFFA8B8D0;
                fill = 0xFFF8F8F0;
                jewel = 0xFFD83830;
            }
        }

        // Subtle GBA drop shadow at bottom-right
        paint.setColor(0x44000000);
        canvas.drawRect(l + p, t + p * 2, r, bot, paint);

        int rr = r - p;
        int bb = bot - p;

        // 1. Outer notched pixel border (classic GBA cut corners)
        paint.setColor(outerBorder);
        canvas.drawRect(l + p, t, rr - p, bb, paint);
        canvas.drawRect(l, t + p, rr, bb - p, paint);

        // 2. Colored FireRed mid-frame border
        paint.setColor(midAccent);
        canvas.drawRect(l + p, t + p, rr - p, bb - p, paint);

        // 3. Inner bevel highlight
        paint.setColor(innerHighlight);
        canvas.drawRect(l + p * 2, t + p * 2, rr - p * 2, bb - p * 2, paint);

        // 4. Inner dialogue paper/surface fill
        paint.setColor(fill);
        canvas.drawRect(l + p * 3, t + p * 3, rr - p * 3, bb - p * 3, paint);

        // 5. Iconic FireRed corner pixel jewels
        paint.setColor(jewel);
        int j = p * 2;
        canvas.drawRect(l + p, t + p, l + p + j, t + p + j, paint);
        canvas.drawRect(rr - p - j, t + p, rr - p, t + p + j, paint);
        canvas.drawRect(l + p, bb - p - j, l + p + j, bb - p, paint);
        canvas.drawRect(rr - p - j, bb - p - j, rr - p, bb - p, paint);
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

    public static int getPrimaryTextColor(int frameStyle, boolean outgoing) {
        if (frameStyle == GbaPrefs.FRAME_OLED_DARK) {
            return 0xFFF8F4EE;
        }
        return outgoing ? 0xFF3A1212 : 0xFF282838;
    }

    public static int getSecondaryTextColor(int frameStyle, boolean outgoing) {
        if (frameStyle == GbaPrefs.FRAME_OLED_DARK) {
            return 0xFFB8B0C2;
        }
        return outgoing ? 0xFF9C3028 : 0xFF5A6478;
    }
}
