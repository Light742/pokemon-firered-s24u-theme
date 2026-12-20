package com.firered.pokecomm;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.view.SurfaceHolder;

/**
 * Custom EGL14 + OpenGL ES 2.0 render thread controller that attaches cleanly to any
 * SurfaceHolder (WallpaperService.Engine, DreamService SurfaceView, or preview SurfaceView).
 */
public final class EglSurfaceController {

    public interface Renderer {
        void onSurfaceCreated();
        void onSurfaceChanged(int width, int height);
        void onDrawFrame(float dtSec);
        void onPause();
        void onResume();
        void onDestroy();
    }

    private final Renderer renderer;
    private final Object lock = new Object();
    private Thread thread;
    private volatile boolean running = false;
    private volatile boolean paused = false;
    private volatile SurfaceHolder holder;
    private volatile int width = 0;
    private volatile int height = 0;
    private volatile boolean surfaceDirty = false;
    private volatile boolean sizeDirty = false;

    public EglSurfaceController(Renderer renderer) {
        this.renderer = renderer;
    }

    public void attach(SurfaceHolder holder, int w, int h) {
        synchronized (lock) {
            this.holder = holder;
            this.width = w;
            this.height = h;
            this.surfaceDirty = true;
            this.sizeDirty = true;
            if (!running) {
                running = true;
                thread = new Thread(loopRunnable, "CharmanderEGLThread");
                thread.start();
            }
            lock.notifyAll();
        }
    }

    public void resize(int w, int h) {
        synchronized (lock) {
            if (w == width && h == height) return;
            this.width = w;
            this.height = h;
            this.sizeDirty = true;
            lock.notifyAll();
        }
    }

    public void detach() {
        synchronized (lock) {
            this.holder = null;
            this.surfaceDirty = true;
            lock.notifyAll();
        }
    }

    public void setPaused(boolean shouldPause) {
        synchronized (lock) {
            if (this.paused == shouldPause) return;
            this.paused = shouldPause;
            lock.notifyAll();
        }
        if (shouldPause) renderer.onPause();
        else renderer.onResume();
    }

    public void shutdown() {
        Thread t;
        synchronized (lock) {
            running = false;
            holder = null;
            t = thread;
            lock.notifyAll();
        }
        if (t != null) {
            try { t.join(1200); } catch (InterruptedException ignored) {}
        }
    }

    private final Runnable loopRunnable = new Runnable() {
        private EGLDisplay display = EGL14.EGL_NO_DISPLAY;
        private EGLContext context = EGL14.EGL_NO_CONTEXT;
        private EGLConfig config = null;
        private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;
        private boolean glInitialized = false;

        private boolean initEgl() {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            if (display == EGL14.EGL_NO_DISPLAY) return false;
            int[] ver = new int[2];
            if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) return false;

            int[] attribs = {
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE
            };
            EGLConfig[] configs = new EGLConfig[1];
            int[] num = new int[1];
            if (!EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, num, 0) || num[0] <= 0) {
                return false;
            }
            config = configs[0];
            int[] ctxAttribs = { EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE };
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0);
            return context != null && context != EGL14.EGL_NO_CONTEXT;
        }

        private void destroySurface() {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(display, eglSurface);
                    eglSurface = EGL14.EGL_NO_SURFACE;
                }
            }
        }

        private boolean createSurface(SurfaceHolder sh) {
            destroySurface();
            if (sh == null || sh.getSurface() == null || !sh.getSurface().isValid()) return false;
            try {
                int[] surfAttribs = { EGL14.EGL_NONE };
                eglSurface = EGL14.eglCreateWindowSurface(display, config, sh, surfAttribs, 0);
                if (eglSurface == null || eglSurface == EGL14.EGL_NO_SURFACE) return false;
                return EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context);
            } catch (Throwable ignored) {
                return false;
            }
        }

        private void releaseAll() {
            if (glInitialized) {
                try { renderer.onDestroy(); } catch (Throwable ignored) {}
                glInitialized = false;
            }
            destroySurface();
            if (display != EGL14.EGL_NO_DISPLAY) {
                if (context != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(display, context);
                    context = EGL14.EGL_NO_CONTEXT;
                }
                EGL14.eglTerminate(display);
                display = EGL14.EGL_NO_DISPLAY;
            }
        }

        @Override
        public void run() {
            if (!initEgl()) {
                running = false;
                return;
            }
            long lastNs = System.nanoTime();
            while (true) {
                SurfaceHolder curHolder;
                int w, h;
                boolean needSurf, needSize;
                synchronized (lock) {
                    while (running && (paused || holder == null)) {
                        try { lock.wait(100); } catch (InterruptedException ignored) {}
                        lastNs = System.nanoTime();
                    }
                    if (!running) break;
                    curHolder = holder;
                    w = width;
                    h = height;
                    needSurf = surfaceDirty;
                    needSize = sizeDirty;
                    surfaceDirty = false;
                    sizeDirty = false;
                }

                if (needSurf) {
                    if (!createSurface(curHolder)) {
                        try { Thread.sleep(32); } catch (InterruptedException ignored) {}
                        continue;
                    }
                    if (!glInitialized) {
                        renderer.onSurfaceCreated();
                        glInitialized = true;
                    }
                    needSize = true;
                }

                if (eglSurface == EGL14.EGL_NO_SURFACE) {
                    try { Thread.sleep(32); } catch (InterruptedException ignored) {}
                    continue;
                }

                if (needSize && w > 0 && h > 0) {
                    renderer.onSurfaceChanged(w, h);
                }

                long nowNs = System.nanoTime();
                float dt = Math.min(0.05f, Math.max(0.001f, (nowNs - lastNs) / 1_000_000_000f));
                lastNs = nowNs;

                try {
                    renderer.onDrawFrame(dt);
                    EGL14.eglSwapBuffers(display, eglSurface);
                } catch (Throwable ignored) {}

                // Pace smoothly at ~60fps without spinning CPU
                long frameMs = (System.nanoTime() - nowNs) / 1_000_000L;
                long sleepMs = 16L - frameMs;
                if (sleepMs > 1L) {
                    try { Thread.sleep(sleepMs); } catch (InterruptedException ignored) {}
                }
            }
            releaseAll();
        }
    };
}
