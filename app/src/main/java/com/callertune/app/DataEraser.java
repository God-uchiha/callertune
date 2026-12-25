package com.callertune.app;

import android.content.ContentResolver;
import android.content.Context;
import android.content.UriPermission;

import java.io.File;
import java.security.KeyStore;
import java.util.List;

/**
 * Erases everything CallerTune stores on this phone: settings, saved lists, SIP and voice keys,
 * the downloaded AI model, cached files and the access it kept to your audio files.
 * It never changes ringtones already saved inside your contacts (use Restore settings for that).
 */
public final class DataEraser {
    private DataEraser() {
    }

    /** Result of an erase. {@code remaining} counts items that could not be removed. */
    public static final class Result {
        public int remaining;
        public int released;
    }

    /** Call off the main thread. */
    public static Result eraseAll(Context context) {
        Context app = context.getApplicationContext();
        Result result = new Result();

        ContentResolver resolver = app.getContentResolver();
        List<UriPermission> granted = resolver.getPersistedUriPermissions();
        for (UriPermission p : granted) {
            int flags = (p.isReadPermission() ? android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION : 0)
                    | (p.isWritePermission() ? android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION : 0);
            try {
                resolver.releasePersistableUriPermission(p.getUri(), flags);
                result.released++;
            } catch (SecurityException e) {
                android.util.Log.w("CallerTune", "Could not release access to a file", e);
            }
        }

        File prefsFolder = new File(app.getApplicationInfo().dataDir, "shared_prefs");
        File[] prefFiles = prefsFolder.listFiles();
        if (prefFiles != null) {
            for (File f : prefFiles) {
                String name = f.getName();
                if (name.endsWith(".xml")) {
                    app.getSharedPreferences(name.substring(0, name.length() - 4), Context.MODE_PRIVATE)
                            .edit().clear().commit();
                    app.deleteSharedPreferences(name.substring(0, name.length() - 4));
                }
            }
        }

        deleteContents(app.getFilesDir());
        deleteContents(app.getCacheDir());
        File external = app.getExternalFilesDir(null);
        if (external != null) deleteContents(external);

        for (String alias : new String[]{"callertune_voice", "callertune_sip"}) {
            try {
                KeyStore store = KeyStore.getInstance("AndroidKeyStore");
                store.load(null);
                if (store.containsAlias(alias)) store.deleteEntry(alias);
            } catch (java.security.GeneralSecurityException | java.io.IOException e) {
                android.util.Log.w("CallerTune", "Could not remove a saved key", e);
                result.remaining++;
            }
        }

        // Check the result instead of assuming it.
        result.remaining += count(app.getFilesDir()) + count(app.getCacheDir());
        if (external != null) result.remaining += count(external);
        File[] left = prefsFolder.listFiles();
        if (left != null) {
            for (File f : left) {
                if (f.getName().endsWith(".xml")) result.remaining++;
            }
        }
        for (String alias : new String[]{"callertune_voice", "callertune_sip"}) {
            try {
                KeyStore store = KeyStore.getInstance("AndroidKeyStore");
                store.load(null);
                if (store.containsAlias(alias)) result.remaining++;
            } catch (java.security.GeneralSecurityException | java.io.IOException e) {
                android.util.Log.w("CallerTune", "Could not check a saved key", e);
                result.remaining++;
            }
        }
        return result;
    }

    private static void deleteContents(File folder) {
        File[] children = folder == null ? null : folder.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) deleteContents(child);
            if (!child.delete()) {
                android.util.Log.w("CallerTune", "Could not delete " + child.getName());
            }
        }
    }

    private static int count(File folder) {
        File[] children = folder == null ? null : folder.listFiles();
        if (children == null) return 0;
        int n = 0;
        for (File child : children) {
            n += 1 + (child.isDirectory() ? count(child) : 0);
        }
        return n;
    }
}