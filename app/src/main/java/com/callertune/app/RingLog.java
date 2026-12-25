package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Remembers that a call rang, and from whom when Android says so, until the call ends. */
public class RingLog {
    private static final long STALE = 3 * 60 * 60 * 1000L;
    private final SharedPreferences prefs;

    public RingLog(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("ringlog", Context.MODE_PRIVATE);
    }

    /** The phone started ringing. A null number keeps any number already known. */
    public void ringing(String number) {
        SharedPreferences.Editor e = prefs.edit().putBoolean("ringing", true).putLong("time", System.currentTimeMillis());
        if (number != null && !number.isEmpty()) e.putString("number", number);
        e.apply();
    }

    /** The screening service knows the number even when the phone broadcast does not. */
    public void heard(String number) {
        if (number == null || number.isEmpty()) return;
        prefs.edit().putString("number", number).putLong("heard", System.currentTimeMillis()).apply();
    }

    /** Returns the caller's number ("" if unknown) once per call, or null if no call rang. */
    public synchronized String takeEnded() {
        boolean ringing = prefs.getBoolean("ringing", false);
        long now = System.currentTimeMillis();
        boolean fresh = now - prefs.getLong("time", 0) < STALE;
        String number = prefs.getString("number", "");
        boolean numberFresh = now - Math.max(prefs.getLong("heard", 0), prefs.getLong("time", 0)) < STALE;
        prefs.edit().clear().commit();
        if (!ringing || !fresh) return null;
        return numberFresh ? number : "";
    }
}