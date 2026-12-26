package com.firered.pokecomm;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.io.InputStream;
import java.util.Locale;

/**
 * Right-side Interactive Poké Ball Scroll Wheel + 60-Frame Evolution Companion!
 *   - 4 equal 25% scroll-length stages across the App List:
 *       *  0% – 25% -> CHARMANDER     (15-frame run cycle)
 *       * 25% – 50% -> CHARMELEON     (15-frame run cycle)
 *       * 50% – 75% -> CHARIZARD      (15-frame soaring wingbeat cycle)
 *       * 75% –100% -> CHARIZARD X    (15-frame blue-flame wingbeat cycle)
 *   - Scroll down -> Poké Ball rotates CLOCKWISE, runner faces LEFT (running against top roll)
 *   - Scroll up   -> Poké Ball rotates COUNTERCLOCKWISE, runner faces RIGHT
 *   - Poké Ball Release Transition:
 *       * Whenever crossing a 25% boundary, the outgoing Pokémon illuminates into a
 *         glowing red silhouette pulled by a Poké Ball light beam, bursts in a crimson-white
 *         flash ring, and the incoming Pokémon emerges as a glowing red silhouette before
 *         materializing into full HD color!
 */
public final class PokeScrollWheelView extends View {

    public interface OnScrubListener {
        void onScrubFraction(float fraction01);
    }

    private static final int STAGE_COUNT = 4;
    private static final int FRAMES_PER_STAGE = 15;

    private static final String[] STAGE_NAMES = {
        "CHARMANDER", "CHARMELEON", "CHARIZARD", "CHARIZARD X"
    };
    private static final int[] STAGE_AURA_COLORS = {
        0xFFFFB703, // Amber-gold (Charmander)
        0xFFFF6B1A, // Fiery orange (Charmeleon)
        0xFFE63946, // Blazing crimson (Charizard)
        0xFF2BC8FF  // Electric blue flame (Mega Charizard X)
    };
    private static final int[] STAGE_LABEL_COLORS = {
        0xFFFFD036,
        0xFFFF9B42,
        0xFFFF6B6B,
        0xFF5CE1FF
    };
    // Size scaling in dp for clear visual growth across evolution stages
    private static final float[] STAGE_SIZE_DP = { 76f, 84f, 102f, 106f };
    private static final float[] STAGE_CROWN_OFFSET_DP = { 8f, 9f, 14f, 14f };

    private final Bitmap wheelBmp;
    private final Bitmap[][] stageFrames = new Bitmap[STAGE_COUNT][FRAMES_PER_STAGE];
    private volatile boolean released = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint silPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final RectF trackOval = new RectF();
    private final Path beamPath = new Path();

    // Cached color filters so zero per-frame allocations occur during red glow transition
    private final PorterDuffColorFilter redOuterGlowFilter =
        new PorterDuffColorFilter(0xFFFF1A2B, PorterDuff.Mode.SRC_IN);
    private final PorterDuffColorFilter redCoreFilter =
        new PorterDuffColorFilter(0xFFFF3344, PorterDuff.Mode.SRC_IN);
    private final PorterDuffColorFilter redHotWhiteFilter =
        new PorterDuffColorFilter(0xFFFFD6DA, PorterDuff.Mode.SRC_IN);

    private float wheelAngleDeg = 0f;
    private float velocityPxPerSec = 0f;
    private float smoothSpeed = 0f;
    private float scrollAnimHoldSec = 0f; // keeps run cycle alive smoothly through slow drags & direction flips
    private boolean loopScheduled = false;
    private int facingDir = -1; // -1 = left (clockwise / scroll down), +1 = right (counterclockwise / scroll up)
    private float animPhase = 0f;
    private float idleBounce = 0f;
    private float scrollFraction = 0f; // 0..1 across total app list scroll length
    private String activeLetter = "A";
    private long lastTickMs = 0L;
    private boolean isDraggingWheel = false;
    private OnScrubListener scrubListener;

    // 4-stage equal 25% evolution state + glowing red Poké Ball release transition
    private int activeStage = 0;      // currently committed target stage (0..3)
    private int fromStage = 0;        // outgoing stage during transition
    private int toStage = 0;          // incoming stage during transition
    private int queuedStage = -1;     // if user scrolls across another boundary mid-flash
    private boolean transActive = false;
    private float transElapsed = 0f;
    private static final float TRANS_DURATION_SEC = 0.56f;

    // Tiny flame/ember sparks trailing behind the runner during fast scrolls
    private static final int SPARK_COUNT = 10;
    private final float[] sparkLife = new float[SPARK_COUNT];
    private final float[] sparkX = new float[SPARK_COUNT];
    private final float[] sparkY = new float[SPARK_COUNT];
    private int nextSpark = 0;

