package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** All persistent app data, stored as JSON in SharedPreferences. */
public class PreferencesManager {
    private static final String TAG = "CallerTune";
    private final SharedPreferences prefs;

    public PreferencesManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("callertune", Context.MODE_PRIVATE);
    }

    public synchronized List<AudioTrack> getTracks() {
        List<AudioTrack> list = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString("tracks", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                list.add(new AudioTrack(Uri.parse(o.getString("uri")), o.getString("name"), o.optLong("duration")));
            }
        } catch (JSONException e) {
            Log.e(TAG, "Audio list is damaged", e);
        }
        return list;
    }

    public synchronized void addTrack(AudioTrack track) {
        List<AudioTrack> list = getTracks();
        list.add(0, track);
        saveTracks(list);
    }

    public synchronized void removeTrack(Uri uri) {
        List<AudioTrack> list = getTracks();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).uri.equals(uri)) list.remove(i);
        }
        saveTracks(list);
    }

    private void saveTracks(List<AudioTrack> list) {
        JSONArray array = new JSONArray();
        try {
            for (AudioTrack t : list) {
                array.put(new JSONObject().put("uri", t.uri.toString()).put("name", t.name)
                        .put("duration", t.durationMs));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("tracks", array.toString()).apply();
    }

    private JSONObject assignments() {
        try {
            return new JSONObject(prefs.getString("assignments", "{}"));
        } catch (JSONException e) {
            Log.e(TAG, "Assignment list is damaged", e);
            return new JSONObject();
        }
    }

    private static Assignment parse(String key, JSONObject o) {
        return new Assignment(key, o.optLong("id"), o.optString("name"), o.optString("uri"),
                o.optString("audio"), o.has("original") ? o.optString("original") : null, o.optLong("time"));
    }

    public synchronized Assignment getAssignment(String lookupKey) {
        JSONObject o = assignments().optJSONObject(lookupKey);
        return o == null ? null : parse(lookupKey, o);
    }

    /** Newest first. */
    public synchronized List<Assignment> getAssignments() {
        JSONObject all = assignments();
        List<Assignment> list = new ArrayList<>();
        java.util.Iterator<String> keys = all.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            JSONObject o = all.optJSONObject(key);
            if (o != null) list.add(parse(key, o));
        }
        Collections.sort(list, (a, b) -> Long.compare(b.time, a.time));
        return list;
    }

    public synchronized void saveAssignment(Assignment a) {
        JSONObject all = assignments();
        try {
            JSONObject o = new JSONObject().put("id", a.contactId).put("name", a.contactName)
                    .put("uri", a.audioUri).put("audio", a.audioName).put("time", a.time);
            if (a.originalRingtone != null) o.put("original", a.originalRingtone);
            all.put(a.lookupKey, o);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("assignments", all.toString()).commit();
    }

    public synchronized void removeAssignment(String lookupKey) {
        JSONObject all = assignments();
        all.remove(lookupKey);
        prefs.edit().putString("assignments", all.toString()).commit();
    }

    /** CallerTune's own default choice. It is separate from the system ringtone. */
    public AudioTrack getDefaultTrack() {
        String uri = prefs.getString("default_uri", null);
        if (uri == null) return null;
        return new AudioTrack(Uri.parse(uri), prefs.getString("default_name", "Audio"),
                prefs.getLong("default_duration", 0));
    }

    public void setDefaultTrack(AudioTrack track) {
        if (track == null) {
            prefs.edit().remove("default_uri").remove("default_name").remove("default_duration").apply();
        } else {
            prefs.edit().putString("default_uri", track.uri.toString()).putString("default_name", track.name)
                    .putLong("default_duration", track.durationMs).apply();
        }
    }

    public boolean isPureBlack() {
        return prefs.getBoolean("pure_black", false);
    }

    public void setPureBlack(boolean value) {
        prefs.edit().putBoolean("pure_black", value).apply();
    }

    public void resetPreferences() {
        prefs.edit().remove("default_uri").remove("default_name").remove("default_duration")
                .remove("pure_black").apply();
    }
}