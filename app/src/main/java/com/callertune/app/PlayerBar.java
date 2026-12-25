package com.callertune.app;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

/** Preview player controls (layout view_player.xml), shared by several screens. */
public class PlayerBar implements AudioPlayerManager.Listener {
    private final Activity activity;
    private final View root;
    private final TextView title;
    private final TextView time;
    private final Button toggle;
    private final Waveform wave;
    private final AudioPlayerManager player;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::onStateChanged;

    public PlayerBar(Activity activity) {
        this.activity = activity;
        root = activity.findViewById(R.id.player);
        title = activity.findViewById(R.id.playerTitle);
        time = activity.findViewById(R.id.playerTime);
        toggle = activity.findViewById(R.id.playerToggle);
        wave = activity.findViewById(R.id.playerWave);
        player = new AudioPlayerManager(activity, this);
        toggle.setOnClickListener(v -> {
            if (player.isPlaying()) player.pause();
            else player.resume();
        });
        activity.findViewById(R.id.playerStop).setOnClickListener(v -> player.stop());
        wave.setSeek(fraction -> {
            player.seekTo((int) (fraction * player.duration()));
            onStateChanged();
        });
    }

    public void play(AudioTrack track) {
        player.play(track.uri);
        title.setText(track.name);
        wave.load(track.uri);
        root.setVisibility(View.VISIBLE);
    }

    public void stop() {
        player.stop();
    }

    @Override
    public void onStateChanged() {
        if (player == null) return;
        handler.removeCallbacks(tick);
        if (player.current() == null) {
            root.setVisibility(View.GONE);
            return;
        }
        update(toggle, player.isPlaying() ? "Pause" : "Play");
        wave.setProgress(player.duration() > 0 ? player.position() / (float) player.duration() : 0);
        update(time, AudioTrack.time(player.position()) + " / " + AudioTrack.time(player.duration()));
        if (player.isPlaying()) handler.postDelayed(tick, 33);
    }

    /** setText redoes the layout, so only call it when the words change. */
    private static void update(TextView view, String value) {
        if (!value.contentEquals(view.getText())) view.setText(value);
    }

    @Override
    public void onError(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }
}