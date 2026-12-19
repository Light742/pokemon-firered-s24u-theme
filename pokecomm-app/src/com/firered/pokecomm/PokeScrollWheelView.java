package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/**
 * Right-side Interactive Poké Ball Scroll Wheel + Running Dynamic Evolution Companion!
 *   - Scroll down -> Poké Ball rotates CLOCKWISE, runner faces RIGHT and runs forward
 *   - Scroll up   -> Poké Ball rotates COUNTERCLOCKWISE, runner faces LEFT and runs backward
 *   - Option C (Dynamic Evolution, default):
 *       * Idle / slow scroll  -> CHARMANDER
 *       * Medium scroll speed -> CHARMELEON
 *       * Fast scroll / fling -> CHARIZARD (full wingbeat charge + fiery spark trail!)
 *   - Supports direct touch-scrubbing right on the Poké Ball to zip smoothly through A-Z apps!
 */
public final class PokeScrollWheelView extends View {

    public interface OnScrubListener {
        void onScrubFraction(float fraction01);
    }

    private final Bitmap wheelBmp;
    private final Bitmap[] manderFrames = new Bitmap[4];
    private final Bitmap[] meleonFrames = new Bitmap[4];
    private final Bitmap[] zardFrames   = new Bitmap[4];

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    private float wheelAngleDeg = 0f;
    private float velocityPxPerSec = 0f;
    private float smoothSpeed = 0f;
    private int facingDir = 1; // +1 = right (clockwise / scroll down), -1 = left (counterclockwise / scroll up)
    private float animPhase = 0f;
    private float idleBounce = 0f;
    private float scrollFraction = 0f; // 0..1 for A-Z radial highlight
    private String activeLetter = "A";
    private int evoStage = 0; // 0 = Charmander, 1 = Charmeleon, 2 = Charizard
    private long lastTickMs = 0L;
    private boolean isDraggingWheel = false;
    private OnScrubListener scrubListener;

    // Tiny flame sparks trailing behind the runner during fast scrolls
    private static final int SPARK_COUNT = 8;
    private final float[] sparkLife = new float[SPARK_COUNT];
    private final float[] sparkX = new float[SPARK_COUNT];
    private final float[] sparkY = new float[SPARK_COUNT];
    private int nextSpark = 0;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            float dt = lastTickMs == 0 ? 0.016f : Math.min(0.05f, (now - lastTickMs) / 1000f);
            lastTickMs = now;

            // Smooth velocity decay so evolution transitions feel organic & cinematic
            velocityPxPerSec *= (float) Math.pow(0.06, dt);
            if (Math.abs(velocityPxPerSec) < 8f) velocityPxPerSec = 0f;

            float absV = Math.abs(velocityPxPerSec);
            smoothSpeed += (absV - smoothSpeed) * Math.min(1f, dt * 8f);

            int mode = GbaPrefs.getLauncherRunnerMode(getContext());
            if (mode == GbaPrefs.RUNNER_CHARMANDER) {
                evoStage = 0;
            } else if (mode == GbaPrefs.RUNNER_CHARIZARD) {
                evoStage = 2;
            } else {
                // Option C: Dynamic Evolution with subtle hysteresis so sprites don't flicker
                if (smoothSpeed > 1150f) evoStage = 2;
                else if (smoothSpeed > 320f) evoStage = (evoStage == 2 && smoothSpeed > 820f) ? 2 : 1;
                else evoStage = (evoStage == 1 && smoothSpeed > 180f) ? 1 : 0;
            }

            if (smoothSpeed > 12f) {
                float fps = 5.5f + Math.min(13f, smoothSpeed / 180f);
                animPhase += dt * fps;
                // Emit subtle fire sparks behind the runner when moving briskly
                if (smoothSpeed > 260f && Math.random() < (smoothSpeed / 2200f)) {
                    sparkLife[nextSpark] = 1f;
                    sparkX[nextSpark] = (float) ((Math.random() - 0.5) * 20f);
                    sparkY[nextSpark] = (float) ((Math.random() - 0.5) * 18f);
                    nextSpark = (nextSpark + 1) % SPARK_COUNT;
                }
            } else {
                idleBounce += dt * 3.1f;
                animPhase = 0f;
            }

            boolean anySparkAlive = false;
            for (int i = 0; i < SPARK_COUNT; i++) {
                if (sparkLife[i] > 0f) {
                    sparkLife[i] = Math.max(0f, sparkLife[i] - dt * 2.4f);
                    anySparkAlive = true;
                }
            }

