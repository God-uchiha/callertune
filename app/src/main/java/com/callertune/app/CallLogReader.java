package com.callertune.app;

import android.Manifest;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.provider.CallLog;
import android.text.format.DateFormat;
import android.text.format.DateUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the phone's own call history, newest first, only to show it on screen.
 * Nothing from the call history is saved by CallerTune or sent anywhere.
 */
public final class CallLogReader {
    public static final int REQUEST = 71;

    private CallLogReader() {
    }

    /** One call, or several calls in a row with the same person and the same kind. */
    public static final class Entry {
        public String number = "";
        public String name = "";
        public int type;
        public long date;
        public long duration;
        public int count = 1;

        public boolean isPrivate() {
            return number.isEmpty();
        }

        /** The name, or the number, or "Private number". */
        public String title() {
            if (!name.isEmpty()) return name;
            return number.isEmpty() ? "Private number" : number;
        }
    }

    public static boolean canRead(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED;
    }

    public static void request(Activity activity) {
        activity.requestPermissions(new String[]{Manifest.permission.READ_CALL_LOG}, REQUEST);
    }

    /** The latest calls, with repeats of the same kind folded together. Call off the main thread. */
    public static List<Entry> recent(Context context, int limit) {
        ContentResolver resolver = context.getApplicationContext().getContentResolver();
        String[] columns = {CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE,
                CallLog.Calls.DURATION, CallLog.Calls.CACHED_NAME};
        List<Entry> list = new ArrayList<>();
        Cursor c;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                Bundle query = new Bundle();
                query.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, CallLog.Calls.DATE + " DESC");
                query.putInt(ContentResolver.QUERY_ARG_LIMIT, limit);
                c = resolver.query(CallLog.Calls.CONTENT_URI, columns, query, null);
            } else {
                c = resolver.query(CallLog.Calls.CONTENT_URI, columns, null, null,
                        CallLog.Calls.DATE + " DESC LIMIT " + limit);
            }
        } catch (SecurityException e) {
            android.util.Log.w("CallerTune", "Call history permission was taken away", e);
            throw new IllegalStateException("CallerTune no longer has permission to read the call history.");
        }
        if (c == null) throw new IllegalStateException("The call history did not respond.");
        try {
            while (c.moveToNext()) {
                Entry e = new Entry();
                e.number = c.getString(0) == null ? "" : c.getString(0).trim();
                e.type = c.getInt(1);
                e.date = c.getLong(2);
                e.duration = c.getLong(3);
                e.name = c.getString(4) == null ? "" : c.getString(4).trim();
                Entry last = list.isEmpty() ? null : list.get(list.size() - 1);
                if (last != null && last.type == e.type && sameCaller(last.number, e.number)) {
                    last.count++;
                } else {
                    list.add(e);
                }
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** The latest calls with any of these numbers. Call off the main thread. */
    public static List<Entry> forNumbers(Context context, List<String> numbers, int limit) {
        List<Entry> found = new ArrayList<>();
        for (Entry e : recent(context, 500)) {
            if (e.isPrivate()) continue;
            for (String n : numbers) {
                if (Numbers.same(e.number, n)) {
                    found.add(e);
                    break;
                }
            }
            if (found.size() >= limit) break;
        }
        return found;
    }

    private static boolean sameCaller(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        return Numbers.same(a, b);
    }

    public static String kind(int type) {
        switch (type) {
            case CallLog.Calls.INCOMING_TYPE: return "Incoming";
            case CallLog.Calls.OUTGOING_TYPE: return "Outgoing";
            case CallLog.Calls.MISSED_TYPE: return "Missed";
            case CallLog.Calls.VOICEMAIL_TYPE: return "Voicemail";
            case CallLog.Calls.REJECTED_TYPE: return "Declined";
            case CallLog.Calls.BLOCKED_TYPE: return "Blocked";
            case CallLog.Calls.ANSWERED_EXTERNALLY_TYPE: return "Answered on another device";
            default: return "Call";
        }
    }

    /** For example: "Missed (3) · Yesterday, 6:12 PM". */
    public static String describe(Context context, Entry e) {
        StringBuilder text = new StringBuilder(kind(e.type));
        if (e.count > 1) text.append(" (").append(e.count).append(")");
        text.append(" · ").append(when(context, e.date));
        String length = length(e.duration);
        if (!length.isEmpty() && e.type != CallLog.Calls.MISSED_TYPE) text.append(" · ").append(length);
        return text.toString();
    }

    public static String when(Context context, long time) {
        String clock = DateFormat.getTimeFormat(context).format(new java.util.Date(time));
        if (DateUtils.isToday(time)) return clock;
        if (DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS)) return "Yesterday, " + clock;
        return DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH)
                + ", " + clock;
    }

    /** 75 becomes "1:15". Zero seconds gives an empty text. */
    public static String length(long seconds) {
        if (seconds <= 0) return "";
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        return h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
                : String.format(java.util.Locale.US, "%d:%02d", m, s);
    }
}