    // Gentle Route 1 drifting golden-lime forest fireflies
    private static final int FLY_COUNT = 9;
    private final float[] flyX = { 0.18f, 0.72f, 0.34f, 0.85f, 0.24f, 0.62f, 0.45f, 0.78f, 0.14f };
    private final float[] flyY = { 0.16f, 0.22f, 0.31f, 0.38f, 0.46f, 0.72f, 0.80f, 0.88f, 0.92f };
    private final float[] flyPhase = { 0.2f, 1.5f, 2.8f, 4.1f, 5.2f, 0.9f, 2.1f, 3.6f, 4.9f };
    private final Path grassCapPath = new Path();
    private final RectF rpgBarRect = new RectF();
    private float ambientTime = 0f;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            loopScheduled = false;
            if (released) return;
            long now = System.currentTimeMillis();
            float dt = lastTickMs == 0 ? 0.016f : Math.min(0.05f, (now - lastTickMs) / 1000f);
            lastTickMs = now;

            // Smooth velocity & hold decay so short drags and reversals NEVER freeze the runner!
            velocityPxPerSec *= (float) Math.pow(0.08, dt);
            if (Math.abs(velocityPxPerSec) < 6f) velocityPxPerSec = 0f;
            if (scrollAnimHoldSec > 0f) scrollAnimHoldSec = Math.max(0f, scrollAnimHoldSec - dt);

            float absV = Math.abs(velocityPxPerSec);
            smoothSpeed += (absV - smoothSpeed) * Math.min(1f, dt * 10f);
            ambientTime += dt;

            // Check desired stage from user preference or equal 25% scroll bands
            int desiredStage = resolveDesiredStage();
            if (desiredStage != activeStage) {
                if (!transActive) {
                    startEvolutionTransition(activeStage, desiredStage);
                } else {
                    queuedStage = desiredStage;
                }
                activeStage = desiredStage;
            }

            // Advance glowing red Poké Ball release transition
            if (transActive) {
                transElapsed += dt;
                if (transElapsed >= TRANS_DURATION_SEC) {
                    transActive = false;
                    fromStage = toStage;
                    if (queuedStage >= 0 && queuedStage != toStage) {
                        int next = queuedStage;
                        queuedStage = -1;
                        startEvolutionTransition(toStage, next);
                    } else {
                        queuedStage = -1;
                    }
                }
            }

            // 15-frame fluid sprite animation playback
            int displayStage = transActive ? (transElapsed < TRANS_DURATION_SEC * 0.48f ? fromStage : toStage) : activeStage;
            boolean isRunningNow = (smoothSpeed > 10f) || (scrollAnimHoldSec > 0f);
            if (isRunningNow) {
                // Full energetic 15-frame cycle when scrolling (12 to 26 fps!)
                float effectiveSpeed = Math.max(smoothSpeed, scrollAnimHoldSec > 0f ? 260f : 0f);
                float fps = 12f + Math.min(14f, effectiveSpeed / 130f);
                animPhase = (animPhase + dt * fps) % FRAMES_PER_STAGE;
                if (smoothSpeed > 220f && Math.random() < (smoothSpeed / 1800f)) {
                    sparkLife[nextSpark] = 1f;
                    sparkX[nextSpark] = (float) ((Math.random() - 0.5) * 24f);
                    sparkY[nextSpark] = (float) ((Math.random() - 0.5) * 22f);
                    nextSpark = (nextSpark + 1) % SPARK_COUNT;
                }
            } else {
                idleBounce += dt * 3.1f;
                // Keep flying stages gracefully flapping even when idle
                float idleFps = (displayStage >= 2) ? 7.5f : 0f;
                if (idleFps > 0f) {
                    animPhase = (animPhase + dt * idleFps) % FRAMES_PER_STAGE;
                } else {
                    // Gently hold neutral stride instead of snapping abruptly to frame 0 mid-scroll
                    animPhase = 0f;
                }
            }

            boolean anySparkAlive = false;
            for (int i = 0; i < SPARK_COUNT; i++) {
                if (sparkLife[i] > 0f) {
                    sparkLife[i] = Math.max(0f, sparkLife[i] - dt * 2.2f);
                    anySparkAlive = true;
                }
            }

