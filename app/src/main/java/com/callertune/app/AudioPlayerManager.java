package com.callertune.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;

import java.io.IOException;

/** One MediaPlayer with audio focus. */
public class AudioPlayerManager {
    public interface Listener {
        void onStateChanged();

        void onError(String message);
    }

    private final Context context;
    private final AudioManager audio;
    private final Listener listener;
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private final AudioManager.OnAudioFocusChangeListener focus = change -> {
        if (change < 0) pause();
    };
    private AudioFocusRequest focusRequest;
    private MediaPlayer player;
    private boolean prepared;
    private Uri current;

    public AudioPlayerManager(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        audio = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
    }

    public void play(Uri uri) {
        release();
        current = uri;
        player = new MediaPlayer();
        player.setAudioAttributes(attributes);
        player.setOnPreparedListener(p -> {
            prepared = true;
            resume();
        });
        player.setOnCompletionListener(p -> stop());
        player.setOnErrorListener((p, what, extra) -> {
            release();
            listener.onError("This audio file could not be played.");
            return true;
        });
        try {
            player.setDataSource(context, uri);
            player.prepareAsync();
        } catch (IOException | RuntimeException e) {
            release();
            listener.onError("The audio file is missing or inaccessible.");
        }
    }

    public void resume() {
        if (player == null || !prepared) return;
        int result;
        if (Build.VERSION.SDK_INT >= 26) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attributes).setOnAudioFocusChangeListener(focus).build();
            result = audio.requestAudioFocus(focusRequest);
        } else {
            result = audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        }
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            listener.onError("Another app is using audio right now.");
            return;
        }
        player.start();
        listener.onStateChanged();
    }

    public void pause() {
        if (player != null && prepared && player.isPlaying()) {
            player.pause();
            listener.onStateChanged();
        }
    }

    public void stop() {
        release();
    }

    public void seekTo(int ms) {
        if (player != null && prepared) player.seekTo(ms);
    }

    public boolean isPlaying() {
        return player != null && prepared && player.isPlaying();
    }

    public int position() {
        return player != null && prepared ? player.getCurrentPosition() : 0;
    }

    public int duration() {
        return player != null && prepared ? player.getDuration() : 0;
    }

    public Uri current() {
        return current;
    }

    public void release() {
        if (player != null) {
            player.release();
            player = null;
        }
        prepared = false;
        current = null;
        if (Build.VERSION.SDK_INT >= 26) {
            if (focusRequest != null) audio.abandonAudioFocusRequest(focusRequest);
            focusRequest = null;
        } else {
            audio.abandonAudioFocus(focus);
        }
        listener.onStateChanged();
    }
}