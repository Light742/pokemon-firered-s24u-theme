package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * 03 | DEX SCANNER (LIVE FIELD AR) — Animated holographic cyan scanning reticle
 * displaying a glowing Gen 1 Pokémon hologram with rotating radar rings & telemetry.
 */
public final class DexScannerView extends View {

    private float angle = 0f;
    private int scanPercent = 89;
    private int targetDrawableRes = R.drawable.ic_fr_youtube;
    private Bitmap holoBmp;
    private boolean locked = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint holoPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Runnable animator = new Runnable() {
        @Override
        public void run() {
            angle = (angle + (locked ? 1.2f : 2.6f)) % 360f;
            if (!locked && scanPercent < 100 && ((int) angle) % 18 == 0) {
                scanPercent = Math.min(99, scanPercent + 1);
            }
            invalidate();
            postDelayed(this, 33L);
        }
    };

    public DexScannerView(Context ctx) {
        super(ctx);
        // Holographic cyan tint filter (matches the Lucario hologram in 03 | DEX SCANNER!)
        ColorMatrix cm = new ColorMatrix(new float[] {
            0.12f, 0.18f, 0.10f, 0f, 12f,
            0.35f, 0.58f, 0.35f, 0f, 95f,
            0.45f, 0.65f, 0.55f, 0f, 130f,
            0f,    0f,    0f,    0.92f, 0f
        });
        holoPaint.setColorFilter(new ColorMatrixColorFilter(cm));
        setTarget(R.drawable.ic_fr_youtube, 89, false);
    }

    public void setTarget(int drawableRes, int pct, boolean isLocked) {
        this.targetDrawableRes = drawableRes;
        this.scanPercent = pct;
        this.locked = isLocked;
        if (holoBmp != null && !holoBmp.isRecycled()) holoBmp.recycle();
        holoBmp = BitmapFactory.decodeResource(getResources(), drawableRes);
        invalidate();
    }

    public void setLocked(boolean isLocked) {
        this.locked = isLocked;
        if (isLocked) this.scanPercent = 100;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(animator);
        post(animator);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(animator);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float maxR = Math.min(w, h) * 0.44f;

        // Soft holographic cyan glow aura
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, maxR * 1.1f,
            locked ? 0x442AE888 : 0x4438D9F5,
            0x000A1019,
            Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, maxR * 1.1f, paint);
        paint.setShader(null);

        int ringColor = locked ? 0xFF2AE888 : 0xFF38D9F5;

        // Outer solid thin ring
        paint.setStyle(Paint.Style.STROKE);
        paint.setPathEffect(null);
        paint.setStrokeWidth(1.5f * d);
        paint.setColor(0x6638D9F5);
        c.drawCircle(cx, cy, maxR, paint);

        // Rotating dashed inner radar ring
        c.save();
        c.rotate(angle, cx, cy);
        paint.setStrokeWidth(2.6f * d);
        paint.setColor(ringColor);
        paint.setPathEffect(new DashPathEffect(new float[] { 14f * d, 8f * d }, 0f));
        c.drawCircle(cx, cy, maxR * 0.84f, paint);
        paint.setPathEffect(null);

        // Bright sweeping scanner arc
        paint.setStrokeWidth(4f * d);
        RectF arcRect = new RectF(cx - maxR * 0.94f, cy - maxR * 0.94f, cx + maxR * 0.94f, cy + maxR * 0.94f);
        c.drawArc(arcRect, -45f, 75f, false, paint);
        c.drawArc(arcRect, 135f, 75f, false, paint);
        c.restore();

        // Crosshair tick lines (N/S/E/W)
        paint.setStrokeWidth(1.5f * d);
        paint.setColor(0x9938D9F5);
        float tickOut = maxR * 1.07f;
        float tickIn  = maxR * 0.90f;
        c.drawLine(cx, cy - tickOut, cx, cy - tickIn, paint);
        c.drawLine(cx, cy + tickIn,  cx, cy + tickOut, paint);
        c.drawLine(cx - tickOut, cy, cx - tickIn, cy, paint);
        c.drawLine(cx + tickIn,  cy, cx + tickOut, cy, paint);

        // Glowing Holographic Gen 1 Pokémon centered inside reticle!
        if (holoBmp != null && !holoBmp.isRecycled()) {
            float sz = maxR * 1.24f;
            RectF dst = new RectF(cx - sz * 0.5f, cy - sz * 0.5f, cx + sz * 0.5f, cy + sz * 0.5f);
            c.drawBitmap(holoBmp, null, dst, holoPaint);

            // Subtle horizontal hologram scanline beam over the Pokémon
            float scanY = cy - sz * 0.45f + ((angle / 360f) * sz * 0.9f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f * d);
            paint.setColor(0xAA38D9F5);
            c.drawLine(cx - sz * 0.42f, scanY, cx + sz * 0.42f, scanY, paint);
        }
    }
}
