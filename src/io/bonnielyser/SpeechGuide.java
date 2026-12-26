package io.bonnielyser;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.Locale;
import java.util.Set;

/** Opt-in speech using only installed, non-network English voices when available. */
final class SpeechGuide {
    private final Context context;
    private final Runnable unavailable;
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextToSpeech engine;
    private boolean ready, closed, initializing;
    private String pending;

    SpeechGuide(Context context, Runnable unavailable) {
        this.context = context.getApplicationContext();
        this.unavailable = unavailable;
    }

    void speak(String text) {
        if (closed) return;
        if (ready) {
            if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pet-summary") == TextToSpeech.ERROR) unavailable.run();
            return;
        }
        pending = text;
        if (initializing) return;
        initializing = true;
        engine = new TextToSpeech(context, status -> main.post(() -> initialized(status)));
    }

    private void initialized(int status) {
        initializing = false;
        if (closed) return;
        boolean available = false;
        if (status == TextToSpeech.SUCCESS && engine != null) {
            try {
                Set<Voice> voices = engine.getVoices();
                if (voices != null) {
                    for (Voice voice : voices) {
                        if (!voice.isNetworkConnectionRequired() &&
                                voice.getLocale().getLanguage().equals(Locale.ENGLISH.getLanguage()) &&
                                (voice.getFeatures() == null || !voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))) {
                            if (engine.setVoice(voice) == TextToSpeech.SUCCESS) {
                                available = true;
                                break;
                            }
                        }
                    }
                }
            } catch (RuntimeException ignored) { /* unavailable engine; keep visual summary */ }
        }
        ready = available;
        String text = pending;
        pending = null;
        if (!ready) {
            if (engine != null) engine.shutdown();
            engine = null;
            if (text != null) unavailable.run();
        } else if (text != null) speak(text);
    }

    void stop() {
        pending = null;
        if (engine != null && ready) engine.stop();
    }
    void close() {
        closed = true;
        stop();
        if (engine != null) engine.shutdown();
        engine = null;
        ready = false;
    }
}
