package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** One list of ringtones per contact, kept on this phone. */
public class CollectionStore {
    public static class Item {
        public final String uri;
        public final String name;
        public final long duration;

        public Item(String uri, String name, long duration) {
            this.uri = uri;
            this.name = name;
            this.duration = duration;
        }
    }

    public static class Collection {
        public String key;
        public long contactId;
        public String contactName = "";
        public boolean shuffle = startsShuffled;
        /** The uri of the track now set on the contact, or null. */
        public String current;
        public String lastError = "";
        public final List<Item> items = new ArrayList<>();

        public int indexOfCurrent() {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).uri.equals(current)) return i;
            }
            return -1;
        }
    }

    /** Set from Settings each time the store is opened, so new collections follow it. */
    private static boolean startsShuffled = true;

    /** One lock and one parsed copy for every CollectionStore, so a lookup does not re-read everything. */
    private static final Object LOCK = new Object();
    private static String parsedFrom;
    private static JSONObject parsed;

    private final SharedPreferences prefs;

    public CollectionStore(Context context) {
        startsShuffled = ShuffleDefaultCheckBox.enabled(context);
        prefs = context.getApplicationContext().getSharedPreferences("collections", Context.MODE_PRIVATE);
    }

    /** Parsed only when the saved text has changed since the last look. Call while holding LOCK. */
    private JSONObject all() {
        String raw = prefs.getString("all", "{}");
        if (parsed != null && raw.equals(parsedFrom)) return parsed;
        try {
            parsed = new JSONObject(raw);
        } catch (JSONException e) {
            Diagnostics.problem("Ringtone collections are damaged", e);
            parsed = new JSONObject();
        }
        parsedFrom = raw;
        return parsed;
    }

    /** Writes the collections and remembers them as the parsed copy. Call while holding LOCK. */
    private void write(JSONObject all) {
        String text = all.toString();
        if (!prefs.edit().putString("all", text).commit()) {
            // Not saved: forget the cached copy so the next read shows what is really stored.
            parsed = null;
            Diagnostics.problem("Saving ringtone collections", new java.io.IOException("commit returned false"));
            return;
        }
        parsed = all;
        parsedFrom = text;
    }

    public Collection get(String key) {
        synchronized (LOCK) {
            JSONObject o = all().optJSONObject(key);
            if (o == null) return null;
            Collection c = new Collection();
            c.key = key;
            c.contactId = o.optLong("id");
            c.contactName = o.optString("name");
            c.shuffle = o.optBoolean("shuffle", true);
            c.current = o.has("current") ? o.optString("current") : null;
            c.lastError = o.optString("error");
            JSONArray items = o.optJSONArray("items");
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject t = items.optJSONObject(i);
                if (t != null) c.items.add(new Item(t.optString("uri"), t.optString("name"), t.optLong("duration")));
            }
            return c;
        }
    }

    public void save(Collection c) {
        synchronized (LOCK) {
            JSONObject all = all();
            try {
                JSONArray items = new JSONArray();
                for (Item t : c.items) {
                    items.put(new JSONObject().put("uri", t.uri).put("name", t.name).put("duration", t.duration));
                }
                JSONObject o = new JSONObject().put("id", c.contactId).put("name", c.contactName)
                        .put("shuffle", c.shuffle).put("error", c.lastError).put("items", items);
                if (c.current != null) o.put("current", c.current);
                all.put(c.key, o);
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            write(all);
        }
    }

    public void remove(String key) {
        synchronized (LOCK) {
            JSONObject all = all();
            all.remove(key);
            write(all);
        }
    }

    public List<String> keys() {
        synchronized (LOCK) {
            List<String> list = new ArrayList<>();
            Iterator<String> it = all().keys();
            while (it.hasNext()) list.add(it.next());
            return list;
        }
    }
}