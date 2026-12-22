package com.firered.pokecomm;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Custom Pokémon FireRed Route 1 Quick Panel drawables matching the frosted dark glass,
 * warm bronze/crimson rims, grassy dirt ledges, and neon-glowing circular glass bubbles:
 *   - TYPE_PANEL:        Main 4x5 Quick Panel container with grass tufts top & bottom + drag bar
 *   - TYPE_PILL:         Wide Wi-Fi / Bluetooth pill with subtle bottom grass tufts
 *   - TYPE_BUBBLE:       Circular glossy bubble with full-color glow ring (when active)
 *   - TYPE_SLIDER_FRAME: Grassy pill frame wrapping Brightness & Volume sliders
 *   - TYPE_ICON_CIRCLE:  Small circular glossy badge for top pill icons & bottom Night/Ringer buttons
 *   - TYPE_EDGE_HANDLE:  Sleek translucent global edge pull tab (Poké-accented amber/green/crimson)
 */
public final class Route1QuickPanelDrawable extends Drawable {

    public static final int TYPE_PANEL = 0;
    public static final int TYPE_PILL = 1;
    public static final int TYPE_BUBBLE = 2;
    public static final int TYPE_SLIDER_FRAME = 3;
    public static final int TYPE_ICON_CIRCLE = 4;
    public static final int TYPE_EDGE_HANDLE = 5;

    public static final int RING_OFF = 0xFF5D727E;
    public static final int RING_GREEN = 0xFF3DE87A;
    public static final int RING_RED = 0xFFFF4D5A;
    public static final int RING_GOLD = 0xFFFFB703;
    public static final int RING_CYAN = 0xFF38D9F5;
    public static final int RING_PURPLE = 0xFFB06BFF;

    private final int type;
    private final float d;
    private boolean active;
    private int accentColor;
    private boolean isLeftEdge;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF inner = new RectF();
    private final Path path = new Path();

    public Route1QuickPanelDrawable(int type, float density, boolean active, int accentColor) {
        this.type = type;
        this.d = density;
        this.active = active;
        this.accentColor = accentColor;
    }

    public void setState(boolean active, int accentColor) {
        if (this.active != active || this.accentColor != accentColor) {
            this.active = active;
            this.accentColor = accentColor;
            invalidateSelf();
        }
    }

    public void setLeftEdge(boolean leftEdge) {
        if (this.isLeftEdge != leftEdge) {
            this.isLeftEdge = leftEdge;
            invalidateSelf();
        }
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty()) return;

