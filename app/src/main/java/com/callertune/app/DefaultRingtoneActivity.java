package com.callertune.app;

import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;

public class DefaultRingtoneActivity extends BaseActivity {
    private static final int REQUEST_TRACK = 61;
    private PlayerBar player;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_default);
        player = new PlayerBar(this);
        findViewById(R.id.choose).setOnClickListener(v -> startActivityForResult(
                new Intent(this, AudioLibraryActivity.class)
                        .putExtra(AudioLibraryActivity.EXTRA_PICK, true), REQUEST_TRACK));
        findViewById(R.id.preview).setOnClickListener(v -> {
            AudioTrack track = prefs.getDefaultTrack();
            if (track != null) player.play(track);
        });
        findViewById(R.id.setSystem).setOnClickListener(v -> setSystemRingtone());
        findViewById(R.id.systemSettings).setOnClickListener(v ->
                open(new Intent(Settings.ACTION_SOUND_SETTINGS)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onStop() {
        player.stop();
        super.onStop();
    }

    private void refresh() {
        AudioTrack track = prefs.getDefaultTrack();
        setText(R.id.tone, track == null ? "Not set" : track.name);
        findViewById(R.id.preview).setEnabled(track != null);
        findViewById(R.id.setSystem).setEnabled(track != null);
        boolean active = track != null && track.uri.equals(
                RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE));
        setText(R.id.status, active ? "This is also the phone's ringtone."
                : "Saved in CallerTune only. The phone's ringtone is different.");
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != REQUEST_TRACK || result != RESULT_OK || data == null) return;
        for (AudioTrack track : prefs.getTracks()) {
            if (track.uri.equals(data.getData())) prefs.setDefaultTrack(track);
        }
    }

    private void setSystemRingtone() {
        AudioTrack track = prefs.getDefaultTrack();
        if (track == null) return;
        if (!Settings.System.canWrite(this)) {
            toast("Allow CallerTune to modify system settings, then tap the button again.");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (android.content.ActivityNotFoundException e) {
                toast("This phone does not offer that permission. Use the sound settings instead.");
            }
            return;
        }
        if (!AudioPickerManager.isReadable(this, track.uri)) {
            toast("The audio file is missing.");
            return;
        }
        try {
            RingtoneManager.setActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE, track.uri);
        } catch (RuntimeException e) {
            toast("Android refused the change: " + e.getMessage());
            return;
        }
        refresh();
        boolean ok = track.uri.equals(
                RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE));
        toast(ok ? "Phone ringtone changed." : "This phone did not keep the change. Use the sound settings.");
    }
}