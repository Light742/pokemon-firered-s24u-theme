package com.firered.pokecomm;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaPlayer;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;

import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * Shared OpenGL ES 2.0 rendering engine reused across:
 *   1. CharmanderWallpaperService (Lock Screen & Home Screen)
 *   2. CharmanderDreamService     (System Charging Screensaver + OLED drift)
 *   3. LiveWallSetupActivity      (Live preview, simulator & tail-tip calibrator)
 *
 * Features:
 *   - Dual-slot GPU crossfade (Slot A <-> Slot B, ~450ms) mixing OES video & 2D image textures
 *   - Dual hardware MediaPlayer handoff with first-frame gating (zero black frames!)
 *   - Animated WebP/GIF (ImageDecoder API 28+) & static PNG/JPG fallbacks
 *   - Center-crop UV scaling per slot (zero stretching on any aspect ratio)
 *   - ~550ms evolution white-flash bloom swapping media seamlessly at peak (t = 0.5)
 *   - 60fps additive GLSL procedural flame particle overlay (orange/red & electric blue plasma)
 *   - Live charging ambient energy pulse & optional cached HUD bitmap texture
 *   - OLED burn-in drift (±8dp shift every 2 minutes in DreamService mode)
 */
public final class CharmanderGLRenderer implements EglSurfaceController.Renderer {

    private static final float CROSSFADE_DURATION_SEC = 0.45f;
    private static final float EVOLUTION_DURATION_SEC = 1.18f;
    private static final float OLED_DRIFT_INTERVAL_SEC = 120f;

    // ---- GLSL Shaders ----

    private static final String QUAD_VERT =
        "attribute vec2 aPos;\n" +
        "attribute vec2 aTex;\n" +
        "uniform vec4 uUvScaleBiasA;\n" + // (sx, sy, bx, by) center-crop for slot A
        "uniform vec4 uUvScaleBiasB;\n" + // (sx, sy, bx, by) center-crop for slot B
        "uniform vec2 uViewportOffset;\n" +
        "varying vec2 vUvRaw;\n" +
        "varying vec2 vUvA;\n" +
        "varying vec2 vUvB;\n" +
        "void main() {\n" +
        "  vec2 pos = aPos + uViewportOffset;\n" +
        "  gl_Position = vec4(pos, 0.0, 1.0);\n" +
        "  vUvRaw = aTex;\n" +
        "  vUvA = aTex * uUvScaleBiasA.xy + uUvScaleBiasA.zw;\n" +
        "  vUvB = aTex * uUvScaleBiasB.xy + uUvScaleBiasB.zw;\n" +
        "}\n";