        switch (type) {
            case TYPE_PANEL:
                drawPanel(c, b);
                break;
            case TYPE_PILL:
                drawPill(c, b);
                break;
            case TYPE_BUBBLE:
                drawBubble(c, b);
                break;
            case TYPE_SLIDER_FRAME:
                drawSliderFrame(c, b);
                break;
            case TYPE_ICON_CIRCLE:
                drawIconCircle(c, b);
                break;
            case TYPE_EDGE_HANDLE:
                drawEdgeHandle(c, b);
                break;
        }
    }

    private void drawPanel(Canvas c, Rect b) {
        float padX = 4f * d;
        float padY = 6f * d;
        float r = 24f * d;
        rect.set(b.left + padX, b.top + padY, b.right - padX, b.bottom - padY);
        inner.set(rect.left + 2.2f * d, rect.top + 2.2f * d, rect.right - 2.2f * d, rect.bottom - 2.2f * d);

        // Soft outer warm shadow glow
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6f * d);
        paint.setColor(0x36080E12);
        c.drawRoundRect(rect, r, r, paint);

        // Dark frosted slate-teal glass body
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            new int[] { 0xE625333A, 0xEC182329, 0xF01C262B },
            new float[] { 0f, 0.55f, 1f },
            Shader.TileMode.CLAMP
        ));
        c.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);

        // Subtle warm glass top specular sheen
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(
            rect.left, rect.top, rect.left, rect.top + 60f * d,
            new int[] { 0x1FFFFFFF, 0x00FFFFFF },
            null, Shader.TileMode.CLAMP
        ));
        c.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);

        // Warm bronze-to-crimson double border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * d);
        paint.setColor(0x66402B24);
        c.drawRoundRect(inner, r - 2f * d, r - 2f * d, paint);

        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            new int[] { 0xFFD9645A, 0xFFC5967F, 0xFF9C6D58, 0xFFD9645A },
            new float[] { 0f, 0.35f, 0.72f, 1f },
            Shader.TileMode.CLAMP
        ));
        paint.setStrokeWidth(1.8f * d);
        c.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);

        // Lush Route 1 mossy dirt ledge + grass tufts along TOP edge (left & right clusters)
        drawDirtLedgeAndGrass(c, rect.left + 26f * d, rect.top + 1.5f * d, 68f * d, true);
        drawDirtLedgeAndGrass(c, rect.right - 92f * d, rect.top + 1.5f * d, 64f * d, true);

        // Lush Route 1 mossy dirt ledge + grass tufts along BOTTOM edge (left & right clusters)
        drawDirtLedgeAndGrass(c, rect.left + 20f * d, rect.bottom - 1.5f * d, 88f * d, false);
        drawDirtLedgeAndGrass(c, rect.right - 108f * d, rect.bottom - 1.5f * d, 88f * d, false);

        // Subtle pill drag handle at bottom center
        float hw = 36f * d;
        float hy = rect.bottom - 9f * d;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x70E5C4A1);
        c.drawRoundRect(new RectF(rect.centerX() - hw / 2f, hy - 2f * d, rect.centerX() + hw / 2f, hy + 2f * d), 2f * d, 2f * d, paint);
    }

    private void drawPill(Canvas c, Rect b) {
        float pad = 3f * d;
        rect.set(b.left + pad, b.top + pad, b.right - pad, b.bottom - 4.5f * d);
        float r = rect.height() / 2f;

        // Subtle tinted ambient aura when active
        if (active) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4.5f * d);
            paint.setColor((0x38 << 24) | (accentColor & 0x00FFFFFF));
            c.drawRoundRect(rect, r, r, paint);
        }

        // Frosted dark glass body with gentle active tint
        int topCol = active ? blendColor(0xE824333A, (0xFF000000 | (accentColor & 0x00FFFFFF)), 0.22f) : 0xDE222F36;
        int botCol = active ? blendColor(0xEE182329, (0xFF000000 | (accentColor & 0x00FFFFFF)), 0.14f) : 0xE6182228;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            new int[] { topCol, botCol },
            null, Shader.TileMode.CLAMP
        ));
        c.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);

        // Inner glossy top arc highlight
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(
            rect.left, rect.top, rect.left, rect.centerY(),
            new int[] { 0x26FFFFFF, 0x00FFFFFF },
            null, Shader.TileMode.CLAMP
        ));
        c.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);

        // Outer rim (crimson/emerald/bronze like reference)
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(active ? 1.9f * d : 1.5f * d);
        paint.setColor(active ? blendColor(0xFFC5967F, (0xFF000000 | (accentColor & 0x00FFFFFF)), 0.65f) : 0xFFC5967F);
        c.drawRoundRect(rect, r, r, paint);

        // Grass tufts peeking on the bottom-right corner of the pill
        drawDirtLedgeAndGrass(c, rect.right - Math.min(64f * d, rect.width() * 0.42f), rect.bottom - 1f * d,
            Math.min(54f * d, rect.width() * 0.36f), false);
    }

    private void drawBubble(Canvas c, Rect b) {
        float cx = b.exactCenterX();
        float cy = b.exactCenterY();
        float rad = Math.min(b.width(), b.height()) * 0.44f;
        if (rad <= 2f) return;

        // 1. Vibrant outer radial neon glow when active (or soft warm ambient when inactive)
        if (active) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            paint.setShader(new RadialGradient(
                cx, cy, rad * 1.24f,
                new int[] {
                    (0x88 << 24) | (accentColor & 0x00FFFFFF),
                    (0x36 << 24) | (accentColor & 0x00FFFFFF),
                    0x00000000
                },
                new float[] { 0.68f, 0.86f, 1f },
                Shader.TileMode.CLAMP
            ));
            c.drawCircle(cx, cy, rad * 1.24f, paint);
            paint.setShader(null);
        } else {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x28000000);
            c.drawCircle(cx, cy + 2f * d, rad * 1.02f, paint);
        }

        // 2. Glossy translucent glass sphere interior
        int centerCol = active
            ? blendColor(0xE03A4A52, 0xFF000000 | (accentColor & 0x00FFFFFF), 0.38f)
            : 0xCC3C4B52;
        int edgeCol = active
            ? blendColor(0xEB1A262D, 0xFF000000 | (accentColor & 0x00FFFFFF), 0.25f)
            : 0xE01C262D;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new RadialGradient(
            cx - rad * 0.22f, cy - rad * 0.25f, rad * 1.15f,
            new int[] { centerCol, edgeCol },
            new float[] { 0.1f, 1f },
            Shader.TileMode.CLAMP
        ));
        c.drawCircle(cx, cy, rad, paint);
        paint.setShader(null);

        // 3. Glass bubble top-left specular crescent reflection
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new RadialGradient(
            cx - rad * 0.28f, cy - rad * 0.44f, rad * 0.52f,
            new int[] { active ? 0x55FFFFFF : 0x38FFFFFF, 0x00FFFFFF },
            null, Shader.TileMode.CLAMP
        ));
        c.drawCircle(cx - rad * 0.24f, cy - rad * 0.36f, rad * 0.48f, paint);
        paint.setShader(null);

        // 4. Crisp bottom glass rim light + glowing outer ring
        paint.setStyle(Paint.Style.STROKE);
        if (active) {
            paint.setStrokeWidth(2.4f * d);
            paint.setColor(0xFF000000 | (accentColor & 0x00FFFFFF));
            c.drawCircle(cx, cy, rad - 0.8f * d, paint);

            paint.setStrokeWidth(1.0f * d);
            paint.setColor(0xBBFFFFFF);
            c.drawCircle(cx, cy, rad - 2.6f * d, paint);
        } else {
            paint.setStrokeWidth(1.25f * d);
            paint.setColor(0x88A8BCC8);
            c.drawCircle(cx, cy, rad - 0.6f * d, paint);
        }
    }

    private void drawIconCircle(Canvas c, Rect b) {
        float cx = b.exactCenterX();
        float cy = b.exactCenterY();
        float rad = Math.min(b.width(), b.height()) * 0.45f;
        if (rad <= 2f) return;

        if (active) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            paint.setShader(new RadialGradient(
                cx, cy, rad * 1.25f,
                new int[] {
                    (0x8A << 24) | (accentColor & 0x00FFFFFF),
                    (0x28 << 24) | (accentColor & 0x00FFFFFF),
                    0x00000000
                },
                new float[] { 0.66f, 0.85f, 1f },
                Shader.TileMode.CLAMP
            ));
            c.drawCircle(cx, cy, rad * 1.25f, paint);
            paint.setShader(null);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new RadialGradient(
            cx, cy - rad * 0.2f, rad * 1.1f,
            new int[] {
                active ? blendColor(0xE82D3B42, 0xFF000000 | (accentColor & 0x00FFFFFF), 0.34f) : 0xD835444C,
                0xEC1B262C
            },
            null, Shader.TileMode.CLAMP
        ));
        c.drawCircle(cx, cy, rad, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(active ? 2.1f * d : 1.5f * d);
        paint.setColor(active ? (0xFF000000 | (accentColor & 0x00FFFFFF)) : 0xFFC5967F);
        c.drawCircle(cx, cy, rad - 0.8f * d, paint);
    }

    private void drawSliderFrame(Canvas c, Rect b) {
        float padX = 2f * d;
        float padY = 6f * d;
        rect.set(b.left + padX, b.top + padY, b.right - padX, b.bottom - padY);
        float r = rect.height() / 2f;

        // Dark frosted track container
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xE61F2D34);
        c.drawRoundRect(rect, r, r, paint);

        // Warm bronze/cream border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f * d);
        paint.setColor(0xFFD5A98E);
        c.drawRoundRect(rect, r, r, paint);

        // Outer secondary soft hairline
        inner.set(rect.left + 2.5f * d, rect.top + 2.5f * d, rect.right - 2.5f * d, rect.bottom - 2.5f * d);
        paint.setStrokeWidth(0.9f * d);
        paint.setColor(0x554E616C);
        c.drawRoundRect(inner, r - 2.5f * d, r - 2.5f * d, paint);

        // Tiny Route 1 grass tufts along top & bottom of the slider frame
        drawDirtLedgeAndGrass(c, rect.left + 32f * d, rect.top + 1.5f * d, 40f * d, true);
        drawDirtLedgeAndGrass(c, rect.right - 92f * d, rect.top + 1.5f * d, 46f * d, true);
        drawDirtLedgeAndGrass(c, rect.left + 22f * d, rect.bottom - 1.5f * d, 48f * d, false);
        drawDirtLedgeAndGrass(c, rect.right - 74f * d, rect.bottom - 1.5f * d, 52f * d, false);
    }

    private void drawEdgeHandle(Canvas c, Rect b) {
        float w = b.width();
        float h = b.height();
        if (w <= 0 || h <= 0) return;

        float pillW = Math.min(w, 9f * d);
        float px = isLeftEdge ? 0f : (w - pillW);
        float topY = h * 0.08f;
        float botY = h * 0.92f;
        float r = pillW * 0.95f;

        rect.set(px, topY, px + pillW, botY);

        // Sleek frosted amber-emerald-crimson pill glow matching Route 1 theme
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            new int[] { 0xD8FF4D5A, 0xE83DE87A, 0xD8FFB703 },
            new float[] { 0f, 0.5f, 1f },
            Shader.TileMode.CLAMP
        ));
        if (isLeftEdge) {
            c.drawRoundRect(new RectF(rect.left - r, rect.top, rect.right, rect.bottom), r, r, paint);
        } else {
            c.drawRoundRect(new RectF(rect.left, rect.top, rect.right + r, rect.bottom), r, r, paint);
        }
        paint.setShader(null);

        // Crisp inner bright specular line so it's unmistakable yet ultra-clean
        float lineX = isLeftEdge ? rect.right - 2.6f * d : rect.left + 2.6f * d;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f * d);
        paint.setColor(0xEEFFF5DA);
        c.drawLine(lineX, topY + 12f * d, lineX, botY - 12f * d, paint);

        // Subtle Poké Ball center dot
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(isLeftEdge ? rect.right - 4.2f * d : rect.left + 4.2f * d, (topY + botY) * 0.5f, 2.2f * d, paint);
        paint.setColor(0xFFE63946);
        c.drawCircle(isLeftEdge ? rect.right - 4.2f * d : rect.left + 4.2f * d, (topY + botY) * 0.5f, 1.1f * d, paint);
    }

    /**
     * Draws a tiny nostalgic pixel-art Route 1 dirt ledge topped with lush green grass blades.
     */
    private void drawDirtLedgeAndGrass(Canvas c, float startX, float edgeY, float width, boolean onTopEdge) {
        if (width < 12f * d) return;

        // Warm earthy soil lip
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xE07D5236);
        if (onTopEdge) {
            c.drawRoundRect(new RectF(startX, edgeY - 2f * d, startX + width, edgeY + 2.5f * d), 1.5f * d, 1.5f * d, paint);
        } else {
            c.drawRoundRect(new RectF(startX, edgeY - 2.2f * d, startX + width, edgeY + 2.6f * d), 1.5f * d, 1.5f * d, paint);
        }

        // Lush layered green grass blades sprouting upward
        int[] cols = { 0xE62E6B38, 0xF0489A4B, 0xFF72C658 };
        int blades = Math.max(4, Math.round(width / (6.8f * d)));
        for (int i = 0; i < blades; i++) {
            float fx = i / (float) Math.max(1, blades - 1);
            float bx = startX + fx * width;
            float arch = (float) Math.sin(fx * Math.PI);
            float bh = (4.0f + 5.4f * arch) * d * (((i % 3) == 0) ? 1.12f : 0.80f);
            float lean = (((i % 2) == 0) ? 2.1f : -1.9f) * d;
            float base = onTopEdge ? edgeY + 0.6f * d : edgeY - 0.6f * d;

            path.reset();
            path.moveTo(bx - 3.0f * d, base);
            path.lineTo(bx + lean, base - bh);
            path.lineTo(bx + 3.0f * d, base);
            path.close();

            paint.setColor(cols[i % cols.length]);
            c.drawPath(path, paint);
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
