package com.firered.pokecomm;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure PCM Game Boy Advance FireRed pulse-wave sound synthesizer.
 * Zero external audio assets required; runs asynchronously off the UI thread.
 */
public final class GbaSoundEngine {
    private static final int SAMPLE_RATE = 22050;
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    public static void playMenuSelect(Context ctx) {
        if (!GbaPrefs.isSfxEnabled(ctx)) return;
        playSequence(new double[][] {
            { 880.0, 26, 0.22 },
            { 1318.5, 42, 0.24 }
        });
    }

    public static void playCursorMove(Context ctx) {
        if (!GbaPrefs.isSfxEnabled(ctx)) return;
        playSequence(new double[][] {
            { 660.0, 20, 0.16 }
        });
    }

    public static void playTextTick(Context ctx) {
        if (!GbaPrefs.isSfxEnabled(ctx)) return;
        playSequence(new double[][] {
            { 784.0, 10, 0.10 }
        });
    }

    public static void playSendChime(Context ctx) {
        if (!GbaPrefs.isSfxEnabled(ctx)) return;
        // Classic FireRed Mail Sent ascending triad
        playSequence(new double[][] {
            { 1046.5, 45, 0.20 },
            { 1318.5, 45, 0.22 },
            { 1568.0, 90, 0.24 }
        });
    }

    public static void playReceiveChime(Context ctx) {
        if (!GbaPrefs.isSfxEnabled(ctx)) return;
        // Classic GBA Poké Center / New Mail alert motif
        playSequence(new double[][] {
            { 784.0, 55, 0.18 },
            { 0.0,   20, 0.0  },
            { 784.0, 55, 0.18 },
            { 987.8, 65, 0.20 },
            { 1174.7, 120, 0.22 }
        });
    }

    private static void playSequence(final double[][] notes) {
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    int totalSamples = 0;
                    for (double[] n : notes) {
                        totalSamples += (int) (SAMPLE_RATE * (n[1] / 1000.0));
                    }
                    if (totalSamples <= 0) return;

                    short[] pcm = new short[totalSamples];
                    int offset = 0;
                    for (double[] n : notes) {
                        double freq = n[0];
                        int len = (int) (SAMPLE_RATE * (n[1] / 1000.0));
                        double vol = n[2];
                        for (int i = 0; i < len && (offset + i) < totalSamples; i++) {
                            if (freq <= 0.0) {
                                pcm[offset + i] = 0;
                            } else {
                                // 25% duty cycle pulse wave = authentic Game Boy / GBA PSG timbre
                                double phase = (i * freq / SAMPLE_RATE) % 1.0;
                                double wave = (phase < 0.25) ? 1.0 : -0.5;
                                // Fast decay envelope to avoid speaker clicks
                                double env = 1.0;
                                int fade = Math.min(len / 4, 80);
                                if (i < 24) env = i / 24.0;
                                else if (i > len - fade) env = Math.max(0.0, (len - i) / (double) Math.max(1, fade));
                                pcm[offset + i] = (short) (wave * vol * env * 32767.0);
                            }
                        }
                        offset += len;
                    }

                    int minBuf = AudioTrack.getMinBufferSize(
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    );
                    int bufSize = Math.max(minBuf, pcm.length * 2);

                    AudioTrack track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                        .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                        .setBufferSizeInBytes(bufSize)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();

                    track.write(pcm, 0, pcm.length);
                    track.play();
                    long waitMs = (long) ((pcm.length * 1000.0) / SAMPLE_RATE) + 35L;
                    Thread.sleep(waitMs);
                    track.stop();
                    track.release();
                } catch (Throwable ignored) {
                }
            }
        });
    }
}