    private static final String DUAL_FRAG =
        "#extension GL_OES_EGL_image_external : require\n" +
        "precision mediump float;\n" +
        "uniform highp vec4 uUvScaleBiasA;\n" +
        "uniform highp vec4 uUvScaleBiasB;\n" +
        "uniform sampler2D uTex2DA;\n" +
        "uniform samplerExternalOES uTexOESA;\n" +
        "uniform float uIsOESA;\n" +
        "uniform sampler2D uTex2DB;\n" +
        "uniform samplerExternalOES uTexOESB;\n" +
        "uniform float uIsOESB;\n" +
        "uniform float uCrossfade;\n" +
        "uniform float uFlashAmount;\n" +
        "uniform float uEvoProgress;\n" +
        "uniform float uEvoActive;\n" +
        "uniform float uChargeGlow;\n" +
        "uniform float uTime;\n" +
        "uniform vec3 uAuraColor;\n" +
        "uniform vec2 uTailPos;\n" +
        "varying vec2 vUvRaw;\n" +
        "varying vec2 vUvA;\n" +
        "varying vec2 vUvB;\n" +
        "void main() {\n" +
        "  vec2 pUv = vUvRaw;\n" +
        // Subtle zoom/pull into the Poké Ball laser origin during recall & pop out on reveal!
        "  if (uEvoActive > 0.5) {\n" +
        "    vec2 pivot = vec2(0.50, 0.56);\n" +
        "    float pull = (uEvoProgress < 0.48) ? (uEvoProgress / 0.48) : (1.0 - (uEvoProgress - 0.48) / 0.52);\n" +
        "    float sc = 1.0 + pull * pull * 0.14;\n" +
        "    pUv = pivot + (vUvRaw - pivot) * sc;\n" +
        "  }\n" +
        "  vec2 uvA = pUv * uUvScaleBiasA.xy + uUvScaleBiasA.zw;\n" +
        "  vec2 uvB = pUv * uUvScaleBiasB.xy + uUvScaleBiasB.zw;\n" +
        "  vec4 colA = (uIsOESA > 0.5) ? texture2D(uTexOESA, uvA) : texture2D(uTex2DA, uvA);\n" +
        "  vec4 colB = (uIsOESB > 0.5) ? texture2D(uTexOESB, uvB) : texture2D(uTex2DB, uvB);\n" +
        "  vec3 col = mix(colA.rgb, colB.rgb, clamp(uCrossfade, 0.0, 1.0));\n" +
        // Subtle live breathing aura around the tail flame & edges when charging!
        "  float pulse = 0.80 + 0.20 * sin(uTime * 3.4);\n" +
        "  float dTail = length((vUvRaw - uTailPos) * vec2(0.75, 1.2));\n" +
        "  float tailHalo = exp(-dTail * 5.2) * uChargeGlow * ((uIsOESA > 0.5 || uIsOESB > 0.5) ? 0.09 : 0.22) * pulse;\n" +
        "  col += uAuraColor * tailHalo;\n" +
        // Subtle ambient rim glow while charging
        "  float edge = smoothstep(0.32, 0.85, length(vUvRaw - vec2(0.5, 0.52)));\n" +
        "  col += uAuraColor * edge * uChargeGlow * 0.11 * pulse;\n" +
        // ---- Nostalgic Poké Ball Red Laser Evolution Reveal! ----
        "  if (uEvoActive > 0.5) {\n" +
        "    float tp = clamp(uEvoProgress, 0.0, 1.0);\n" +
        "    float beamEnv = sin(tp * 3.14159265);\n" +
        "    float silEnv = (tp < 0.48) ? (tp / 0.48) : (tp < 0.62 ? 1.0 : max(0.0, 1.0 - (tp - 0.62) / 0.38));\n" +
        // Luminance-aware crimson silhouette tint (turns bright Pokémon shape into glowing Poké Ball red!)
        "    float lum = dot(col, vec3(0.299, 0.587, 0.114));\n" +
        "    float subj = smoothstep(0.08, 0.42, lum);\n" +
        "    vec3 redSil = mix(vec3(0.95, 0.06, 0.14), vec3(1.0, 0.82, 0.85), smoothstep(0.35, 0.85, lum));\n" +
        "    col = mix(col, redSil, subj * silEnv * 0.90);\n" +
        // Conical red laser beam shooting upward from the Poké Ball button!
        "    vec2 ball = vec2(0.50, 0.88);\n" +
        "    float up = ball.y - vUvRaw.y;\n" +
        "    float above = smoothstep(-0.02, 0.03, up) * (1.0 - smoothstep(0.68, 0.86, up));\n" +
        "    float halfW = (0.022 + max(0.0, up) * (0.46 + beamEnv * 0.22)) * (0.35 + 0.65 * beamEnv);\n" +
        "    float dx = abs(vUvRaw.x - ball.x);\n" +
        "    float cRatio = dx / max(0.012, halfW);\n" +
        "    float cone = exp(-(cRatio * cRatio) * 1.15) * above;\n" +
        "    float lRatio = dx / max(0.008, 0.016 + max(0.0, up) * 0.09);\n" +
        "    float coreLaser = exp(-(lRatio * lRatio)) * above;\n" +
        "    float scan = 0.84 + 0.16 * sin(vUvRaw.y * 190.0 - uTime * 36.0);\n" +
        "    vec3 laserCol = vec3(1.0, 0.11, 0.19) * cone * scan * beamEnv * 1.15;\n" +
        "    laserCol += vec3(1.0, 0.88, 0.90) * coreLaser * beamEnv * 1.05;\n" +
        "    col += laserCol;\n" +
        // Glowing expanding shockwave ring radiating from center (t = 0.30..0.78)
        "    if (tp > 0.30 && tp < 0.78) {\n" +
        "      float rp = (tp - 0.30) / 0.48;\n" +
        "      float rAlpha = sin(rp * 3.14159265);\n" +
        "      vec2 dv = (vUvRaw - vec2(0.50, 0.56)) * vec2(0.72, 1.0);\n" +
        "      float dist = length(dv);\n" +
        "      float ringR = 0.04 + rp * 0.58;\n" +
        "      float rd = (dist - ringR) / 0.028;\n" +
        "      float ring = exp(-(rd * rd)) * rAlpha;\n" +
        "      col += mix(vec3(1.0, 0.12, 0.22), vec3(1.0, 0.92, 0.94), ring) * ring * 1.35;\n" +
        "    }\n" +
        // Stylized glowing Poké Ball orb at bottom-center laser origin!
        "    vec2 bd = (vUvRaw - ball) * vec2(0.56, 1.0);\n" +
        "    float br = length(bd);\n" +
        "    float ballHalo = exp(-br * 12.0) * beamEnv;\n" +
        "    col += vec3(1.0, 0.15, 0.22) * ballHalo * 1.4;\n" +
        "    if (br < 0.046) {\n" +
        "      float topHalf = step(vUvRaw.y, ball.y - 0.004);\n" +
        "      float botHalf = step(ball.y + 0.004, vUvRaw.y);\n" +
        "      vec3 bCol = vec3(0.08, 0.08, 0.10);\n" +
        "      if (topHalf > 0.5) bCol = vec3(0.95, 0.14, 0.20);\n" +
        "      if (botHalf > 0.5) bCol = vec3(0.95, 0.96, 0.98);\n" +
        "      if (br < 0.017) bCol = mix(vec3(1.0, 0.25, 0.30), vec3(1.0, 0.96, 0.97), beamEnv);\n" +
        "      col = mix(col, bCol, clamp(beamEnv * 1.35, 0.0, 1.0));\n" +
        "    }\n" +
        "    float orbCore = exp(-br * 28.0) * beamEnv;\n" +
        "    col += vec3(1.0, 0.95, 0.95) * orbCore * 1.8;\n" +
        // Peak crimson-white burst flash hiding the seamless swap
        "    vec3 flashCol = mix(vec3(1.0, 0.26, 0.34), vec3(1.0, 0.96, 0.97), clamp(uFlashAmount, 0.0, 1.0));\n" +
        "    col = mix(col, flashCol, clamp(uFlashAmount * 0.92, 0.0, 0.92));\n" +
        "  } else {\n" +
        "    col = mix(col, vec3(1.0, 0.98, 0.94), clamp(uFlashAmount, 0.0, 1.0));\n" +
        "  }\n" +
        "  gl_FragColor = vec4(col, 1.0);\n" +
        "}\n";

    private static final String PARTICLE_VERT =
        "attribute vec2 aPos;\n" +
        "attribute float aSize;\n" +
        "attribute float aAlpha;\n" +
        "attribute vec3 aColor;\n" +
        "uniform vec2 uViewportOffset;\n" +
        "varying float vAlpha;\n" +
        "varying vec3 vColor;\n" +
        "void main() {\n" +
        "  gl_Position = vec4(aPos + uViewportOffset, 0.0, 1.0);\n" +
        "  gl_PointSize = aSize;\n" +
        "  vAlpha = aAlpha;\n" +
        "  vColor = aColor;\n" +
        "}\n";

    private static final String PARTICLE_FRAG =
        "precision mediump float;\n" +
        "varying float vAlpha;\n" +
        "varying vec3 vColor;\n" +
        "void main() {\n" +
        "  vec2 d = gl_PointCoord - vec2(0.5, 0.5);\n" +
        "  float r = length(d) * 2.0;\n" +
        "  if (r > 1.0) discard;\n" +
        "  float soft = pow(1.0 - r, 2.0);\n" +
        "  gl_FragColor = vec4(vColor, vAlpha * soft);\n" +
        "}\n";

    private static final String HUD_VERT =
        "attribute vec2 aPos;\n" +
        "attribute vec2 aTex;\n" +
        "uniform vec2 uViewportOffset;\n" +
        "varying vec2 vUv;\n" +
        "void main() {\n" +
        "  gl_Position = vec4(aPos + uViewportOffset, 0.0, 1.0);\n" +
        "  vUv = aTex;\n" +
        "}\n";

    private static final String HUD_FRAG =
        "precision mediump float;\n" +
        "uniform sampler2D uTex;\n" +
        "varying vec2 vUv;\n" +
        "void main() {\n" +
        "  gl_FragColor = texture2D(uTex, vUv);\n" +
        "}\n";

    // ---- Media Slot (holds either a 2D image/animated drawable OR hardware OES video player) ----

    private final class MediaSlot {
        int tex2D = 0;
        int texOes = 0;
        SurfaceTexture surfaceTexture;
        Surface surface;
        MediaPlayer player;
        volatile boolean frameAvailable = false;
        volatile boolean videoFirstFrameRendered = false;
        volatile boolean playerReady = false;
        boolean isOes = false;
        String currentKey = null;
        int mediaW = 720;
        int mediaH = 1280;

