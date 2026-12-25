package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** What the Update Center remembers between launches. */
public final class UpdateStore {
    private final SharedPreferences p;

    public UpdateStore(Context context) {
        p = context.getApplicationContext().getSharedPreferences("update", Context.MODE_PRIVATE);
    }

    public String manifestUrl() {
        String own = p.getString("url", "");
        return own.isEmpty() ? UpdateConfig.MANIFEST_URL : own;
    }

    public String savedUrl() {
        return p.getString("url", "");
    }

    public void setUrl(String url) {
        p.edit().putString("url", url).apply();
    }

    public long lastChecked() {
        return p.getLong("checked", 0);
    }

    public void setChecked(long time) {
        p.edit().putLong("checked", time).apply();
    }

    public UpdateInfo cached() {
        String raw = p.getString("cached", null);
        if (raw == null) return null;
        try {
            return UpdateInfo.parse(raw);
        } catch (JSONException e) {
            android.util.Log.w("CallerTune", "Cached update info unreadable", e);
            return null;
        }
    }

    public void setCached(String raw) {
        p.edit().putString("cached", raw).apply();
    }

    // ---- gentle on the update server: ETag, back-off after trouble, checks spread over time ----

    public String etag() {
        return p.getString("etag", "");
    }

    public void setEtag(String etag) {
        p.edit().putString("etag", etag == null ? "" : etag).apply();
    }

    public void noteSuccess() {
        p.edit().remove("failures").remove("backoff").apply();
    }

    /** After a server problem the automatic check waits longer each time: 1, 2, 4 hours ... at most 48. */
    public void noteFailure(long serverAskedMillis) {
        int failures = Math.min(p.getInt("failures", 0) + 1, 6);
        long wait = serverAskedMillis > 0 ? Math.min(serverAskedMillis, 72L * 3600_000L)
                : Math.min(48L * 3600_000L, (30L * 60_000L) << failures);
        p.edit().putInt("failures", failures).putLong("backoff", System.currentTimeMillis() + wait).apply();
    }

    /**
     * True when the automatic check may run now. Each phone adds its own fixed random delay of up to
     * a quarter of the interval, so a million phones do not all ask at the same minute.
     */
    public boolean autoCheckDue(long now) {
        if (now < p.getLong("backoff", 0)) return false;
        long interval = UpdateConfig.AUTO_CHECK_HOURS * 3600_000L;
        long jitter = p.getLong("jitter", -1);
        if (jitter < 0) {
            jitter = (long) (new java.util.Random().nextDouble() * 0.25 * interval);
            p.edit().putLong("jitter", jitter).apply();
        }
        return now - lastChecked() > interval + jitter;
    }

    /** The version the person chose Later for. Optional updates for it stay quiet. */
    public int laterCode() {
        return p.getInt("later", 0);
    }

    public void setLater(int code) {
        p.edit().putInt("later", code).apply();
    }

    public String status() {
        return p.getString("status", "");
    }

    public void setStatus(String status) {
        p.edit().putString("status", status).apply();
    }

    /** The version code an install was started for, so success can be confirmed on the next launch. */
    public int pendingTo() {
        return p.getInt("pending", 0);
    }

    public void setPendingTo(int code) {
        p.edit().putInt("pending", code).apply();
    }

    public void log(String line) {
        List<String> all = history();
        all.add(0, new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(new Date()) + "  " + line);
        while (all.size() > 15) all.remove(all.size() - 1);
        p.edit().putString("history", new JSONArray(all).toString()).apply();
    }

    public List<String> history() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray list = new JSONArray(p.getString("history", "[]"));
            for (int i = 0; i < list.length(); i++) out.add(list.getString(i));
        } catch (JSONException e) {
            android.util.Log.w("CallerTune", "Update history unreadable", e);
        }
        return out;
    }
}