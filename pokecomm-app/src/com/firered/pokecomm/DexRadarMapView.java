package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * 05 | FIELD RADAR (KANTO ROUTE MAP) — Interactive dark tactical radar canvas
 * with glowing cyan topographic contours, pulsing crimson Alpha beacon, YOU pin, & zoom.
 */
public final class DexRadarMapView extends View {

    private float zoom = 1.0f;
    private float pulse = 0f;
    private String beaconTitle = "ALPHA CHARIZARD #0006";
    private String beaconSub = "MT. EMBER RIDGE • 140m";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable pulser = new Runnable() {
        @Override public void run() {
            pulse = (pulse + 0.04f) % 1.0f;
            invalidate();
            postDelayed(this, 40L);
        }
    };

    public DexRadarMapView(Context ctx) {
        super(ctx);
    }

    public void zoomIn() {
        zoom = Math.min(1.8f, zoom + 0.2f);
        invalidate();
    }

    public void zoomOut() {
        zoom = Math.max(0.75f, zoom - 0.2f);
        invalidate();
    }

    public void setBeacon(String title, String sub) {
        this.beaconTitle = title;
        this.beaconSub = sub;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(pulser);
        post(pulser);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(pulser);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float cx = w * 0.5f;
        float cy = h * 0.5f;

        // Deep tactical ocean/map gradient
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w, h, 0xFF0A1A26, 0xFF0D2533, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        c.save();
        c.scale(zoom, zoom, cx, cy);

        // Tactical radar grid
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.9f * d);
        paint.setColor(0x2238D9F5);
        float step = 34f * d;
        for (float x = 0; x < w; x += step) c.drawLine(x, 0, x, h, paint);
        for (float y = 0; y < h; y += step) c.drawLine(0, y, w, y, paint);

        // Concentric range circles around trainer
        float youX = w * 0.48f;
        float youY = h * 0.58f;
        paint.setColor(0x3038D9F5);
        paint.setPathEffect(new DashPathEffect(new float[] { 6f * d, 6f * d }, 0f));
        c.drawCircle(youX, youY, 68f * d, paint);
        c.drawCircle(youX, youY, 134f * d, paint);
        c.drawCircle(youX, youY, 200f * d, paint);
        paint.setPathEffect(null);

        // Stylized Kanto topographic route pathways
        paint.setStrokeWidth(2.6f * d);
        paint.setColor(0x6638D9F5);
        Path route = new Path();
        route.moveTo(w * 0.12f, h * 0.84f);
        route.quadTo(w * 0.34f, h * 0.68f, youX, youY);
        route.quadTo(w * 0.58f, h * 0.44f, w * 0.52f, h * 0.31f);
        route.quadTo(w * 0.72f, h * 0.22f, w * 0.88f, h * 0.16f);
        c.drawPath(route, paint);

        Path branch = new Path();
        branch.moveTo(youX, youY);
        branch.quadTo(w * 0.76f, h * 0.62f, w * 0.90f, h * 0.78f);
        paint.setColor(0x4438D9F5);
        paint.setStrokeWidth(1.8f * d);
        c.drawPath(branch, paint);

        // Secondary PokéStop Cyan Beacon
        float stopX = w * 0.24f;
        float stopY = h * 0.44f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x5538D9F5);
        c.drawCircle(stopX, stopY, 11f * d, paint);
        paint.setColor(0xFF38D9F5);
        c.drawCircle(stopX, stopY, 5f * d, paint);

        // Pulsing Crimson Alpha Target Beacon (matches 05 | FIELD RADAR!)
        float targetX = w * 0.53f;
        float targetY = h * 0.31f;
        float pulseR = (16f + pulse * 36f) * d;
        int pulseA = Math.max(0, (int) ((1f - pulse) * 160f));
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(targetX, targetY, pulseR,
            (pulseA << 24) | 0x00E63946, 0x00E63946, Shader.TileMode.CLAMP));
        c.drawCircle(targetX, targetY, pulseR, paint);
        paint.setShader(null);

        paint.setColor(0xFFE63946);
        c.drawCircle(targetX, targetY, 11f * d, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(targetX, targetY, 4.5f * d, paint);

        // Label next to crimson beacon
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        paint.setTextSize(10.5f * d);
        paint.setColor(0xFFFFD866);
        c.drawText(beaconTitle, targetX + 16f * d, targetY - 2f * d, paint);
        paint.setTextSize(8.5f * d);
        paint.setColor(0xFFC8E2F4);
        c.drawText(beaconSub, targetX + 16f * d, targetY + 11f * d, paint);

        // YOU (TRAINER) Glowing Cyan Position Pin
        paint.setColor(0x5538D9F5);
        c.drawCircle(youX, youY, 15f * d, paint);
        paint.setColor(0xFF38D9F5);
        c.drawCircle(youX, youY, 8f * d, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(youX, youY, 3.5f * d, paint);
        paint.setTextSize(9.5f * d);
        paint.setColor(0xFF38D9F5);
        c.drawText("YOU (TRAINER)", youX - 36f * d, youY + 25f * d, paint);

        c.restore();

        // Fixed Top-Right Compass Rose
        float compX = w - 34f * d;
        float compY = 34f * d;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xBB0C1622);
        c.drawCircle(compX, compY, 20f * d, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * d);
        paint.setColor(0xFF38D9F5);
        c.drawCircle(compX, compY, 20f * d, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFE63946);
        paint.setTextSize(11f * d);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText("N", compX, compY + 4f * d, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }
}
