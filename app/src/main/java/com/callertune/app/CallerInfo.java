package com.callertune.app;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.PhoneLookup;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Who is calling: the saved contact's name and photo for a number, looked up off the main thread. */
public final class CallerInfo {
    public interface Done {
        void found(CallerInfo info);
    }

    public String number = "";
    public String name = "";
    public String photoUri;

    private static final Map<String, CallerInfo> CACHE = new HashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** The name, or the number, or "Unknown caller". */
    public String title() {
        if (!name.isEmpty()) return name;
        return number.isEmpty() ? "Unknown caller" : number;
    }

    /** Main thread only. Null when this number has not been looked up yet. */
    public static CallerInfo cached(String number) {
        return CACHE.get(number);
    }

    /** Forget earlier lookups, so a contact added since is found. Main thread only. */
    public static void clear() {
        CACHE.clear();
    }

    /** Main thread only. Calls back on the main thread, at once if the number is already known. */
    public static void find(Context context, String number, Done done) {
        CallerInfo known = CACHE.get(number);
        if (known != null) {
            done.found(known);
            return;
        }
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            CallerInfo info = lookup(app, number);
            MAIN.post(() -> {
                CACHE.put(number, info);
                done.found(info);
            });
        });
    }

    private static CallerInfo lookup(Context context, String number) {
        CallerInfo info = new CallerInfo();
        info.number = number;
        if (number.isEmpty()) return info;
        Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor c = context.getContentResolver().query(uri,
                new String[]{PhoneLookup.DISPLAY_NAME, PhoneLookup.PHOTO_THUMBNAIL_URI}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                info.name = c.getString(0) == null ? "" : c.getString(0);
                info.photoUri = c.getString(1);
            }
        } catch (SecurityException e) {
            android.util.Log.w("CallerTune", "Caller lookup needs the Contacts permission", e);
        }
        return info;
    }
}