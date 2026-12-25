package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Shared Ringtone connections, saved on this phone only. */
public class SharedStore {
    public static final String WAITING = "waiting";
    public static final String ACCEPTED = "accepted";
    public static final String REJECTED = "rejected";
    public static final String OFF = "off";
    public static final String STOPPED = "stopped";

    private final SharedPreferences prefs;

    public SharedStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("shared", Context.MODE_PRIVATE);
    }

    private JSONObject all() {
        try {
            return new JSONObject(prefs.getString("links", "{}"));
        } catch (JSONException e) {
            Log.e("CallerTune", "Connection list is damaged", e);
            return new JSONObject();
        }
    }

    public synchronized JSONObject get(String id) {
        return all().optJSONObject(id);
    }

    /** Newest first. */
    public synchronized List<JSONObject> list() {
        JSONObject all = all();
        List<JSONObject> list = new ArrayList<>();
        Iterator<String> keys = all.keys();
        while (keys.hasNext()) {
            JSONObject link = all.optJSONObject(keys.next());
            if (link != null) list.add(link);
        }
        Collections.sort(list, (a, b) -> Long.compare(b.optLong("time"), a.optLong("time")));
        return list;
    }

    public synchronized void save(JSONObject link) {
        JSONObject all = all();
        try {
            all.put(link.getString("id"), link);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("links", all.toString()).commit();
    }

    public synchronized void remove(String id) {
        JSONObject all = all();
        all.remove(id);
        prefs.edit().putString("links", all.toString()).commit();
    }

    public static JSONObject link(String id, boolean incoming, String who, String audio, String status) {
        try {
            return new JSONObject().put("id", id).put("incoming", incoming).put("who", who)
                    .put("audio", audio).put("status", status).put("time", System.currentTimeMillis());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void put(JSONObject link, String key, Object value) {
        try {
            link.put(key, value);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}