package com.ayan.muharib.ui;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;

import java.util.Random;

public class SoundFX {
    private final AudioTrack track;
    private final Random rnd = new Random();
    private final int rate = 22050;
    private boolean enabled = true;

    public SoundFX() {
        int buf = rate * 2 / 4;
        track = new AudioTrack(AudioManager.STREAM_MUSIC, rate,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                Math.max(buf, AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)),
                AudioTrack.MODE_STREAM);
        track.play();
    }

    public void setEnabled(boolean on) { enabled = on; }

    public void play(String kind) {
        if (!enabled) return;
        switch (kind) {
            case "shot": noise(0.085f, 0.85f, 0.78f); break;
            case "explosion": noise(0.45f, 0.95f, 0.90f); break;
            case "destroy": noise(0.22f, 0.70f, 0.88f); break;
            case "hit": tone(180f, 0.09f, 0.55f); break;
            case "pickup": tone(880f, 0.08f, 0.35f); break;
            case "reload": tone(420f, 0.06f, 0.30f); break;
            case "heal": tone(660f, 0.16f, 0.35f); break;
            case "throw": tone(300f, 0.07f, 0.30f); break;
            case "chime": tone(523f, 0.22f, 0.35f); break;
            default: break;
        }
    }

    private void noise(float dur, float amp, float decay) {
        int n = (int) (rate * dur);
        short[] buf = new short[n];
        float prev = 0f;
        for (int i = 0; i < n; i++) {
            float env = (float) Math.pow(1f - (float) i / n, decay * 8f);
            float white = (rnd.nextFloat() * 2f - 1f);
            prev = prev * 0.55f + white * 0.45f;
            float s = (white * 0.65f + prev * 0.45f) * amp * env;
            buf[i] = (short) (Math.max(-1f, Math.min(1f, s)) * 26000);
        }
        write(buf);
    }

    private void tone(float freq, float dur, float amp) {
        int n = (int) (rate * dur);
        short[] buf = new short[n];
        for (int i = 0; i < n; i++) {
            float t = (float) i / rate;
            float env = (float) Math.pow(1f - (float) i / n, 2.2f);
            float s = (float) Math.sin(2 * Math.PI * freq * t) * amp * env;
            buf[i] = (short) (s * 22000);
        }
        write(buf);
    }

    private void write(short[] buf) {
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                track.write(buf, 0, buf.length, AudioTrack.WRITE_NON_BLOCKING);
            } else {
                track.write(buf, 0, buf.length);
            }
        } catch (Throwable ignored) {}
    }

    public void release() {
        try { track.stop(); track.release(); } catch (Throwable ignored) {}
    }
}
