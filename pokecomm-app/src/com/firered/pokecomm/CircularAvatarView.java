package com.firered.pokecomm;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.View;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Razor-sharp anti-aliased circular avatar view with glowing DEX-OS status ring.
 * Prioritizes the contact's real default phone photo (PHOTO_URI / PHOTO_THUMBNAIL_URI)
 * via an in-memory LruCache + async loader, falling back to Pokémon Trainer portraits
 * ONLY when no contact photo exists.
 */
public final class CircularAvatarView extends View {

    private static final LruCache<String, Bitmap> PHOTO_CACHE = new LruCache<String, Bitmap>(96) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return 1;
        }
    };
    private static final LruCache<Integer, Bitmap> RES_CACHE = new LruCache<Integer, Bitmap>(24) {
        @Override
        protected int sizeOf(Integer key, Bitmap value) {
            return 1;
        }
    };
    private static final LruCache<String, Bitmap> ASSET_CACHE = new LruCache<String, Bitmap>(160) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return 1;
        }
    };
    private static final Set<String> FAILED_URIS = Collections.synchronizedSet(new HashSet<String>());
    private static final ExecutorService PHOTO_EXEC = Executors.newFixedThreadPool(3);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private int fallbackResId;
    private String boundPhotoUri;
    private Bitmap activeBmp;
    private int ringColor = 0xFF38D9F5;
    private boolean showOnlineDot = false;
    private int dotColor = 0xFF2AE888;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clipPath = new Path();
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    public CircularAvatarView(Context ctx) {
        super(ctx);
    }

    public void setAvatar(int drawableResId, int ringColor, boolean showDot, int dotColor) {
        setContactAvatar(null, drawableResId, ringColor, showDot, dotColor);
    }

    public void setAssetAvatar(final String assetPath, int ringColor, boolean showDot, int dotColor) {
        this.ringColor = ringColor;
        this.showOnlineDot = showDot;
        this.dotColor = dotColor;
        this.boundPhotoUri = "asset://" + assetPath;

        if (!TextUtils.isEmpty(assetPath)) {
            Bitmap cached = ASSET_CACHE.get(assetPath);
            if (cached != null && !cached.isRecycled()) {
                this.activeBmp = cached;
                invalidate();
                return;
            }
            this.activeBmp = null;
            invalidate();
            final String matchKey = this.boundPhotoUri;
            final Context appCtx = getContext().getApplicationContext();
            PHOTO_EXEC.execute(new Runnable() {
                @Override
                public void run() {
                    Bitmap decoded = decodeAssetBitmap(appCtx, assetPath);
                    if (decoded != null) {
                        ASSET_CACHE.put(assetPath, decoded);
                        final Bitmap finalBmp = decoded;
                        MAIN_HANDLER.post(new Runnable() {
                            @Override
                            public void run() {
                                if (matchKey.equals(boundPhotoUri)) {
                                    activeBmp = finalBmp;
                                    invalidate();
                                }
                            }
                        });
                    }
                }
            });
        } else {
            this.activeBmp = null;
            invalidate();
        }
    }

    private static Bitmap decodeAssetBitmap(Context ctx, String assetPath) {
        InputStream in = null;
        try {
            in = ctx.getAssets().open(assetPath);
            return BitmapFactory.decodeStream(in);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public void setContactAvatar(final String photoUri, int fallbackTrainerResId, int ringColor, boolean showDot, int dotColor) {
        this.ringColor = ringColor;
        this.showOnlineDot = showDot;
        this.dotColor = dotColor;
        this.fallbackResId = fallbackTrainerResId;
        this.boundPhotoUri = photoUri;

        if (!TextUtils.isEmpty(photoUri) && !FAILED_URIS.contains(photoUri)) {
            Bitmap cached = PHOTO_CACHE.get(photoUri);
            if (cached != null && !cached.isRecycled()) {
                this.activeBmp = cached;
                invalidate();
                return;
            }
            // Show trainer fallback on frame 0 while real photo decodes off the UI thread
            this.activeBmp = loadResBitmap(fallbackTrainerResId);
            invalidate();

            final Context appCtx = getContext().getApplicationContext();
            PHOTO_EXEC.execute(new Runnable() {
                @Override
                public void run() {
                    Bitmap decoded = decodeContactPhoto(appCtx, photoUri);
                    if (decoded != null) {
                        PHOTO_CACHE.put(photoUri, decoded);
                        final Bitmap finalBmp = decoded;
                        post(new Runnable() {
                            @Override
                            public void run() {
                                if (photoUri.equals(boundPhotoUri)) {
                                    activeBmp = finalBmp;
                                    invalidate();
                                }
                            }
                        });
                    } else {
                        FAILED_URIS.add(photoUri);
                    }
                }
            });
        } else {
            this.activeBmp = loadResBitmap(fallbackTrainerResId);
            invalidate();
        }
    }

    private Bitmap loadResBitmap(int resId) {
        if (resId == 0) return null;
        Bitmap b = RES_CACHE.get(resId);
        if (b != null && !b.isRecycled()) return b;
        try {
            b = BitmapFactory.decodeResource(getResources(), resId);
            if (b != null) RES_CACHE.put(resId, b);
        } catch (Throwable ignored) {
        }
        return b;
    }

    private static Bitmap decodeContactPhoto(Context ctx, String uriStr) {
        InputStream in = null;
        try {
            Uri uri = Uri.parse(uriStr);
            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            Bitmap raw = BitmapFactory.decodeStream(in);
            if (raw == null) return null;
            int w = raw.getWidth();
            int h = raw.getHeight();
            if (w <= 0 || h <= 0) return null;

            // Center-crop square and scale down cleanly to max 256x256 for crisp 120Hz rendering
            int side = Math.min(w, h);
            int x = (w - side) / 2;
            int y = (h - side) / 2;
            Bitmap sq = (x == 0 && y == 0 && w == h) ? raw : Bitmap.createBitmap(raw, x, y, side, side);
            if (sq != raw) raw.recycle();
            if (side > 256) {
                Bitmap scaled = Bitmap.createScaledBitmap(sq, 256, 256, true);
                if (scaled != sq) sq.recycle();
                return scaled;
            }
            return sq;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) {}
            }
        }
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

        // Clipped circular image (center-cropped cleanly even for non-square drawables)
        if (activeBmp != null && !activeBmp.isRecycled()) {
            c.save();
            clipPath.reset();
            clipPath.addCircle(cx, cy, rInner, Path.Direction.CW);
            c.clipPath(clipPath);
            int bw = activeBmp.getWidth();
            int bh = activeBmp.getHeight();
            int side = Math.min(bw, bh);
            int sx = (bw - side) / 2;
            int sy = (bh - side) / 2;
            srcRect.set(sx, sy, sx + side, sy + side);
            dstRect.set(cx - rInner, cy - rInner, cx + rInner, cy + rInner);
            c.drawBitmap(activeBmp, srcRect, dstRect, paint);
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
