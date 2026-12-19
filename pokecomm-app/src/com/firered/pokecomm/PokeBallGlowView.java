package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import java.io.InputStream;
import java.util.Locale;

/**
 * Frame-accurate, 120Hz bidirectional Poké Ball Video Scrubber powered by the user's
 * custom neon-cyan Poké Ball reference video (trimmed cleanly from t=0.50s to remove
 * any baked-in clock/dock starting frames -> 48 flat assets pba_00.jpg .. pba_47.jpg).
 *
 *   - Swipe UP   -> Plays forward (00 -> 47): silk ribbon sweeps up -> neon rim ignites -> plasma surge!
 *   - Swipe DOWN -> Plays smoothly IN REVERSE (47 -> 00) back to the pure resting wallpaper!
 *   - At rest (p=0.0) -> alpha=0 so native 1440x3120 wall_homescreen_amoled.jpg stays razor-sharp.
 */
public final class PokeBallGlowView extends View {

    public static final int FRAME_COUNT = 48;

    private final Bitmap[] frames = new Bitmap[FRAME_COUNT];
    private volatile boolean preloadStarted = false;
    private volatile boolean disposed = false;

    private float progress = 0f; // 0.0 (resting Home) -> 1.0 (full neon plasma / Drawer open)
    private float idlePhase = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    public PokeBallGlowView(Context ctx) {
        super(ctx);
        startPreload(ctx.getApplicationContext());
    }

    private void startPreload(final Context appCtx) {
        if (preloadStarted) return;
        preloadStarted = true;

        // Decode frame 0 immediately so the very first swipe pixel has zero delay
        frames[0] = decodeFrame(appCtx, 0);

        Thread loader = new Thread(new Runnable() {
            @Override
            public void run() {
                for (int i = 1; i < FRAME_COUNT && !disposed; i++) {
                    if (frames[i] == null) {
                        frames[i] = decodeFrame(appCtx, i);
                    }
                }
                if (!disposed) {
                    post(new Runnable() {
                        @Override public void run() { invalidate(); }
                    });
                }
            }
        }, "PokeBallAnimPreloader");
        loader.setPriority(Thread.NORM_PRIORITY - 1);
        loader.setDaemon(true);
        loader.start();
    }

    private static Bitmap decodeFrame(Context ctx, int idx) {
        InputStream in = null;
        try {
            String path = String.format(Locale.US, "pba_%02d.jpg", idx);
            in = ctx.getAssets().open(path);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.RGB_565; // ultra-fast, half memory, lossless for dark neon frames
            return BitmapFactory.decodeStream(in, null, opts);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public void setGlowProgress(float p) {
        float clamped = Math.max(0f, Math.min(1f, p));
        if (Math.abs(clamped - progress) > 0.001f) {
            progress = clamped;
            invalidate();
        }
    }

    public float getGlowProgress() {
        return progress;
    }

    public void setIdlePhase(float phase) {
        idlePhase = phase;
        // Keep wallpaper spotless at rest — subtle ambient breathing glow only if desired
    }

    public void releaseBitmaps() {
        disposed = true;
        for (int i = 0; i < FRAME_COUNT; i++) {
            Bitmap b = frames[i];
            frames[i] = null;
            if (b != null && !b.isRecycled()) b.recycle();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float p = progress;
        if (p <= 0.003f) {
            // Pure native 1440x3120 wallpaper at rest!
            return;
        }

        // Smooth crossfade over the very first 6% so transition from wall_homescreen_amoled.jpg is seamless
        float alpha01 = Math.min(1f, p / 0.06f);
        float animPos = Math.max(0f, Math.min(1f, (p - 0.02f) / 0.98f));
        int idx = Math.round(animPos * (FRAME_COUNT - 1));
        if (idx < 0) idx = 0;
        if (idx >= FRAME_COUNT) idx = FRAME_COUNT - 1;

        Bitmap bmp = frames[idx];
        // Fallback to nearest loaded frame if preload is still finishing first milliseconds
        if (bmp == null || bmp.isRecycled()) {
            for (int d = 1; d < FRAME_COUNT; d++) {
                if (idx - d >= 0 && frames[idx - d] != null && !frames[idx - d].isRecycled()) {
                    bmp = frames[idx - d];
                    break;
                }
                if (idx + d < FRAME_COUNT && frames[idx + d] != null && !frames[idx + d].isRecycled()) {
                    bmp = frames[idx + d];
                    break;
                }
            }
        }
        if (bmp == null || bmp.isRecycled()) return;

        // Draw exact CENTER_CROP full-bleed across any phone aspect ratio (S24 Ultra 1440x3120 / API 35 1344x2992)
        int bw = bmp.getWidth();
        int bh = bmp.getHeight();
        float scale = Math.max((float) w / bw, (float) h / bh);
        float drawW = bw * scale;
        float drawH = bh * scale;
        float left = (w - drawW) * 0.5f;
        float top = (h - drawH) * 0.5f;

        srcRect.set(0, 0, bw, bh);
        dstRect.set(left, top, left + drawW, top + drawH);

        paint.setAlpha(Math.round(alpha01 * 255f));
        c.drawBitmap(bmp, srcRect, dstRect, paint);
        paint.setAlpha(255);
    }
}
