package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Call screening choices, blocked numbers and history, kept on this phone only. */
public class ScreenStore {
    public static final int RING = 0;
    public static final int SILENCE = 1;
    public static final int REJECT = 2;
    private static final int KEEP = 100;

    private final SharedPreferences prefs;

    public ScreenStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("screening", Context.MODE_PRIVATE);
    }

    private JSONArray array(String key) {
        try {
            return new JSONArray(prefs.getString(key, "[]"));
        } catch (JSONException e) {
            Log.e("CallerTune", "Damaged screening data: " + key, e);
            return new JSONArray();
        }
    }

    public int unknownAction() {
        return prefs.getInt("action", RING);
    }

    public void setUnknownAction(int action) {
        prefs.edit().putInt("action", action).apply();
    }

    public List<String> blocked() {
        JSONArray array = array("blocked");
        List<String> list = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) list.add(array.optString(i));
        return list;
    }

    public boolean isBlocked(String number) {
        for (String entry : blocked()) {
            if (Numbers.same(entry, number)) return true;
        }
        return false;
    }

    public void block(String number) {
        if (isBlocked(number)) return;
        prefs.edit().putString("blocked", array("blocked").put(number).toString()).apply();
    }

    public void unblock(String number) {
        JSONArray kept = new JSONArray();
        for (String entry : blocked()) {
            if (!entry.equals(number)) kept.put(entry);
        }
        prefs.edit().putString("blocked", kept.toString()).apply();
    }

    /** Newest first. */
    public List<JSONObject> history() {
        JSONArray array = array("history");
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject entry = array.optJSONObject(i);
            if (entry != null) list.add(entry);
        }
        return list;
    }

    public void record(String number, String what) {
        JSONArray next = new JSONArray();
        try {
            next.put(new JSONObject().put("number", number).put("what", what)
                    .put("time", System.currentTimeMillis()));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        List<JSONObject> old = history();
        for (int i = 0; i < old.size() && i < KEEP - 1; i++) next.put(old.get(i));
        prefs.edit().putString("history", next.toString()).apply();
    }

    public void clearHistory() {
        prefs.edit().remove("history").apply();
    }
}