package com.ayan.muharib.ui;

import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.widget.Toast;

import java.util.Locale;

public class Speech implements TextToSpeech.OnInitListener {
    private TextToSpeech tts;
    private final Context ctx;
    private boolean ready = false;
    private boolean enabled = true;
    private String pending = null;
    private final Vibrator vibrator;

    public Speech(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.tts = new TextToSpeech(this.ctx, this);
        this.vibrator = (Vibrator) this.ctx.getSystemService(Context.VIBRATOR_SERVICE);
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            int res = tts.setLanguage(new Locale("ar"));
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault());
            }
            tts.setSpeechRate(0.98f);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String u) {}
                @Override public void onDone(String u) {}
                @Override public void onError(String u) {}
            });
            ready = true;
            if (pending != null) {
                String p = pending;
                pending = null;
                say(p);
            }
        }
    }

    public void setEnabled(boolean on) {
        enabled = on;
        if (!on && tts != null) tts.stop();
    }

    public void say(String text) {
        if (text == null || text.isEmpty()) return;
        if (!enabled) return;
        if (!ready) {
            pending = text;
            return;
        }
        if (tts != null) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ayan_" + System.currentTimeMillis());
        }
    }

    public void toast(String text) {
        Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show();
    }

    public void vibrate(int ms) {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vibrator.vibrate(ms);
        }
    }

    public void destroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
    }
}
