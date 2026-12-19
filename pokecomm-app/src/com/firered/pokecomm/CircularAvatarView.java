package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Razor-sharp anti-aliased circular avatar view with glowing DEX-OS status ring.
 */
public final class CircularAvatarView extends View {

    private int resId;
    private int ringColor = 0xFF38D9F5;
    private boolean showOnlineDot = false;
    private int dotColor = 0xFF2AE888;
    private Bitmap cachedBmp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clipPath = new Path();

    public CircularAvatarView(Context ctx) {
        super(ctx);
    }

    public void setAvatar(int drawableResId, int ringColor, boolean showDot, int dotColor) {
        if (this.resId != drawableResId) {
            this.resId = drawableResId;
            if (cachedBmp != null && !cachedBmp.isRecycled()) cachedBmp.recycle();
            cachedBmp = BitmapFactory.decodeResource(getResources(), drawableResId);
        }
        this.ringColor = ringColor;
        this.showOnlineDot = showDot;
        this.dotColor = dotColor;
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
        float strokeW = 2.2f * d;
        float rOuter = Math.min(w, h) * 0.5f - strokeW;
        float rInner = Math.max(1f, rOuter - 2.2f * d);

        // Dark circular base
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF0E1B2B);
        c.drawCircle(cx, cy, rOuter, paint);

        // Clipped circular image
        if (cachedBmp != null && !cachedBmp.isRecycled()) {
            c.save();
            clipPath.reset();
            clipPath.addCircle(cx, cy, rInner, Path.Direction.CW);
            c.clipPath(clipPath);
            RectF dst = new RectF(cx - rInner, cy - rInner, cx + rInner, cy + rInner);
            c.drawBitmap(cachedBmp, null, dst, paint);
            c.restore();
        }

        // Glowing DEX-OS neon ring
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(strokeW);
        paint.setColor(ringColor);
        c.drawCircle(cx, cy, rOuter, paint);

        // Optional status indicator dot (bottom-right)
        if (showOnlineDot) {
            float dotR = 4.2f * d;
            float dx = cx + rOuter * 0.72f;
            float dy = cy + rOuter * 0.72f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF0B111A);
            c.drawCircle(dx, dy, dotR + 1.5f * d, paint);
            paint.setColor(dotColor);
            c.drawCircle(dx, dy, dotR, paint);
        }
    }
}
