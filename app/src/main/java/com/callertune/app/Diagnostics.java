package com.callertune.app;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Local-only problem record. Keeps error types, stack frames, memory figures and the reasons
 * Android gave for ending the app. Never stores names, numbers, passwords, keys or audio, and
 * never leaves the phone. Read it with: adb logcat -s CallerTune, or from the file diagnostics.log.
 */
public final class Diagnostics {
    private static final String TAG = "CallerTune";
    private static final long MAX_BYTES = 48 * 1024;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private static Context app;

    private Diagnostics() {
    }

    /** Call once from Application.onCreate. */
    public static void install(Context context) {
        app = context.getApplicationContext();
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                // Written on this thread: the process is about to end, so there is no time to queue it.
                append("CRASH in thread " + thread.getName() + "\n" + describe(error) + memory());
            } catch (RuntimeException e) {
                Log.e(TAG, "Could not write the crash record", e);
            }
            if (previous != null) previous.uncaughtException(thread, error);
        });
        WRITER.execute(Diagnostics::recordPreviousExits);
    }

    /** A handled problem worth keeping: what part failed, plus the error type and where. */
    public static void problem(String area, Throwable error) {
        Log.e(TAG, area + " failed", error);
        if (app == null) return;
        String text = "PROBLEM " + area + "\n" + describe(error) + memory();
        WRITER.execute(() -> append(text));
    }

    /** A note such as a task running far too long. */
    public static void note(String what) {
        Log.w(TAG, what);
        if (app == null) return;
        String text = "NOTE " + what + "\n" + memory();
        WRITER.execute(() -> append(text));
    }

    private static String describe(Throwable error) {
        StringBuilder out = new StringBuilder();
        int depth = 0;
        // Only class names and code positions. Messages can contain people's details, so they are left out.
        for (Throwable t = error; t != null && depth < 4; t = t.getCause(), depth++) {
            out.append(depth == 0 ? "  " : "  caused by ").append(t.getClass().getName()).append('\n');
            StackTraceElement[] frames = t.getStackTrace();
            for (int i = 0; i < Math.min(frames.length, 12); i++) out.append("    at ").append(frames[i]).append('\n');
        }
        return out.toString();
    }

    private static String memory() {
        Runtime rt = Runtime.getRuntime();
        StringBuilder out = new StringBuilder("  heap used ").append((rt.totalMemory() - rt.freeMemory()) >> 20)
                .append(" MB of ").append(rt.maxMemory() >> 20).append(" MB");
        ActivityManager manager = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager != null) {
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            manager.getMemoryInfo(info);
            out.append(", phone free ").append(info.availMem >> 20).append(" MB of ").append(info.totalMem >> 20)
                    .append(" MB, low memory ").append(info.lowMemory);
        }
        return out.append(", Android ").append(Build.VERSION.SDK_INT).append(", ").append(Build.MANUFACTURER)
                .append(' ').append(Build.MODEL).append('\n').toString();
    }

    /** Android remembers why earlier runs ended (freeze, low memory, crash). Copy new ones into our record. */
    private static void recordPreviousExits() {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            ActivityManager manager = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
            if (manager == null) return;
            SharedPreferences state = app.getSharedPreferences("diagnostics", Context.MODE_PRIVATE);
            long seen = state.getLong("lastExit", 0);
            long newest = seen;
            List<ApplicationExitInfo> exits = manager.getHistoricalProcessExitReasons(app.getPackageName(), 0, 8);
            for (ApplicationExitInfo exit : exits) {
                if (exit.getTimestamp() <= seen) continue;
                newest = Math.max(newest, exit.getTimestamp());
                append("PREVIOUS RUN ENDED reason=" + reasonName(exit.getReason()) + " importance="
                        + exit.getImportance() + " memoryKB=" + exit.getPss() + "\n  system said: "
                        + exit.getDescription() + "\n");
            }
            if (newest > seen) state.edit().putLong("lastExit", newest).apply();
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not read earlier exit reasons", e);
        }
    }

    private static String reasonName(int reason) {
        switch (reason) {
            case ApplicationExitInfo.REASON_ANR: return "ANR (app stopped responding)";
            case ApplicationExitInfo.REASON_CRASH: return "CRASH";
            case ApplicationExitInfo.REASON_CRASH_NATIVE: return "NATIVE_CRASH";
            case ApplicationExitInfo.REASON_LOW_MEMORY: return "LOW_MEMORY (killed by Android)";
            case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE: return "INITIALIZATION_FAILURE";
            case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE: return "EXCESSIVE_RESOURCE_USAGE";
            case ApplicationExitInfo.REASON_USER_REQUESTED: return "USER_REQUESTED (force stop)";
            case ApplicationExitInfo.REASON_USER_STOPPED: return "USER_STOPPED";
            case ApplicationExitInfo.REASON_PERMISSION_CHANGE: return "PERMISSION_CHANGE";
            case ApplicationExitInfo.REASON_SIGNALED: return "SIGNALED";
            case ApplicationExitInfo.REASON_DEPENDENCY_DIED: return "DEPENDENCY_DIED";
            case ApplicationExitInfo.REASON_EXIT_SELF: return "EXIT_SELF";
            default: return "OTHER(" + reason + ")";
        }
    }

    private static synchronized void append(String text) {
        File file = new File(app.getFilesDir(), "diagnostics.log");
        if (file.length() > MAX_BYTES) {
            File old = new File(app.getFilesDir(), "diagnostics.old");
            if (old.exists() && !old.delete()) Log.w(TAG, "Old diagnostics not removed");
            if (!file.renameTo(old)) Log.w(TAG, "Diagnostics not rotated");
        }
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        try (FileWriter out = new FileWriter(file, true)) {
            out.write("[" + stamp + "] " + text + "\n");
        } catch (IOException e) {
            Log.e(TAG, "Could not write diagnostics", e);
        }
    }
}