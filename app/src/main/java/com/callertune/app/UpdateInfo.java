package com.callertune.app;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One release described by the hosted update.json. */
public final class UpdateInfo {
    public int versionCode;
    public String versionName = "";
    public String title = "";
    public final List<String> notes = new ArrayList<>();
    public boolean critical;
    /** Every installed version below this counts as a critical update. */
    public int minVersionCode;
    public String apkUrl = "";
    public String sha256 = "";
    public String releaseUrl = "";
    public long sizeBytes;
    /** The text it was parsed from, kept so it can be remembered between launches. */
    public String raw = "";

    public static UpdateInfo parse(String raw) throws JSONException {
        JSONObject o = new JSONObject(raw);
        UpdateInfo u = new UpdateInfo();
        u.raw = raw;
        u.versionCode = o.getInt("versionCode");
        u.versionName = o.optString("versionName", String.valueOf(u.versionCode));
        u.title = o.optString("title", "");
        u.critical = o.optBoolean("critical", false);
        u.minVersionCode = o.optInt("minVersionCode", 0);
        u.apkUrl = o.optString("apkUrl", "");
        u.sha256 = o.optString("sha256", "").trim().toLowerCase(Locale.US);
        u.releaseUrl = o.optString("releaseUrl", "");
        u.sizeBytes = o.optLong("sizeBytes", 0);
        JSONArray list = o.optJSONArray("notes");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) u.notes.add(list.optString(i));
        } else if (o.has("notes")) {
            u.notes.add(o.optString("notes"));
        }
        return u;
    }

    public boolean isNewerThan(int installedCode) {
        return versionCode > installedCode;
    }

    public boolean isCriticalFor(int installedCode) {
        return isNewerThan(installedCode) && (critical || installedCode < minVersionCode);
    }

    /** An APK is only offered when it comes over https with a published SHA-256. */
    public boolean canDownload() {
        return apkUrl.startsWith("https://") && sha256.matches("[0-9a-f]{64}");
    }

    public boolean hasReleasePage() {
        return releaseUrl.startsWith("https://");
    }

    public String notesText() {
        StringBuilder text = new StringBuilder();
        for (String line : notes) text.append("• ").append(line).append("\n");
        return text.toString().trim();
    }

    /** Compares names such as 1.0.9 and 1.0.10 number by number. Negative: a is older. */
    public static int compareNames(String a, String b) {
        String[] x = a.split("[^0-9]+");
        String[] y = b.split("[^0-9]+");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            long p = i < x.length && !x[i].isEmpty() ? Long.parseLong(x[i]) : 0;
            long q = i < y.length && !y[i].isEmpty() ? Long.parseLong(y[i]) : 0;
            if (p != q) return Long.compare(p, q);
        }
        return 0;
    }

    @SuppressWarnings("deprecation")
    public static int installedCode(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) info.getLongVersionCode() : info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    public static String installedName(Context context) {
        try {
            String name = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
            return name == null ? "unknown" : name;
        } catch (PackageManager.NameNotFoundException e) {
            return "unknown";
        }
    }
}