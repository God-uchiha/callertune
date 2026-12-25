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

/** Message conversations and summaries, kept on this phone only. */
public class AssistantStore {
    private final SharedPreferences prefs;

    public AssistantStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("assistant", Context.MODE_PRIVATE);
    }

    private static String key(String number) {
        String digits = Numbers.digits(number);
        return digits.length() > 10 ? digits.substring(digits.length() - 10) : digits;
    }

    private JSONObject all() {
        try {
            return new JSONObject(prefs.getString("threads", "{}"));
        } catch (JSONException e) {
            Log.e("CallerTune", "Damaged conversations", e);
            return new JSONObject();
        }
    }

    public synchronized JSONObject get(String number) {
        JSONObject thread = all().optJSONObject(key(number));
        if (thread != null) return thread;
        try {
            return new JSONObject().put("number", number).put("text", "");
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized void save(JSONObject thread) {
        JSONObject all = all();
        try {
            thread.put("time", System.currentTimeMillis());
            all.put(key(thread.getString("number")), thread);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("threads", all.toString()).apply();
    }

    public synchronized void delete(String number) {
        JSONObject all = all();
        all.remove(key(number));
        prefs.edit().putString("threads", all.toString()).apply();
    }

    /** Urgent ones first, then newest. */
    public synchronized List<JSONObject> list() {
        JSONObject all = all();
        List<JSONObject> list = new ArrayList<>();
        Iterator<String> keys = all.keys();
        while (keys.hasNext()) {
            JSONObject thread = all.optJSONObject(keys.next());
            if (thread != null) list.add(thread);
        }
        Collections.sort(list, (a, b) -> {
            boolean x = "high".equals(a.optString("urgency"));
            boolean y = "high".equals(b.optString("urgency"));
            if (x != y) return x ? -1 : 1;
            return Long.compare(b.optLong("time"), a.optLong("time"));
        });
        return list;
    }

    public String facts() {
        return prefs.getString("facts", "");
    }

    public void setFacts(String facts) {
        prefs.edit().putString("facts", facts).apply();
    }
}