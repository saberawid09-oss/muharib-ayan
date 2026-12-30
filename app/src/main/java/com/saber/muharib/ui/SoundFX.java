package com.saber.muharib.ui;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Build;

import java.util.HashMap;
import java.util.Map;

public class SoundFX {
    private SoundPool pool;
    private final Map<String, Integer> ids = new HashMap<>();
    private MediaPlayer ambient;
    private boolean enabled = true;
    private final Context ctx;

    public SoundFX(Context context) {
        ctx = context.getApplicationContext();
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build();
        } catch (Throwable t) {
            pool = new SoundPool(6, android.media.AudioManager.STREAM_MUSIC, 0);
        }
        load("shot", "audio/shot.wav");
        load("explosion", "audio/explosion.wav");
        load("pickup", "audio/pickup.wav");
        load("hit", "audio/hit.wav");
        load("reload", "audio/reload.wav");
        load("heal", "audio/pickup.wav");
        load("throw", "audio/click.wav");
        load("chime", "audio/win.wav");
        load("destroy", "audio/explosion.wav");
        load("footstep", "audio/footstep.wav");
        load("radar", "audio/radar.wav");
        load("warning", "audio/warning.wav");
        load("enemy_near", "audio/enemy_near.wav");
        load("loot", "audio/loot.wav");
        load("victory", "audio/victory.wav");
        load("defeat", "audio/defeat.wav");
        load("heartbeat", "audio/heartbeat.wav");
        try {
            AssetFileDescriptor afd = ctx.getAssets().openFd("audio/ambient.wav");
            ambient = new MediaPlayer();
            ambient.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            ambient.setLooping(true);
            ambient.setVolume(0.25f, 0.25f);
            ambient.prepare();
            ambient.start();
        } catch (Throwable ignored) {}
    }

    private void load(String key, String asset) {
        try {
            AssetFileDescriptor afd = ctx.getAssets().openFd(asset);
            ids.put(key, pool.load(afd, 1));
            afd.close();
        } catch (Throwable ignored) {}
    }

    public void setEnabled(boolean on) {
        enabled = on;
        if (ambient != null) {
            try { if (on) ambient.start(); else ambient.pause(); } catch (Throwable ignored) {}
        }
    }

    public void play(String kind) {
        if (!enabled || pool == null) return;
        Integer id = ids.get(kind);
        if (id == null) return;
        try { pool.play(id, 1f, 1f, 1, 0, 1f); } catch (Throwable ignored) {}
    }

    public void release() {
        try { if (pool != null) pool.release(); } catch (Throwable ignored) {}
        try { if (ambient != null) { ambient.stop(); ambient.release(); } } catch (Throwable ignored) {}
        pool = null; ambient = null;
    }
}