            invalidate();
            boolean fast = transActive || isRunningNow || anySparkAlive || displayStage >= 2;
            if (isShown() || transActive || isRunningNow || anySparkAlive) {
                loopScheduled = true;
                postDelayed(this, fast ? 16L : 50L);
            }
        }
    };

    public PokeScrollWheelView(Context ctx) {
        super(ctx);
        wheelBmp = BitmapFactory.decodeResource(getResources(), R.drawable.launcher_pokeball_wheel);

        // Decode Stage 0 (Charmander) synchronously so first frame renders immediately!
        final AssetManager am = ctx.getAssets();
        decodeStageFrames(am, 0);

        // Decode Stages 1, 2, 3 asynchronously in background (~20ms) so drawer opens instantaneously
        new Thread(new Runnable() {
            @Override
            public void run() {
                for (int s = 1; s < STAGE_COUNT; s++) {
                    if (released) return;
                    decodeStageFrames(am, s);
                }
                postInvalidate();
            }
        }, "FireRedSpriteLoader").start();
    }

    private void decodeStageFrames(AssetManager am, int stage) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        for (int f = 0; f < FRAMES_PER_STAGE; f++) {
            if (released) return;
            String name = String.format(Locale.US, "sp_%d_%02d.png", stage, f);
            InputStream is = null;
            try {
                is = am.open(name);
                Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
                if (!released) {
                    stageFrames[stage][f] = bmp;
                } else if (bmp != null) {
                    bmp.recycle();
                }
            } catch (Throwable ignored) {
            } finally {
                if (is != null) {
                    try { is.close(); } catch (Throwable ignored) {}
                }
            }
        }
    }

    private int resolveDesiredStage() {
        int mode = GbaPrefs.getLauncherRunnerMode(getContext());
        if (mode == GbaPrefs.RUNNER_CHARMANDER) return 0;
        if (mode == GbaPrefs.RUNNER_CHARIZARD)  return 2;
        // Equal 25% scroll shares across total App List length:
        // [0.00..0.25) -> 0 (Charmander)
        // [0.25..0.50) -> 1 (Charmeleon)
        // [0.50..0.75) -> 2 (Charizard)
        // [0.75..1.00] -> 3 (Mega Charizard X)
        if (scrollFraction < 0.25f) return 0;
        if (scrollFraction < 0.50f) return 1;
        if (scrollFraction < 0.75f) return 2;
        return 3;
    }

    private void startEvolutionTransition(int from, int to) {
        this.fromStage = from;
        this.toStage = to;
        this.transElapsed = 0f;
        this.transActive = true;
    }

    public void setOnScrubListener(OnScrubListener listener) {
        this.scrubListener = listener;
    }

    public void onListScrolled(float dyPx, float fraction01, String letter) {
        if (Math.abs(dyPx) > 0.2f) {
            // Scroll down (dyPx > 0) => CLOCKWISE (+angle) & runner faces LEFT (-1)
            // Scroll up   (dyPx < 0) => COUNTERCLOCKWISE (-angle) & runner faces RIGHT (+1)
            wheelAngleDeg += dyPx * 0.24f;
            int newDir = dyPx >= 0f ? -1 : 1;
            facingDir = newDir;

            // Advance sprite run cycle directly from actual scroll distance so even slow drags animate smoothly!
            animPhase = (animPhase + Math.abs(dyPx) / 26f) % FRAMES_PER_STAGE;

            // Preserve peak momentum so a tiny trailing delta never kills the running cycle
            float instV = Math.max(-3600f, Math.min(3600f, dyPx * 48f));
            if (Math.signum(instV) != Math.signum(velocityPxPerSec) || Math.abs(instV) >= Math.abs(velocityPxPerSec) * 0.45f) {
                velocityPxPerSec = instV;
            }
            if (Math.abs(velocityPxPerSec) < 260f) {
                velocityPxPerSec = newDir * -260f;
            }
            smoothSpeed = Math.max(smoothSpeed, Math.abs(velocityPxPerSec) * 0.65f);
            scrollAnimHoldSec = 0.28f;
        }
        scrollFraction = Math.max(0f, Math.min(1f, fraction01));
        if (letter != null && !letter.isEmpty()) {
            activeLetter = letter.substring(0, 1).toUpperCase(Locale.US);
        }

        // Trigger immediately inside scroll callback for zero-latency flash response
        int desired = resolveDesiredStage();
        if (desired != activeStage) {
            if (!transActive) {
                startEvolutionTransition(activeStage, desired);
            } else {
                queuedStage = desired;
            }
            activeStage = desired;
        }
        ensureLoopRunning();
        invalidate();
    }

    private void ensureLoopRunning() {
        if (released || loopScheduled) return;
        loopScheduled = true;
        lastTickMs = System.currentTimeMillis();
        post(tickRunnable);
    }

    public void releaseBitmaps() {
        released = true;
        stopLoop();
        for (int s = 0; s < STAGE_COUNT; s++) {
            for (int f = 0; f < FRAMES_PER_STAGE; f++) {
                Bitmap b = stageFrames[s][f];
                stageFrames[s][f] = null;
                if (b != null && !b.isRecycled()) b.recycle();
            }
        }
    }

    public void startLoop() {
        removeCallbacks(tickRunnable);
        loopScheduled = true;
        lastTickMs = System.currentTimeMillis();
        post(tickRunnable);
    }

    public void stopLoop() {
        loopScheduled = false;
        removeCallbacks(tickRunnable);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startLoop();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == View.VISIBLE && !released) {
            ensureLoopRunning();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == View.VISIBLE && !released) {
            ensureLoopRunning();
        }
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
            float frac = Math.max(0f, Math.min(1f, (event.getY() - h * 0.22f) / (h * 0.58f)));
            float delta = frac - scrollFraction;
            wheelAngleDeg += delta * 260f;
            if (Math.abs(delta) > 0.002f) {
                facingDir = delta > 0f ? -1 : 1;
                velocityPxPerSec = delta > 0f ? 1500f : -1500f;
                smoothSpeed = Math.max(smoothSpeed, 900f);
                animPhase = (animPhase + Math.abs(delta) * 28f) % FRAMES_PER_STAGE;
                scrollAnimHoldSec = 0.28f;
            }
            scrollFraction = frac;
            int desired = resolveDesiredStage();
            if (desired != activeStage) {
                if (!transActive) {
                    startEvolutionTransition(activeStage, desired);
                } else {
                    queuedStage = desired;
                }
                activeStage = desired;
            }
            scrubListener.onScrubFraction(frac);
            ensureLoopRunning();
            invalidate();
            return true;
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            isDraggingWheel = false;
            return true;
        }
        return super.onTouchEvent(event);
    }

    private Bitmap getStageFrame(int stage, int frameIdx) {
        int s = Math.max(0, Math.min(STAGE_COUNT - 1, stage));
        int f = ((frameIdx % FRAMES_PER_STAGE) + FRAMES_PER_STAGE) % FRAMES_PER_STAGE;
        Bitmap b = stageFrames[s][f];
        if (b != null && !b.isRecycled()) return b;
        // Fallback to first loaded frame of that stage or stage 0 so view never blinks empty
        for (int i = 0; i < FRAMES_PER_STAGE; i++) {
            Bitmap cand = stageFrames[s][i];
            if (cand != null && !cand.isRecycled()) return cand;
        }
        return stageFrames[0][0];
    }

    /**
     * Draws a Pokémon sprite with optional glowing red Poké Ball energy silhouette overlay.
     *   silStrength = 0..1: 0 = full natural HD color, 1 = pure glowing crimson energy silhouette.
     *   glowAlpha   = 0..1: intensity of layered shape-hugging outer red luminescence.
     */
    private void drawPokemonWithRedGlow(
            Canvas c, Bitmap spr, float cx, float baseY, float sizePx,
            int dir, float leanDeg, float scaleMult, float silStrength, float glowAlpha) {
        if (spr == null || spr.isRecycled()) return;
        float drawSize = sizePx * scaleMult;
        srcRect.set(0, 0, spr.getWidth(), spr.getHeight());
        dstRect.set(-drawSize * 0.5f, -drawSize * 0.5f, drawSize * 0.5f, drawSize * 0.5f);

        c.save();
        c.translate(cx, baseY - drawSize * 0.5f);
        c.scale(dir, 1f);
        c.rotate(leanDeg);

        // 1. Layered outer red silhouette bloom (shape-hugging glow with zero BlurMaskFilter cost!)
        if (glowAlpha > 0.02f) {
            glowPaint.setColorFilter(redOuterGlowFilter);
            float[] bloomScales = { 1.18f, 1.11f, 1.05f };
            float[] bloomAlphas = { 0.24f, 0.36f, 0.50f };
            for (int i = 0; i < bloomScales.length; i++) {
                float bs = drawSize * bloomScales[i];
                dstRect.set(-bs * 0.5f, -bs * 0.5f, bs * 0.5f, bs * 0.5f);
                glowPaint.setAlpha(Math.min(255, Math.round(glowAlpha * bloomAlphas[i] * 255f)));
                c.drawBitmap(spr, srcRect, dstRect, glowPaint);
            }
            dstRect.set(-drawSize * 0.5f, -drawSize * 0.5f, drawSize * 0.5f, drawSize * 0.5f);
        }

        // 2. Full HD colored sprite underneath (fades out softly as red energy overtakes it)
        if (silStrength < 0.99f) {
            paint.setAlpha(Math.round((1f - silStrength * 0.85f) * 255f));
            c.drawBitmap(spr, srcRect, dstRect, paint);
            paint.setAlpha(255);
        }

        // 3. Solid glowing Poké Ball red silhouette (+ hot pinkish-white peak flash!)
        if (silStrength > 0.01f) {
            silPaint.setColorFilter(silStrength > 0.82f ? redHotWhiteFilter : redCoreFilter);
            silPaint.setAlpha(Math.min(255, Math.round(silStrength * 255f)));
            c.drawBitmap(spr, srcRect, dstRect, silPaint);
            if (silStrength > 0.65f) {
                // Inner crimson rim pulse over hot-white core for authentic anime Poké Ball glow
                silPaint.setColorFilter(redOuterGlowFilter);
                silPaint.setAlpha(Math.min(255, Math.round((silStrength - 0.55f) * 200f)));
                float innerS = drawSize * 1.03f;
                dstRect.set(-innerS * 0.5f, -innerS * 0.5f, innerS * 0.5f, innerS * 0.5f);
                c.drawBitmap(spr, srcRect, dstRect, silPaint);
            }
        }

        c.restore();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float ballRadius = Math.min(w * 0.86f, h * 0.22f);
        float ballCx = w * 0.72f;
        float ballCy = h * 0.57f;

        // Determine currently shown stage for aura/label coloring
        float tp = transActive ? Math.max(0f, Math.min(1f, transElapsed / TRANS_DURATION_SEC)) : 0f;
        int visualStage = transActive ? (tp < 0.48f ? fromStage : toStage) : activeStage;

        // 0. Gentle drifting Route 1 forest fireflies
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < FLY_COUNT; i++) {
            float fx = (flyX[i] + (float) Math.sin(ambientTime * 0.65f + flyPhase[i]) * 0.05f) * w;
            float fy = (flyY[i] + (float) Math.cos(ambientTime * 0.48f + flyPhase[i]) * 0.025f) * h;
            float glow = 0.45f + 0.55f * (float) Math.sin(ambientTime * 2.2f + flyPhase[i] * 1.7f);
            paint.setColor((Math.round(glow * 120f) << 24) | 0xD8FF6B);
            c.drawCircle(fx, fy, 4.8f * d, paint);
            paint.setColor((Math.round(glow * 235f) << 24) | 0xFFF2A6);
            c.drawCircle(fx, fy, 1.8f * d, paint);
        }

        // 1. Dynamic Aura behind the spinning Poké Ball (flares bright crimson during release!)
        float energy = Math.min(1f, smoothSpeed / 1500f);
        float flashIntensity = transActive ? (float) Math.sin(tp * Math.PI) : 0f;
        int auraCol = transActive ? 0xFFFF1F32 : STAGE_AURA_COLORS[visualStage];
        float auraR = ballRadius * (1.28f + energy * 0.22f + flashIntensity * 0.42f);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(
            ballCx, ballCy, auraR,
            new int[] {
                (Math.round((0.20f + energy * 0.36f + flashIntensity * 0.42f) * 255) << 24) | (auraCol & 0x00FFFFFF),
                0x00000000
            },
            new float[] { 0.42f, 1f },
            Shader.TileMode.CLAMP
        ));
        c.drawCircle(ballCx, ballCy, auraR, paint);
        paint.setShader(null);

        // 2. Curved 4-Segment Scroll Track (equal 25% color-coded bands!)
        float trackR = ballRadius + 10f * d;
        trackOval.set(ballCx - trackR, ballCy - trackR, ballCx + trackR, ballCy + trackR);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.6f * d);
        float totalArc = 124f;
        float segArc = totalArc / 4f; // 31 deg each = exact 25% share
        for (int s = 0; s < 4; s++) {
            boolean isCurrent = (s == activeStage);
            int baseCol = STAGE_AURA_COLORS[s] & 0x00FFFFFF;
            paint.setColor(((isCurrent ? 0xCC : 0x3D) << 24) | baseCol);
            paint.setStrokeWidth((isCurrent ? 3.8f : 2.2f) * d);
            c.drawArc(trackOval, 118f + s * segArc + 1.2f, segArc - 2.4f, false, paint);
        }
        // Bright indicator tick on the exact scroll position
        paint.setStrokeWidth(4.5f * d);
        paint.setColor(isDraggingWheel ? 0xFFFFFFFF : STAGE_LABEL_COLORS[activeStage]);
        c.drawArc(trackOval, 118f + scrollFraction * (totalArc - 10f), 10f, false, paint);

        // 3. Rotating glossy 3D FireRed Poké Ball wheel
        if (wheelBmp != null && !wheelBmp.isRecycled()) {
            c.save();
            c.rotate(wheelAngleDeg, ballCx, ballCy);
            dstRect.set(ballCx - ballRadius, ballCy - ballRadius, ballCx + ballRadius, ballCy + ballRadius);
            srcRect.set(0, 0, wheelBmp.getWidth(), wheelBmp.getHeight());
            c.drawBitmap(wheelBmp, srcRect, dstRect, paint);
            c.restore();
        }

        // 3b. Nostalgic Route 1 Mossy Grass Ledge Cap curving across the top rim of the Poké Ball!
        drawGrassRim(c, ballCx, ballCy, ballRadius, d, 212f, 328f, true);
        drawGrassRim(c, ballCx, ballCy, ballRadius, d, 68f, 126f, false);

        // 4. Current Alphabet Letter pill tucked cleanly on the visible bottom-left rim
        float lx = Math.max(16f * d, ballCx - ballRadius * 0.62f);
        float ly = ballCy + ballRadius * 0.86f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xE816222C);
        c.drawCircle(lx, ly, 11.5f * d, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * d);
        paint.setColor(STAGE_LABEL_COLORS[visualStage]);
        c.drawCircle(lx, ly, 11.5f * d, paint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setTextSize(10.5f * d);
        textPaint.setColor(STAGE_LABEL_COLORS[visualStage]);
        c.drawText(activeLetter, lx, ly + 3.8f * d, textPaint);

        // 5. Companion Position & 15-Frame Index
        int frameIdx = ((int) animPhase) % FRAMES_PER_STAGE;
        float runnerCx = w * 0.50f;
        float bob = smoothSpeed > 12f
            ? -(float) Math.abs(Math.sin(animPhase * Math.PI * 0.4)) * (visualStage >= 2 ? 6f : 3.5f) * d
            : -(float) Math.sin(idleBounce) * (visualStage >= 2 ? 5f : 2.2f) * d;
        float lean = Math.min(9f, smoothSpeed / 260f);

        // 5a. Glowing Red Poké Ball Light Beam rising from the Poké Ball button during release transition!
        if (transActive) {
            float beamAlpha = (float) Math.sin(tp * Math.PI);
            float runnerSizeRef = STAGE_SIZE_DP[visualStage] * d;
            float crownTop = ballCy - ballRadius - runnerSizeRef * 0.88f;
            float beamW = runnerSizeRef * (0.48f + beamAlpha * 0.46f);

            beamPath.reset();
            beamPath.moveTo(ballCx - 8f * d, ballCy - 6f * d);
            beamPath.lineTo(ballCx + 8f * d, ballCy - 6f * d);
            beamPath.lineTo(runnerCx + beamW * 0.58f, crownTop);
            beamPath.lineTo(runnerCx - beamW * 0.58f, crownTop);
            beamPath.close();

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(
                ballCx, ballCy, runnerCx, crownTop,
                new int[] {
                    (Math.round(beamAlpha * 235f) << 24) | 0xFFFFFF,
                    (Math.round(beamAlpha * 210f) << 24) | 0xFF1F32,
                    (Math.round(beamAlpha * 65f) << 24) | 0xFF1F32,
                    0x00FF1F32
                },
                new float[] { 0f, 0.25f, 0.72f, 1f },
                Shader.TileMode.CLAMP
            ));
            c.drawPath(beamPath, paint);
            paint.setShader(null);
        }

        // 5b. Trailing flame/blue-flame sparks during fast scrolls
        int sparkCol = (visualStage == 3) ? 0x2BC8FF : (visualStage == 2 ? 0xFF4F2B : 0xFFB703);
        float crownRef = ballCy - ballRadius + STAGE_CROWN_OFFSET_DP[visualStage] * d;
        float sizeRef = STAGE_SIZE_DP[visualStage] * d;
        for (int i = 0; i < SPARK_COUNT; i++) {
            if (sparkLife[i] <= 0f) continue;
            float alpha = sparkLife[i];
            float sx = runnerCx - facingDir * (20f * d + (1f - alpha) * 30f * d) + sparkX[i] * d;
            float sy = crownRef - sizeRef * 0.36f + sparkY[i] * d - (1f - alpha) * 16f * d;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((Math.round(alpha * 230f) << 24) | sparkCol);
            c.drawCircle(sx, sy, (2.2f + alpha * 3.0f) * d, paint);
        }

        // 5c. Render Companion (Normal OR Glowing Red Silhouette Poké Ball Release Sequence!)
        if (!transActive) {
            float sprSize = STAGE_SIZE_DP[activeStage] * d;
            float crownY = ballCy - ballRadius + STAGE_CROWN_OFFSET_DP[activeStage] * d;
            Bitmap spr = getStageFrame(activeStage, frameIdx);
            drawPokemonWithRedGlow(c, spr, runnerCx, crownY + bob, sprSize, facingDir, lean, 1f, 0f, 0f);
        } else {
            if (tp < 0.48f) {
                // PHASE 1: Outgoing Pokémon glows bright solid red & pulls slightly toward Poké Ball!
                float p1 = tp / 0.48f; // 0..1
                float eased = p1 * p1;
                float silStr = Math.min(1f, p1 * 1.45f);
                float glowStr = Math.min(1f, p1 * 1.6f);
                float scalePull = 1f - 0.18f * eased;
                float sinkY = 12f * d * eased;
                float sprSize = STAGE_SIZE_DP[fromStage] * d;
                float crownY = ballCy - ballRadius + STAGE_CROWN_OFFSET_DP[fromStage] * d;
                Bitmap spr = getStageFrame(fromStage, frameIdx);
                drawPokemonWithRedGlow(c, spr, runnerCx, crownY + bob + sinkY, sprSize, facingDir, lean * 0.4f, scalePull, silStr, glowStr);
            } else {
                // PHASE 2: Incoming Pokémon emerges as a glowing red silhouette, expands, & materializes!
                float p2 = (tp - 0.48f) / 0.52f; // 0..1
                float easedOut = 1f - (1f - p2) * (1f - p2) * (1f - p2);
                // First 40% stays intense red silhouette, then fades cleanly into full crisp HD sprite!
                float silStr = p2 < 0.30f ? 1f : Math.max(0f, 1f - (p2 - 0.30f) / 0.70f);
                float glowStr = Math.max(0f, 1f - p2 * p2);
                // Slight elastic overshoot pop as it bursts out of the Poké Ball
                float scalePop = 0.72f + 0.35f * Math.min(1f, easedOut * 1.1f) - (p2 > 0.75f ? ((p2 - 0.75f) / 0.25f) * 0.07f : 0f);
                float liftY = (1f - easedOut) * 14f * d;
                float sprSize = STAGE_SIZE_DP[toStage] * d;
                float crownY = ballCy - ballRadius + STAGE_CROWN_OFFSET_DP[toStage] * d;
                Bitmap spr = getStageFrame(toStage, frameIdx);
                drawPokemonWithRedGlow(c, spr, runnerCx, crownY + bob + liftY, sprSize, facingDir, lean, scalePop, silStr, glowStr);
            }

            // 5d. Peak Poké Ball Red-White Flash Burst & Expanding Shockwave Ring (tp ~ 0.36..0.68)
            if (tp > 0.34f && tp < 0.74f) {
                float bp = (tp - 0.34f) / 0.40f; // 0..1
                float ringAlpha = (float) Math.sin(bp * Math.PI);
                float burstCy = crownRef - sizeRef * 0.46f;
                float ringR = (18f + bp * 76f) * d;

                // Soft glowing core flash right over the silhouette shape
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new RadialGradient(
                    runnerCx, burstCy, Math.max(1f, ringR * 0.95f),
                    new int[] {
                        (Math.round(ringAlpha * 235f) << 24) | 0xFFFFFF,
                        (Math.round(ringAlpha * 200f) << 24) | 0xFF2033,
                        0x00FF2033
                    },
                    new float[] { 0f, 0.38f, 1f },
                    Shader.TileMode.CLAMP
                ));
                c.drawCircle(runnerCx, burstCy, ringR * 0.95f, paint);
                paint.setShader(null);

                // Crisp expanding energy shockwave ring
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth((3.8f - bp * 2.4f) * d);
                paint.setColor((Math.round(ringAlpha * 230f) << 24) | 0xFF5462);
                c.drawCircle(runnerCx, burstCy, ringR, paint);
            }
        }

        // 6. Stage Name + Nostalgic Dual HP / EXP Bars tucked below the Poké Ball
        String dirArrow = smoothSpeed > 12f ? (facingDir < 0 ? " ↻" : " ↺") : "";
        int pct = Math.round(scrollFraction * 100f);
        float labelCx = w * 0.50f;
        float nameY = ballCy + ballRadius + 19f * d;
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(9.5f * d);
        textPaint.setColor(transActive ? 0xFFFF7A85 : STAGE_LABEL_COLORS[visualStage]);
        c.drawText(STAGE_NAMES[visualStage] + dirArrow, labelCx, nameY, textPaint);

        textPaint.setTextSize(7.6f * d);
        textPaint.setColor(0xCCE0ECF7);
        c.drawText(pct + "%  •  STAGE " + (visualStage + 1) + "/4", labelCx, nameY + 11f * d, textPaint);

        // Classic FireRed HP bar (full emerald green health) & EXP bar (scroll progress 0..100%!)
        float barW = Math.min(w * 0.62f, 82f * d);
        float bx0 = labelCx - barW * 0.5f + 10f * d;
        float bx1 = bx0 + barW;
        drawMiniRpgBar(c, "HP", bx0, nameY + 17f * d, bx1, 5.2f * d, 0.92f, 0xFF52E87A, d);
        float expFrac = Math.max(0.06f, (scrollFraction * 4f) - (float) Math.floor(scrollFraction * 3.999f));
        if (pct >= 100) expFrac = 1f;
        drawMiniRpgBar(c, "EXP", bx0, nameY + 26f * d, bx1, 5.0f * d, expFrac, STAGE_AURA_COLORS[visualStage] | 0xFF000000, d);
    }

    private void drawMiniRpgBar(Canvas c, String label, float bx0, float topY, float bx1, float bh, float frac, int fillCol, float d) {
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(6.8f * d);
        textPaint.setColor(0xFFE8C678);
        c.drawText(label, bx0 - 3.5f * d, topY + bh - 0.2f * d, textPaint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xDD101820);
        rpgBarRect.set(bx0 - 1f * d, topY - 1f * d, bx1 + 1f * d, topY + bh + 1f * d);
        c.drawRoundRect(rpgBarRect, 3f * d, 3f * d, paint);

        paint.setColor(0xFF283541);
        rpgBarRect.set(bx0, topY, bx1, topY + bh);
        c.drawRoundRect(rpgBarRect, 2.5f * d, 2.5f * d, paint);

        float endX = bx0 + (bx1 - bx0) * Math.max(0.04f, Math.min(1f, frac));
        paint.setColor(fillCol);
        rpgBarRect.set(bx0, topY, endX, topY + bh);
        c.drawRoundRect(rpgBarRect, 2.5f * d, 2.5f * d, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.75f * d);
        paint.setColor(0xAAFFECC4);
        rpgBarRect.set(bx0 - 0.6f * d, topY - 0.6f * d, bx1 + 0.6f * d, topY + bh + 0.6f * d);
        c.drawRoundRect(rpgBarRect, 3f * d, 3f * d, paint);
    }

    private void drawGrassRim(Canvas c, float cx, float cy, float radius, float d, float startDeg, float endDeg, boolean topArc) {
        int steps = topArc ? 20 : 12;
        int[] greens = { 0xFF2D6639, 0xFF47944C, 0xFF72C45B };
        paint.setStyle(Paint.Style.FILL);

        // Soft mossy dirt base strip
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((topArc ? 7.5f : 5.5f) * d);
        paint.setColor(topArc ? 0xCC563B28 : 0x993E2B1E);
        rpgBarRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        c.drawArc(rpgBarRect, startDeg + 4f, (endDeg - startDeg) - 8f, false, paint);

        // Individual grass blades fanning radially off the Poké Ball edge!
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < steps; i++) {
            float t = i / (float) (steps - 1);
            float deg = startDeg + t * (endDeg - startDeg);
            double rad = Math.toRadians(deg);
            float nx = (float) Math.cos(rad);
            float ny = (float) Math.sin(rad);
            float tx = -ny;
            float ty = nx;

            float arch = (float) Math.sin(t * Math.PI);
            float bladeH = (topArc ? 11.5f : 7.5f) * d * (0.45f + 0.55f * arch) * (((i % 3) == 0) ? 1.15f : 0.85f);
            float halfW = (topArc ? 4.4f : 3.4f) * d;
            float baseX = cx + nx * (radius - 2.5f * d);
            float baseY = cy + ny * (radius - 2.5f * d);
            float tipX = cx + nx * (radius + bladeH) + tx * ((i % 2 == 0) ? 2.5f : -2.5f) * d;
            float tipY = cy + ny * (radius + bladeH) + ty * ((i % 2 == 0) ? 2.5f : -2.5f) * d;

            grassCapPath.reset();
            grassCapPath.moveTo(baseX - tx * halfW, baseY - ty * halfW);
            grassCapPath.lineTo(tipX, tipY);
            grassCapPath.lineTo(baseX + tx * halfW, baseY + ty * halfW);
            grassCapPath.close();

            paint.setColor(greens[i % greens.length]);
            c.drawPath(grassCapPath, paint);
        }
    }
}
