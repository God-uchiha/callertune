package com.callertune.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Opens the system file picker and copies the chosen audio into Ringtones/CallerTune.
 * The phone's ringer can read that copy; it usually cannot read a private picker URI.
 */
public class AudioPickerManager {
    public static final int REQUEST_PICK = 41;

    public static void openPicker(Activity activity) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "application/ogg"});
        try {
            activity.startActivityForResult(intent, REQUEST_PICK);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, "No file picker is available on this phone.", Toast.LENGTH_LONG).show();
        }
    }

    public static boolean isReadable(Context context, Uri uri) {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            return in != null && in.read() != -1;
        } catch (IOException | RuntimeException e) {
            android.util.Log.w("CallerTune", "Cannot read " + uri, e);
            return false;
        }
    }

    /** Call off the main thread. */
    public static AudioTrack importAudio(Context context, Uri source) throws IOException {
        String name = "ringtone.mp3";
        try (Cursor c = context.getContentResolver().query(source,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) name = c.getString(0);
        }
        name = name.replaceAll("[\\\\/:*?\"<>|]", "_");

        long duration;
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, source);
            String value = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (value == null) throw new IOException("This is not a supported audio file.");
            duration = Long.parseLong(value);
        } catch (RuntimeException e) {
            throw new IOException("This audio format is not supported or the file is damaged.", e);
        } finally {
            try {
                retriever.release();
            } catch (Exception e) {
                android.util.Log.w("CallerTune", "Retriever release failed", e);
            }
        }

        String mime = context.getContentResolver().getType(source);
        if (mime == null || !mime.startsWith("audio/")) {
            int dot = name.lastIndexOf('.');
            String guess = dot < 0 ? null : MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(name.substring(dot + 1).toLowerCase(java.util.Locale.US));
            mime = guess != null && guess.startsWith("audio/") ? guess
                    : name.toLowerCase(java.util.Locale.US).endsWith(".ogg") ? "audio/ogg" : "audio/mpeg";
        }

        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.TITLE, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        values.put(MediaStore.Audio.Media.IS_RINGTONE, 1);

        File file = null;
        if (Build.VERSION.SDK_INT >= 29) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES + "/CallerTune");
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        } else {
            File folder = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_RINGTONES), "CallerTune");
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("Could not create the Ringtones/CallerTune folder.");
            }
            file = new File(folder, System.currentTimeMillis() + "_" + name);
            try (OutputStream out = new FileOutputStream(file)) {
                copy(context, source, out);
            }
            values.put(MediaStore.MediaColumns.DATA, file.getAbsolutePath());
        }

        Uri target = null;
        boolean done = false;
        try {
            target = context.getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);
            if (target == null) throw new IOException("Android refused to save the ringtone file.");
            if (Build.VERSION.SDK_INT >= 29) {
                try (OutputStream out = context.getContentResolver().openOutputStream(target)) {
                    if (out == null) throw new IOException("Could not write the ringtone file.");
                    copy(context, source, out);
                }
                ContentValues ready = new ContentValues();
                ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
                context.getContentResolver().update(target, ready, null, null);
            }
            done = true;
            return new AudioTrack(target, name, duration);
        } catch (RuntimeException e) {
            throw new IOException("Could not save the ringtone: " + e.getMessage(), e);
        } finally {
            if (!done) {
                if (target != null) context.getContentResolver().delete(target, null, null);
                if (file != null && file.exists() && !file.delete()) {
                    android.util.Log.w("CallerTune", "Left over file: " + file);
                }
            }
        }
    }

    private static void copy(Context context, Uri source, OutputStream out) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(source)) {
            if (in == null) throw new IOException("Could not open the selected file.");
            byte[] buffer = new byte[16384];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
        }
    }
}