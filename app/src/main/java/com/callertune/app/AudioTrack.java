package com.callertune.app;

import android.net.Uri;

public class AudioTrack {
    public final Uri uri;
    public final String name;
    public final long durationMs;

    public AudioTrack(Uri uri, String name, long durationMs) {
        this.uri = uri;
        this.name = name;
        this.durationMs = durationMs;
    }

    public static String time(long ms) {
        if (ms <= 0) return "--:--";
        long seconds = ms / 1000;
        return String.format(java.util.Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }
}