        // Animated WebP/GIF support (API 28+)
        Drawable animDrawable;
        Bitmap animBitmap;
        Canvas animCanvas;
        boolean animTexAllocated = false;

        void initTextures() {
            int[] ids = new int[2];
            GLES20.glGenTextures(2, ids, 0);
            tex2D = ids[0];
            texOes = ids[1];

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex2D);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texOes);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

            recreateSurface();
        }

        void recreateSurface() {
            if (surface != null) { try { surface.release(); } catch (Throwable ignored) {} surface = null; }
            if (surfaceTexture != null) { try { surfaceTexture.release(); } catch (Throwable ignored) {} surfaceTexture = null; }
            surfaceTexture = new SurfaceTexture(texOes);
            surfaceTexture.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() {
                @Override
                public void onFrameAvailable(SurfaceTexture st) {
                    if (st == surfaceTexture) frameAvailable = true;
                }
            }, mainHandler);
            surface = new Surface(surfaceTexture);
            frameAvailable = false;
        }

        void stopVideoAndAnim() {
            final MediaPlayer mp = player;
            player = null;
            playerReady = false;
            videoFirstFrameRendered = false;
            if (mp != null) {
                try { mp.setSurface(null); } catch (Throwable ignored) {}
                try { mp.stop(); } catch (Throwable ignored) {}
                try { mp.reset(); } catch (Throwable ignored) {}
                try { mp.release(); } catch (Throwable ignored) {}
            }
            if (animDrawable != null && Build.VERSION.SDK_INT >= 28 && animDrawable instanceof AnimatedImageDrawable) {
                try { ((AnimatedImageDrawable) animDrawable).stop(); } catch (Throwable ignored) {}
            }
            animDrawable = null;
            animTexAllocated = false;
            if (animBitmap != null) {
                animBitmap.recycle();
                animBitmap = null;
                animCanvas = null;
            }
        }

        void load(StageMediaSource.ResolvedMedia media) {
            if (media == null) return;
            stopVideoAndAnim();
            currentKey = media.uniqueKey();
            frameAvailable = false;
            videoFirstFrameRendered = false;

            if (media.kind == StageMediaSource.KIND_VIDEO) {
                isOes = true;
                startMediaPlayer(media);
                return;
            }

            isOes = false;
            if (media.kind == StageMediaSource.KIND_ANIM && Build.VERSION.SDK_INT >= 28) {
                if (loadAnimatedDrawable(media)) {
                    videoFirstFrameRendered = true;
                    return;
                }
            }
            // Static JPG/PNG (or API 26-27 animated fallback)
            Bitmap bmp = decodeStaticBitmap(media);
            if (bmp != null) {
                mediaW = Math.max(1, bmp.getWidth());
                mediaH = Math.max(1, bmp.getHeight());
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex2D);
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
                bmp.recycle();
                videoFirstFrameRendered = true;
            }
        }

        private Bitmap decodeStaticBitmap(StageMediaSource.ResolvedMedia media) {
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                if (media.isFile) {
                    return BitmapFactory.decodeFile(media.path, opts);
                }
                InputStream is = appContext.getAssets().open(media.path);
                try {
                    return BitmapFactory.decodeStream(is, null, opts);
                } finally {
                    is.close();
                }
            } catch (Throwable ignored) {
                return null;
            }
        }

        private boolean loadAnimatedDrawable(StageMediaSource.ResolvedMedia media) {
            if (Build.VERSION.SDK_INT < 28) return false;
            try {
                ImageDecoder.Source src = media.isFile
                    ? ImageDecoder.createSource(new File(media.path))
                    : ImageDecoder.createSource(appContext.getAssets(), media.path);
                Drawable d = ImageDecoder.decodeDrawable(src);
                int dw = Math.max(1, d.getIntrinsicWidth());
                int dh = Math.max(1, d.getIntrinsicHeight());
                // Cap texture size to 1080p max to keep GPU upload smooth
                float scale = Math.min(1f, 1080f / Math.max(dw, dh));
                mediaW = Math.max(1, Math.round(dw * scale));
                mediaH = Math.max(1, Math.round(dh * scale));
                d.setBounds(0, 0, mediaW, mediaH);
                animDrawable = d;
                animBitmap = Bitmap.createBitmap(mediaW, mediaH, Bitmap.Config.ARGB_8888);
                animCanvas = new Canvas(animBitmap);
                if (d instanceof AnimatedImageDrawable) {
                    AnimatedImageDrawable aid = (AnimatedImageDrawable) d;
                    aid.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
                    aid.start();
                }
                drawAnimToTexture();
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void drawAnimToTexture() {
            if (animDrawable == null || animBitmap == null || animCanvas == null) return;
            animBitmap.eraseColor(Color.BLACK);
            animDrawable.draw(animCanvas);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex2D);
            if (!animTexAllocated) {
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, animBitmap, 0);
                animTexAllocated = true;
            } else {
                GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, animBitmap);
            }
        }

        private void startMediaPlayer(final StageMediaSource.ResolvedMedia media) {
            try {
                // Fresh SurfaceTexture + Surface per MediaPlayer prevents stale BufferQueue / stuck frames!
                recreateSurface();
                android.util.Log.i("CharmanderGL", "load video: " + media.path + " texOes=" + texOes);
                final MediaPlayer mp = new MediaPlayer();
                mp.setVolume(0f, 0f);
                mp.setLooping(true);
                mp.setSurface(surface);
                if (media.isFile) {
                    mp.setDataSource(media.path);
                } else {
                    AssetFileDescriptor afd = appContext.getAssets().openFd(media.path);
                    mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                    afd.close();
                }
                mp.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                    @Override
                    public void onVideoSizeChanged(MediaPlayer p, int width, int height) {
                        if (width > 0 && height > 0) {
                            mediaW = width;
                            mediaH = height;
                        }
                    }
                });
                mp.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                    @Override
                    public boolean onInfo(MediaPlayer p, int what, int extra) {
                        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                            videoFirstFrameRendered = true;
                            android.util.Log.i("CharmanderGL", "first frame rendered: " + media.path);
                        }
                        return false;
                    }
                });
                mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                    @Override
                    public void onPrepared(MediaPlayer p) {
                        if (player != p) return;
                        playerReady = true;
                        android.util.Log.i("CharmanderGL", "prepared: " + media.path + " paused=" + paused);
                        if (!paused) {
                            try { p.start(); } catch (Throwable ignored) {}
                        }
                    }
                });
                mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                    @Override
                    public boolean onError(MediaPlayer p, int what, int extra) {
                        android.util.Log.w("CharmanderGL", "MediaPlayer error what=" + what + " extra=" + extra + " src=" + media.path);
                        videoFirstFrameRendered = true;
                        return true;
                    }
                });
                player = mp;
                mp.prepareAsync();
            } catch (Throwable t) {
                android.util.Log.w("CharmanderGL", "startMediaPlayer failed: " + t.getMessage());
                videoFirstFrameRendered = true;
            }
        }

        void updateFrame() {
            if (isOes) {
                if (frameAvailable && surfaceTexture != null) {
                    frameAvailable = false;
                    try {
                        surfaceTexture.updateTexImage();
                        videoFirstFrameRendered = true;
                    } catch (Throwable ignored) {}
                }
            } else if (animDrawable != null) {
                drawAnimToTexture();
            }
        }

        void setPaused(boolean shouldPause) {
            if (player != null && playerReady) {
                try {
                    if (shouldPause && player.isPlaying()) player.pause();
                    else if (!shouldPause && !player.isPlaying()) player.start();
                } catch (Throwable ignored) {}
            }
            if (Build.VERSION.SDK_INT >= 28 && animDrawable instanceof AnimatedImageDrawable) {
                try {
                    AnimatedImageDrawable aid = (AnimatedImageDrawable) animDrawable;
                    if (shouldPause) aid.stop();
                    else aid.start();
                } catch (Throwable ignored) {}
            }
        }

        void release() {
            stopVideoAndAnim();
            if (surface != null) { surface.release(); surface = null; }
            if (surfaceTexture != null) { surfaceTexture.release(); surfaceTexture = null; }
            if (tex2D != 0 || texOes != 0) {
                int[] ids = { tex2D, texOes };
                GLES20.glDeleteTextures(2, ids, 0);
                tex2D = 0; texOes = 0;
            }
            currentKey = null;
        }
    }

    // ---- Particle System State (60fps Additive GLSL Flame) ----
    private static final int MAX_PARTICLES = 68;
    private static final int PARTICLE_FLOATS = 7; // x, y, size, alpha, r, g, b
    private final float[] pX = new float[MAX_PARTICLES];
    private final float[] pY = new float[MAX_PARTICLES];
    private final float[] pVx = new float[MAX_PARTICLES];
    private final float[] pVy = new float[MAX_PARTICLES];
    private final float[] pLife = new float[MAX_PARTICLES];
    private final float[] pMaxLife = new float[MAX_PARTICLES];
    private final float[] pSize = new float[MAX_PARTICLES];
    private final float[] pVertexData = new float[MAX_PARTICLES * PARTICLE_FLOATS];
    private final Random rng = new Random();

    // ---- Core Renderer Fields ----
    private final Context appContext;
    private final boolean isDreamMode;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private int viewW = 1080;
    private int viewH = 2340;
    private float density = 3f;

    // GL Programs & Locations
    private int quadProg = 0;
    private int qPosLoc, qTexLoc, qUvALoc, qUvBLoc, qOffLoc;
    private int qTex2DALoc, qTexOESALoc, qIsOESALoc;
    private int qTex2DBLoc, qTexOESBLoc, qIsOESBLoc;
    private int qCrossLoc, qFlashLoc, qEvoProgLoc, qEvoActiveLoc, qChargeLoc, qTimeLoc, qAuraLoc, qTailLoc;

    private int partProg = 0;
    private int pPosLoc, pSizeLoc, pAlphaLoc, pColorLoc, pOffLoc;

    private int hudProg = 0;
    private int hPosLoc, hTexLoc, hOffLoc, hSamplerLoc;
    private int hudTexId = 0;
    private boolean hudDirty = true;
    private int hudW = 360, hudH = 128;

    private FloatBuffer quadBuf;
    private FloatBuffer hudBuf;
    private FloatBuffer particleBuf;

    // Dual slots for zero-black-frame crossfade
    private final MediaSlot slotA = new MediaSlot();
    private final MediaSlot slotB = new MediaSlot();
    private boolean slotAIsActive = true;

    // State Machine
    private volatile boolean paused = false;
    private volatile int batteryLevel = 50;
    private volatile boolean isCharging = false;
    private volatile int targetStage = 1;
    private int currentStage = -1;
    private boolean currentChargingMedia = false;

    // Calibration / Live Flags
    private volatile boolean showHudOverride = false;
    private volatile boolean forceReloadMedia = false;
    private volatile boolean calibrationMode = false;

    // Transitions
    private float elapsedSec = 0f;
    private float crossfade = 0f; // 0 = active slot, 1 = incoming slot
    private boolean crossfading = false;
    private boolean waitingIncomingFirstFrame = false;
    private float waitingElapsedSec = 0f;
    private StageMediaSource.ResolvedMedia pendingCrossfadeMedia = null;

    private boolean evolving = false;
    private volatile boolean forceEvoReveal = false;
    private float evoElapsed = 0f;
    private boolean evoSwappedAtPeak = false;
    private float flashAmount = 0f;
    private float evoProgress = 0f;

    private float flameMultiplier = 0.75f;
    private float chargeGlow = 0f;

    // OLED Burn-In Drift (DreamService only: ±8dp every 2 minutes)
    private float oledTimer = 0f;
    private float oledCurX = 0f, oledCurY = 0f;
    private float oledTargetX = 0f, oledTargetY = 0f;

    public CharmanderGLRenderer(Context ctx, boolean isDreamMode) {
        this.appContext = ctx.getApplicationContext();
        this.isDreamMode = isDreamMode;
        this.density = appContext.getResources().getDisplayMetrics().density;
        this.showHudOverride = isDreamMode || StageMediaSource.showHudOnLiveWallpaper(appContext);

        // Fullscreen quad (x, y, u, v) — v flipped so top-left image aligns with top-left screen
        float[] quad = {
            -1f, -1f,  0f, 1f,
             1f, -1f,  1f, 1f,
            -1f,  1f,  0f, 0f,
             1f,  1f,  1f, 0f
        };
        quadBuf = makeFloatBuffer(quad);
        hudBuf = makeFloatBuffer(new float[16]);
        particleBuf = makeFloatBuffer(pVertexData);

        for (int i = 0; i < MAX_PARTICLES; i++) {
            pLife[i] = rng.nextFloat();
            pMaxLife[i] = 0.45f + rng.nextFloat() * 0.55f;
            pSize[i] = 16f + rng.nextFloat() * 24f;
        }
    }

    public void setBatteryState(int level, boolean charging) {
        int clamped = Math.max(0, Math.min(100, level));
        int newStage = StageMediaSource.resolveStage(appContext, clamped);
        boolean changed = (clamped != batteryLevel) || (charging != isCharging) || (newStage != targetStage);
        this.batteryLevel = clamped;
        this.isCharging = charging;
        this.targetStage = newStage;
        if (changed) {
            hudDirty = true;
        }
    }

    public void refreshPreferences() {
        this.showHudOverride = isDreamMode || StageMediaSource.showHudOnLiveWallpaper(appContext);
        this.targetStage = StageMediaSource.resolveStage(appContext, batteryLevel);
        this.hudDirty = true;
    }

    public void requestMediaReload() {
        this.forceReloadMedia = true;
    }

    public void triggerEvolutionRevealPreview() {
        this.forceEvoReveal = true;
    }

    public void setCalibrationMode(boolean enabled) {
        this.calibrationMode = enabled;
    }

    public int getCurrentStage() {
        return Math.max(0, Math.min(StageMediaSource.STAGE_COUNT - 1, targetStage));
    }

    // ---- EGL Lifecycle ----

    @Override
    public void onSurfaceCreated() {
        GLES20.glClearColor(0.03f, 0.04f, 0.06f, 1f);

        quadProg = buildProgram(QUAD_VERT, DUAL_FRAG);
        qPosLoc     = GLES20.glGetAttribLocation(quadProg, "aPos");
        qTexLoc     = GLES20.glGetAttribLocation(quadProg, "aTex");
        qUvALoc     = GLES20.glGetUniformLocation(quadProg, "uUvScaleBiasA");
        qUvBLoc     = GLES20.glGetUniformLocation(quadProg, "uUvScaleBiasB");
        qOffLoc     = GLES20.glGetUniformLocation(quadProg, "uViewportOffset");
        qTex2DALoc  = GLES20.glGetUniformLocation(quadProg, "uTex2DA");
        qTexOESALoc = GLES20.glGetUniformLocation(quadProg, "uTexOESA");
        qIsOESALoc  = GLES20.glGetUniformLocation(quadProg, "uIsOESA");
        qTex2DBLoc  = GLES20.glGetUniformLocation(quadProg, "uTex2DB");
        qTexOESBLoc = GLES20.glGetUniformLocation(quadProg, "uTexOESB");
        qIsOESBLoc  = GLES20.glGetUniformLocation(quadProg, "uIsOESB");
        qCrossLoc     = GLES20.glGetUniformLocation(quadProg, "uCrossfade");
        qFlashLoc     = GLES20.glGetUniformLocation(quadProg, "uFlashAmount");
        qEvoProgLoc   = GLES20.glGetUniformLocation(quadProg, "uEvoProgress");
        qEvoActiveLoc = GLES20.glGetUniformLocation(quadProg, "uEvoActive");
        qChargeLoc    = GLES20.glGetUniformLocation(quadProg, "uChargeGlow");
        qTimeLoc    = GLES20.glGetUniformLocation(quadProg, "uTime");
        qAuraLoc    = GLES20.glGetUniformLocation(quadProg, "uAuraColor");
        qTailLoc    = GLES20.glGetUniformLocation(quadProg, "uTailPos");

        partProg = buildProgram(PARTICLE_VERT, PARTICLE_FRAG);
        pPosLoc   = GLES20.glGetAttribLocation(partProg, "aPos");
        pSizeLoc  = GLES20.glGetAttribLocation(partProg, "aSize");
        pAlphaLoc = GLES20.glGetAttribLocation(partProg, "aAlpha");
        pColorLoc = GLES20.glGetAttribLocation(partProg, "aColor");
        pOffLoc   = GLES20.glGetUniformLocation(partProg, "uViewportOffset");

        hudProg = buildProgram(HUD_VERT, HUD_FRAG);
        hPosLoc     = GLES20.glGetAttribLocation(hudProg, "aPos");
        hTexLoc     = GLES20.glGetAttribLocation(hudProg, "aTex");
        hOffLoc     = GLES20.glGetUniformLocation(hudProg, "uViewportOffset");
        hSamplerLoc = GLES20.glGetUniformLocation(hudProg, "uTex");

        int[] hTex = new int[1];
        GLES20.glGenTextures(1, hTex, 0);
        hudTexId = hTex[0];
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hudTexId);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

        slotA.initTextures();
        slotB.initTextures();
        slotAIsActive = true;

        currentStage = targetStage;
        currentChargingMedia = isCharging;
        StageMediaSource.ResolvedMedia initMedia = StageMediaSource.resolve(appContext, currentStage, currentChargingMedia);
        slotA.load(initMedia);
        hudDirty = true;
    }

    @Override
    public void onSurfaceChanged(int width, int height) {
        this.viewW = Math.max(1, width);
        this.viewH = Math.max(1, height);
        GLES20.glViewport(0, 0, viewW, viewH);
        updateHudQuad();
    }

    @Override
    public void onPause() {
        paused = true;
        slotA.setPaused(true);
        slotB.setPaused(true);
    }

    @Override
    public void onResume() {
        paused = false;
        refreshPreferences();
        slotA.setPaused(false);
        slotB.setPaused(false);
    }

    @Override
    public void onDestroy() {
        slotA.release();
        slotB.release();
        if (hudTexId != 0) { GLES20.glDeleteTextures(1, new int[]{ hudTexId }, 0); hudTexId = 0; }
        if (quadProg != 0) { GLES20.glDeleteProgram(quadProg); quadProg = 0; }
        if (partProg != 0) { GLES20.glDeleteProgram(partProg); partProg = 0; }
        if (hudProg != 0)  { GLES20.glDeleteProgram(hudProg); hudProg = 0; }
    }

    // ---- Main 60fps Frame Loop ----

    @Override
    public void onDrawFrame(float dt) {
        elapsedSec += dt;

        // 1. Force reload if user imported custom MP4/GIF/PNG media (swap via inactive slot so SurfaceTexture never stalls!)
        if (forceReloadMedia) {
            forceReloadMedia = false;
            MediaSlot outgoing = slotAIsActive ? slotA : slotB;
            MediaSlot incoming = slotAIsActive ? slotB : slotA;
            currentStage = targetStage;
            currentChargingMedia = isCharging;
            incoming.load(StageMediaSource.resolve(appContext, currentStage, currentChargingMedia));
            slotAIsActive = !slotAIsActive;
            outgoing.stopVideoAndAnim();
            outgoing.currentKey = null;
            crossfading = false;
            waitingIncomingFirstFrame = false;
            crossfade = 0f;
            hudDirty = true;
        }

        // 2. Evolution Stage Transition (~1.18s nostalgic red Poké Ball laser reveal; pre-load on inactive slot!)
        if (!evolving && (targetStage != currentStage || forceEvoReveal)) {
            forceEvoReveal = false;
            evolving = true;
            evoElapsed = 0f;
            evoProgress = 0f;
            evoSwappedAtPeak = false;
            crossfading = false;
            waitingIncomingFirstFrame = false;
            crossfade = 0f;
            MediaSlot incoming = slotAIsActive ? slotB : slotA;
            currentStage = targetStage;
            currentChargingMedia = isCharging;
            incoming.load(StageMediaSource.resolve(appContext, currentStage, currentChargingMedia));
            hudDirty = true;
        }
        if (evolving) {
            evoElapsed += dt;
            MediaSlot incomingEvo = slotAIsActive ? slotB : slotA;
            if (!evoSwappedAtPeak) {
                incomingEvo.updateFrame();
            }
            float t = Math.min(1f, evoElapsed / EVOLUTION_DURATION_SEC);
            if (t < 0.48f) {
                float p1 = t / 0.48f;
                // Gentle build-up before the intense red-white flash peak at t = 0.48
                flashAmount = p1 * p1 * p1 * 0.92f;
            } else {
                // Hold peak crimson-white flash briefly if incoming MediaPlayer is still decoding frame 0
                if (!evoSwappedAtPeak) {
                    if (incomingEvo.videoFirstFrameRendered || evoElapsed >= 1.55f) {
                        evoSwappedAtPeak = true;
                        MediaSlot outgoing = slotAIsActive ? slotA : slotB;
                        slotAIsActive = !slotAIsActive;
                        android.util.Log.i("CharmanderGL", "evoSwap! slotAIsActive=" + slotAIsActive + " stage=" + currentStage + " rendered=" + incomingEvo.videoFirstFrameRendered);
                        outgoing.stopVideoAndAnim();
                        outgoing.currentKey = null;
                        hudDirty = true;
                        evoElapsed = EVOLUTION_DURATION_SEC * 0.48f;
                        t = 0.48f;
                    } else {
                        flashAmount = 0.95f;
                        evoElapsed = Math.min(evoElapsed, 1.55f);
                        t = 0.48f;
                    }
                }
                if (evoSwappedAtPeak) {
                    float r = Math.max(0f, 1f - (t - 0.48f) / 0.52f);
                    flashAmount = r * r * 0.92f;
                }
            }
            evoProgress = t;
            if (evoSwappedAtPeak && t >= 1f) {
                evolving = false;
                flashAmount = 0f;
                evoProgress = 0f;
            }
        }

        // 3. Dual-State Charging <-> Idle Crossfade (~450ms GPU mix, zero black frames!)
        if (!evolving && isCharging != currentChargingMedia) {
            currentChargingMedia = isCharging;
            StageMediaSource.ResolvedMedia next = StageMediaSource.resolve(appContext, currentStage, currentChargingMedia);
            MediaSlot active = slotAIsActive ? slotA : slotB;
            if (!next.uniqueKey().equals(active.currentKey)) {
                MediaSlot incoming = slotAIsActive ? slotB : slotA;
                incoming.load(next);
                pendingCrossfadeMedia = next;
                waitingIncomingFirstFrame = true;
                waitingElapsedSec = 0f;
                crossfading = false;
                crossfade = 0f;
            }
            hudDirty = true;
        }

        MediaSlot activeSlot = slotAIsActive ? slotA : slotB;
        MediaSlot incomingSlot = slotAIsActive ? slotB : slotA;
        activeSlot.updateFrame();
        if (waitingIncomingFirstFrame || crossfading) {
            incomingSlot.updateFrame();
        }

        // Wait for incoming MediaPlayer first frame before starting crossfade (max 500ms safety timeout)
        if (waitingIncomingFirstFrame) {
            waitingElapsedSec += dt;
            if (incomingSlot.videoFirstFrameRendered || waitingElapsedSec > 0.50f) {
                waitingIncomingFirstFrame = false;
                crossfading = true;
                crossfade = 0f;
            }
        }

        if (crossfading) {
            crossfade += dt / CROSSFADE_DURATION_SEC;
            if (crossfade >= 1f) {
                crossfade = 0f;
                crossfading = false;
                // Swap active slot & release outgoing decoder so only 1 decoder stays active!
                MediaSlot outgoing = activeSlot;
                slotAIsActive = !slotAIsActive;
                outgoing.stopVideoAndAnim();
                outgoing.currentKey = null;
                pendingCrossfadeMedia = null;
                activeSlot = slotAIsActive ? slotA : slotB;
                incomingSlot = slotAIsActive ? slotB : slotA;
            }
        }

        // 4. Smoothly lerp flame intensity & ambient charging glow
        float targetFlame = isCharging ? 1.85f : 0.75f;
        flameMultiplier += (targetFlame - flameMultiplier) * Math.min(1f, dt * 4.0f);
        float targetGlow = isCharging ? 1.0f : 0.0f;
        chargeGlow += (targetGlow - chargeGlow) * Math.min(1f, dt * 3.2f);

        // 5. OLED Burn-In Drift (±8dp random shift every 2 minutes in DreamService)
        float offNdcX = 0f, offNdcY = 0f;
        if (isDreamMode) {
            oledTimer += dt;
            if (oledTimer >= OLED_DRIFT_INTERVAL_SEC) {
                oledTimer = 0f;
                float maxPx = 8f * density;
                oledTargetX = (rng.nextFloat() * 2f - 1f) * maxPx;
                oledTargetY = (rng.nextFloat() * 2f - 1f) * maxPx;
            }
            oledCurX += (oledTargetX - oledCurX) * Math.min(1f, dt * 0.6f);
            oledCurY += (oledTargetY - oledCurY) * Math.min(1f, dt * 0.6f);
            offNdcX = (oledCurX / viewW) * 2f;
            offNdcY = (oledCurY / viewH) * 2f;
        }

        // 6. Draw Dual-Slot Background Quad
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glUseProgram(quadProg);

        int auraHex = StageMediaSource.AURA_COLORS[currentStage];
        float ar = ((auraHex >> 16) & 0xFF) / 255f;
        float ag = ((auraHex >> 8) & 0xFF) / 255f;
        float ab = (auraHex & 0xFF) / 255f;

        float tailX = StageMediaSource.getTailX(appContext, currentStage);
        float tailY = StageMediaSource.getTailY(appContext, currentStage);

        float[] uvA = computeCenterCropUv(activeSlot.mediaW, activeSlot.mediaH, viewW, viewH);
        float[] uvB = computeCenterCropUv(incomingSlot.mediaW, incomingSlot.mediaH, viewW, viewH);

        // Bind Slot A (units 0=2D, 1=OES)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, activeSlot.tex2D);
        GLES20.glUniform1i(qTex2DALoc, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, activeSlot.texOes);
        GLES20.glUniform1i(qTexOESALoc, 1);
        GLES20.glUniform1f(qIsOESALoc, activeSlot.isOes ? 1f : 0f);

        // Bind Slot B (units 2=2D, 3=OES)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, incomingSlot.tex2D);
        GLES20.glUniform1i(qTex2DBLoc, 2);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, incomingSlot.texOes);
        GLES20.glUniform1i(qTexOESBLoc, 3);
        GLES20.glUniform1f(qIsOESBLoc, incomingSlot.isOes ? 1f : 0f);

        GLES20.glUniform4fv(qUvALoc, 1, uvA, 0);
        GLES20.glUniform4fv(qUvBLoc, 1, uvB, 0);
        GLES20.glUniform2f(qOffLoc, offNdcX, offNdcY);
        GLES20.glUniform1f(qCrossLoc, crossfading ? Math.min(1f, crossfade) : 0f);
        GLES20.glUniform1f(qFlashLoc, flashAmount);
        GLES20.glUniform1f(qEvoProgLoc, evoProgress);
        GLES20.glUniform1f(qEvoActiveLoc, evolving ? 1f : 0f);
        GLES20.glUniform1f(qChargeLoc, chargeGlow);
        GLES20.glUniform1f(qTimeLoc, elapsedSec);
        GLES20.glUniform3f(qAuraLoc, ar, ag, ab);
        GLES20.glUniform2f(qTailLoc, tailX, tailY);

        quadBuf.position(0);
        GLES20.glVertexAttribPointer(qPosLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuf);
        GLES20.glEnableVertexAttribArray(qPosLoc);
        quadBuf.position(2);
        GLES20.glVertexAttribPointer(qTexLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuf);
        GLES20.glEnableVertexAttribArray(qTexLoc);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        // 7. Procedural 60fps Additive Flame Particles (and red Poké Ball laser sparks during evolution!)
        if (evolving || StageMediaSource.isProceduralFlameEnabled(appContext, currentStage) || calibrationMode) {
            drawFlameParticles(dt, tailX, tailY, offNdcX, offNdcY);
        }

        // 8. Minimalist Top-Left HUD Overlay (cached Bitmap texture, zero per-frame Canvas cost)
        if (showHudOverride) {
            if (hudDirty) {
                hudDirty = false;
                rebuildHudTexture();
            }
            drawHud(offNdcX, offNdcY);
        }
    }

    private void drawFlameParticles(float dt, float tailX, float tailY, float offNdcX, float offNdcY) {
        float baseScale = StageMediaSource.BASE_SCALES[currentStage];
        boolean isBlue = StageMediaSource.IS_BLUE_PLASMA[currentStage];
        float dimEmber = (!isCharging && batteryLevel < 15) ? 0.55f : 1.0f;
        float intensity = baseScale * flameMultiplier * dimEmber;

        float originX = tailX * 2f - 1f;
        float originY = 1f - tailY * 2f;

        for (int i = 0; i < MAX_PARTICLES; i++) {
            pLife[i] += dt;
            if (pLife[i] >= pMaxLife[i]) {
                pLife[i] = 0f;
                if (evolving) {
                    // Launch nostalgic crimson-white laser sparks upward from the Poké Ball emblem!
                    pMaxLife[i] = 0.28f + rng.nextFloat() * 0.36f;
                    pX[i] = (rng.nextFloat() - 0.5f) * 0.14f;
                    pY[i] = -0.76f + (rng.nextFloat() - 0.5f) * 0.06f;
                    pVx[i] = (rng.nextFloat() - 0.5f) * 0.85f;
                    pVy[i] = 0.85f + rng.nextFloat() * 0.95f;
                    pSize[i] = (12f + rng.nextFloat() * 24f) * density * 0.65f;
                } else {
                    pMaxLife[i] = 0.35f + rng.nextFloat() * 0.48f;
                    pX[i] = originX + (rng.nextFloat() - 0.5f) * 0.048f * intensity;
                    pY[i] = originY + (rng.nextFloat() - 0.5f) * 0.025f * intensity;
                    pVx[i] = (rng.nextFloat() - 0.5f) * 0.08f * intensity;
                    pVy[i] = (0.14f + rng.nextFloat() * 0.22f) * intensity;
                    pSize[i] = (14f + rng.nextFloat() * 26f) * density * 0.55f * intensity;
                }
            }
            float t = pLife[i] / pMaxLife[i];
            // Gentle wavy flicker sideways
            pX[i] += (pVx[i] + (float) Math.sin(elapsedSec * 9f + i) * 0.015f) * dt;
            pY[i] += pVy[i] * dt;

            float alpha = evolving
                ? (float) Math.sin(t * Math.PI) * (float) Math.sin(evoProgress * Math.PI) * 0.95f
                : (float) Math.sin(t * Math.PI) * (isCharging ? 0.85f : 0.60f) * dimEmber;
            float sz = pSize[i] * (1.0f - t * 0.55f);

            float r, g, b;
            if (evolving) {
                // Poké Ball red laser energy sparks: white-hot core -> vivid crimson -> warm magenta-red
                if (t < 0.30f)      { r = 1.00f; g = 0.92f; b = 0.94f; }
                else if (t < 0.70f) { r = 1.00f; g = 0.14f; b = 0.22f; }
                else                { r = 0.90f; g = 0.04f; b = 0.18f; }
            } else if (isBlue) {
                // Mega Charizard X: white core -> electric cyan -> deep plasma blue
                if (t < 0.28f)      { r = 0.90f; g = 0.99f; b = 1.00f; }
                else if (t < 0.65f) { r = 0.12f; g = 0.80f; b = 1.00f; }
                else                { r = 0.05f; g = 0.35f; b = 0.98f; }
            } else if (currentStage == 1) {
                // Charmeleon: deeper crimson-orange
                if (t < 0.25f)      { r = 1.00f; g = 0.88f; b = 0.35f; }
                else if (t < 0.65f) { r = 1.00f; g = 0.36f; b = 0.08f; }
                else                { r = 0.82f; g = 0.10f; b = 0.04f; }
            } else {
                // Charmander & Charizard: classic yellow-white core -> bright orange -> red tip
                if (t < 0.25f)      { r = 1.00f; g = 0.94f; b = 0.48f; }
                else if (t < 0.62f) { r = 1.00f; g = 0.52f; b = 0.08f; }
                else                { r = 0.90f; g = 0.16f; b = 0.04f; }
            }

            int o = i * PARTICLE_FLOATS;
            pVertexData[o]     = pX[i];
            pVertexData[o + 1] = pY[i];
            pVertexData[o + 2] = Math.max(4f, sz);
            pVertexData[o + 3] = Math.max(0f, Math.min(1f, alpha));
            pVertexData[o + 4] = r;
            pVertexData[o + 5] = g;
            pVertexData[o + 6] = b;
        }

        particleBuf.clear();
        particleBuf.put(pVertexData);
        particleBuf.position(0);

        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE);
        GLES20.glUseProgram(partProg);
        GLES20.glUniform2f(pOffLoc, offNdcX, offNdcY);

        int stride = PARTICLE_FLOATS * 4;
        particleBuf.position(0);
        GLES20.glVertexAttribPointer(pPosLoc, 2, GLES20.GL_FLOAT, false, stride, particleBuf);
        GLES20.glEnableVertexAttribArray(pPosLoc);
        particleBuf.position(2);
        GLES20.glVertexAttribPointer(pSizeLoc, 1, GLES20.GL_FLOAT, false, stride, particleBuf);
        GLES20.glEnableVertexAttribArray(pSizeLoc);
        particleBuf.position(3);
        GLES20.glVertexAttribPointer(pAlphaLoc, 1, GLES20.GL_FLOAT, false, stride, particleBuf);
        GLES20.glEnableVertexAttribArray(pAlphaLoc);
        particleBuf.position(4);
        GLES20.glVertexAttribPointer(pColorLoc, 3, GLES20.GL_FLOAT, false, stride, particleBuf);
        GLES20.glEnableVertexAttribArray(pColorLoc);

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, MAX_PARTICLES);
    }

    private void rebuildHudTexture() {
        Bitmap bmp = Bitmap.createBitmap(hudW, hudH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        int aura = StageMediaSource.AURA_COLORS[currentStage];
        // Translucent dark DEX glass card
        p.setColor(0xB809101A);
        RectF card = new RectF(6f, 6f, hudW - 6f, hudH - 6f);
        c.drawRoundRect(card, 22f, 22f, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor((0xCC << 24) | (aura & 0x00FFFFFF));
        c.drawRoundRect(card, 22f, 22f, p);

        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setTextSize(21f);
        p.setColor((0xFF << 24) | (aura & 0x00FFFFFF));
        c.drawText(StageMediaSource.STAGE_NAMES[currentStage], 22f, 38f, p);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setTextSize(34f);
        p.setColor(0xFFFFFFFF);
        String pctText = batteryLevel + "%";
        c.drawText(pctText, 22f, 80f, p);

        p.setTextSize(17f);
        p.setColor(isCharging ? 0xFF66FF99 : 0xB8CBD5E1);
        c.drawText(isCharging ? "⚡ CHARGING" : "● BATTERY", 122f, 74f, p);

        // Mini horizontal energy bar (crisp vivid fill!)
        float bx0 = 22f, bx1 = hudW - 22f, by0 = 94f, by1 = 109f;
        p.setShader(null);
        p.setColor(0x44FFFFFF);
        c.drawRoundRect(new RectF(bx0, by0, bx1, by1), 7f, 7f, p);
        float fillX = bx0 + (bx1 - bx0) * (Math.max(4, batteryLevel) / 100f);
        int fillStart = (0xFF << 24) | (aura & 0x00FFFFFF);
        int fillEnd = isCharging ? 0xFF66FFCC : fillStart;
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(
            bx0, by0, Math.max(bx0 + 1f, fillX), by0,
            new int[] { fillStart, fillEnd },
            null, Shader.TileMode.CLAMP
        ));
        c.drawRoundRect(new RectF(bx0, by0, Math.max(bx0 + 10f, fillX), by1), 7f, 7f, p);
        p.setShader(null);

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hudTexId);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
        bmp.recycle();
    }

    private void updateHudQuad() {
        float wPx = Math.min(viewW * 0.56f, 220f * density);
        float hPx = wPx * (hudH / (float) hudW);
        float leftPx = 18f * density;
        float topPx = (isDreamMode ? 52f : 26f) * density;

        float x0 = (leftPx / viewW) * 2f - 1f;
        float x1 = ((leftPx + wPx) / viewW) * 2f - 1f;
        float y1 = 1f - (topPx / viewH) * 2f;
        float y0 = 1f - ((topPx + hPx) / viewH) * 2f;

        float[] verts = {
            x0, y0, 0f, 1f,
            x1, y0, 1f, 1f,
            x0, y1, 0f, 0f,
            x1, y1, 1f, 0f
        };
        hudBuf.clear();
        hudBuf.put(verts);
        hudBuf.position(0);
    }

    private void drawHud(float offNdcX, float offNdcY) {
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUseProgram(hudProg);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hudTexId);
        GLES20.glUniform1i(hSamplerLoc, 0);
        GLES20.glUniform2f(hOffLoc, offNdcX, offNdcY);

        hudBuf.position(0);
        GLES20.glVertexAttribPointer(hPosLoc, 2, GLES20.GL_FLOAT, false, 16, hudBuf);
        GLES20.glEnableVertexAttribArray(hPosLoc);
        hudBuf.position(2);
        GLES20.glVertexAttribPointer(hTexLoc, 2, GLES20.GL_FLOAT, false, 16, hudBuf);
        GLES20.glEnableVertexAttribArray(hTexLoc);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    // ---- Center-Crop UV Helper ----
    private static float[] computeCenterCropUv(int mW, int mH, int vW, int vH) {
        float mediaAspect = Math.max(1, mW) / (float) Math.max(1, mH);
        float viewAspect = Math.max(1, vW) / (float) Math.max(1, vH);
        float sx = 1f, sy = 1f, bx = 0f, by = 0f;
        if (mediaAspect > viewAspect) {
            sx = viewAspect / mediaAspect;
            bx = (1f - sx) * 0.5f;
        } else if (mediaAspect < viewAspect) {
            sy = mediaAspect / viewAspect;
            by = (1f - sy) * 0.5f;
        }
        return new float[] { sx, sy, bx, by };
    }

    private static FloatBuffer makeFloatBuffer(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data).position(0);
        return fb;
    }

    private static int compileShader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            android.util.Log.e("CharmanderGL", "Shader compile error: " + GLES20.glGetShaderInfoLog(s));
        }
        return s;
    }

    private static int buildProgram(String vert, String frag) {
        int v = compileShader(GLES20.GL_VERTEX_SHADER, vert);
        int f = compileShader(GLES20.GL_FRAGMENT_SHADER, frag);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, v);
        GLES20.glAttachShader(p, f);
        GLES20.glLinkProgram(p);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            android.util.Log.e("CharmanderGL", "Program link error: " + GLES20.glGetProgramInfoLog(p));
        }
        GLES20.glDeleteShader(v);
        GLES20.glDeleteShader(f);
        return p;
    }
}