            invalidate();
            if (smoothSpeed > 12f || anySparkAlive || isShown()) {
                postDelayed(this, smoothSpeed > 12f ? 16L : 66L);
            }
        }
    };

    public PokeScrollWheelView(Context ctx) {
        super(ctx);
        wheelBmp = BitmapFactory.decodeResource(getResources(), R.drawable.launcher_pokeball_wheel);

        manderFrames[0] = BitmapFactory.decodeResource(getResources(), R.drawable.run_mander_0);
        manderFrames[1] = BitmapFactory.decodeResource(getResources(), R.drawable.run_mander_1);
        manderFrames[2] = BitmapFactory.decodeResource(getResources(), R.drawable.run_mander_2);
        manderFrames[3] = BitmapFactory.decodeResource(getResources(), R.drawable.run_mander_3);

        meleonFrames[0] = BitmapFactory.decodeResource(getResources(), R.drawable.run_meleon_0);
        meleonFrames[1] = BitmapFactory.decodeResource(getResources(), R.drawable.run_meleon_1);
        meleonFrames[2] = BitmapFactory.decodeResource(getResources(), R.drawable.run_meleon_2);
        meleonFrames[3] = BitmapFactory.decodeResource(getResources(), R.drawable.run_meleon_3);

        zardFrames[0] = BitmapFactory.decodeResource(getResources(), R.drawable.run_zard_0);
        zardFrames[1] = BitmapFactory.decodeResource(getResources(), R.drawable.run_zard_1);
        zardFrames[2] = BitmapFactory.decodeResource(getResources(), R.drawable.run_zard_2);
        zardFrames[3] = BitmapFactory.decodeResource(getResources(), R.drawable.run_zard_3);
    }

    public void setOnScrubListener(OnScrubListener listener) {
        this.scrubListener = listener;
    }

    public void onListScrolled(float dyPx, float fraction01, String letter) {
        if (Math.abs(dyPx) > 0.25f) {
            // Scroll down (dyPx > 0) => CLOCKWISE (+angle) & runner faces RIGHT (+1)
            // Scroll up   (dyPx < 0) => COUNTERCLOCKWISE (-angle) & runner faces LEFT (-1)
            wheelAngleDeg += dyPx * 0.24f;
            facingDir = dyPx >= 0f ? 1 : -1;
            velocityPxPerSec = Math.max(-3600f, Math.min(3600f, dyPx * 46f));
        }
        scrollFraction = Math.max(0f, Math.min(1f, fraction01));
        if (letter != null && !letter.isEmpty()) {
            activeLetter = letter.substring(0, 1).toUpperCase();
        }
        invalidate();
    }

    public void startLoop() {
        removeCallbacks(tickRunnable);
        lastTickMs = System.currentTimeMillis();
        post(tickRunnable);
    }

    public void stopLoop() {
        removeCallbacks(tickRunnable);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopLoop();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (scrubListener == null) return super.onTouchEvent(event);
        int h = getHeight();
        if (h <= 0) return false;
        int act = event.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
            isDraggingWheel = true;
            float frac = Math.max(0f, Math.min(1f, (event.getY() - h * 0.24f) / (h * 0.56f)));
            float delta = frac - scrollFraction;
            wheelAngleDeg += delta * 260f;
            if (Math.abs(delta) > 0.002f) {
                facingDir = delta > 0f ? 1 : -1;
                velocityPxPerSec = delta > 0f ? 1400f : -1400f;
            }
            scrollFraction = frac;
            scrubListener.onScrubFraction(frac);
            invalidate();
            return true;
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            isDraggingWheel = false;
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        // Center giant spinning Poké Ball nicely on the right edge (partially peeking for sleek dial ergonomics)
        float ballRadius = Math.min(w * 0.86f, h * 0.23f);
        float ballCx = w * 0.72f;
        float ballCy = h * 0.56f;

        // 1. Subtle fiery aura behind the spinning Poké Ball (intensifies as Pokémon evolves/sprints!)
        float energy = Math.min(1f, smoothSpeed / 1600f);
        int auraCol = evoStage == 2 ? 0xFFE63946 : (evoStage == 1 ? 0xFFFF6B1A : 0xFFFFB703);
        float auraR = ballRadius * (1.28f + energy * 0.24f);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(
            ballCx, ballCy, auraR,
            new int[] {
                (Math.round((0.18f + energy * 0.42f) * 255) << 24) | (auraCol & 0x00FFFFFF),
                0x00000000
            },
            new float[] { 0.45f, 1f },
            Shader.TileMode.CLAMP
        ));
        c.drawCircle(ballCx, ballCy, auraR, paint);
        paint.setShader(null);

        // 2. Curved A-Z active arc track along the left rim of the Poké Ball
        float trackR = ballRadius + 10f * d;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.4f * d);
        paint.setColor(0x3338D9F5);
        RectF trackOval = new RectF(ballCx - trackR, ballCy - trackR, ballCx + trackR, ballCy + trackR);
        c.drawArc(trackOval, 118f, 124f, false, paint);

        paint.setStrokeWidth(3.6f * d);
        paint.setColor(isDraggingWheel ? 0xFFFFD036 : 0xFF38D9F5);
        c.drawArc(trackOval, 118f + scrollFraction * 108f, 16f, false, paint);

        // 3. Rotating glossy 3D FireRed Poké Ball wheel
        if (wheelBmp != null && !wheelBmp.isRecycled()) {
            c.save();
            c.rotate(wheelAngleDeg, ballCx, ballCy);
            dstRect.set(ballCx - ballRadius, ballCy - ballRadius, ballCx + ballRadius, ballCy + ballRadius);
            srcRect.set(0, 0, wheelBmp.getWidth(), wheelBmp.getHeight());
            c.drawBitmap(wheelBmp, srcRect, dstRect, paint);
            c.restore();
        }

        // 4. Current Alphabet Letter floating badge on the left edge of the dial
        float letterAngleRad = (float) Math.toRadians(118f + scrollFraction * 124f);
        float lx = ballCx + (float) Math.cos(letterAngleRad) * (trackR + 14f * d);
        float ly = ballCy + (float) Math.sin(letterAngleRad) * (trackR + 14f * d);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF140E18);
        c.drawCircle(lx, ly, 12f * d, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * d);
        paint.setColor(0xFFFFD036);
        c.drawCircle(lx, ly, 12f * d, paint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setTextSize(11.5f * d);
        textPaint.setColor(0xFFFFD036);
        c.drawText(activeLetter, lx, ly + 4f * d, textPaint);

        // 5. Running Dynamic Evolution Companion perched right on TOP of the Poké Ball!
        Bitmap[] frames = (evoStage == 2) ? zardFrames : (evoStage == 1 ? meleonFrames : manderFrames);
        int frameIdx = smoothSpeed > 12f ? (((int) animPhase) % 4) : 0;
        Bitmap spr = frames[frameIdx];

        float runnerSize = (evoStage == 2 ? 98f : (evoStage == 1 ? 82f : 74f)) * d;
        float runnerCx = w * 0.50f;
        float crownY = ballCy - ballRadius + (evoStage == 2 ? 12f * d : 8f * d);
        float bob = smoothSpeed > 12f
            ? -(float) Math.abs(Math.sin(animPhase * Math.PI * 0.5)) * (evoStage == 2 ? 7f : 4f) * d
            : -(float) Math.sin(idleBounce) * 2.5f * d;

        // Subtle flame spark trail behind the running Pokémon on faster scrolls
        for (int i = 0; i < SPARK_COUNT; i++) {
            if (sparkLife[i] <= 0f) continue;
            float alpha = sparkLife[i];
            float sx = runnerCx - facingDir * (22f * d + (1f - alpha) * 28f * d) + sparkX[i] * d;
            float sy = crownY - runnerSize * 0.38f + sparkY[i] * d - (1f - alpha) * 14f * d;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((Math.round(alpha * 230f) << 24) | 0xFFB703);
            c.drawCircle(sx, sy, (2.2f + alpha * 3.0f) * d, paint);
        }

        if (spr != null && !spr.isRecycled()) {
            c.save();
            c.translate(runnerCx, crownY + bob - runnerSize * 0.5f);
            // Flip cleanly horizontally to match clockwise (right) vs counterclockwise (left) direction!
            c.scale(facingDir, 1f);
            // Tiny dynamic forward lean when sprinting
            float lean = Math.min(10f, smoothSpeed / 220f);
            c.rotate(lean);
            dstRect.set(-runnerSize * 0.5f, -runnerSize * 0.5f, runnerSize * 0.5f, runnerSize * 0.5f);
            srcRect.set(0, 0, spr.getWidth(), spr.getHeight());
            c.drawBitmap(spr, srcRect, dstRect, paint);
            c.restore();
        }

        // 6. Clean Evo Stage label tucked below the Poké Ball ("CHARMANDER" / "CHARMELEON" / "CHARIZARD")
        String stageName = (evoStage == 2) ? "CHARIZARD" : (evoStage == 1 ? "CHARMELEON" : "CHARMANDER");
        String dirArrow = smoothSpeed > 12f ? (facingDir > 0 ? " ↻" : " ↺") : "";
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(9.5f * d);
        textPaint.setColor(evoStage == 2 ? 0xFFFF6B6B : (evoStage == 1 ? 0xFFFFA542 : 0xFFFFD036));
        c.drawText(stageName + dirArrow, w * 0.52f, ballCy + ballRadius + 20f * d, textPaint);
    }
}
