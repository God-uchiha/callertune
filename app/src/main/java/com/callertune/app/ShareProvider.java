package com.callertune.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Lends one file from the share folder, read only, to the app the person picks. */
public class ShareProvider extends ContentProvider {
    public static Uri uri(File file) {
        return new Uri.Builder().scheme("content").authority("com.callertune.app.share")
                .appendPath(file.getName()).build();
    }

    private File find(Uri uri) throws FileNotFoundException {
        File folder = SharePackage.folder(getContext());
        String name = uri.getLastPathSegment();
        try {
            File file = name == null ? null : new File(folder, name).getCanonicalFile();
            if (file != null && file.isFile() && folder.getCanonicalFile().equals(file.getParentFile())) {
                return file;
            }
        } catch (IOException e) {
            android.util.Log.w("CallerTune", "Bad share path " + uri, e);
        }
        throw new FileNotFoundException("No such shared file");
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Read only");
        return ParcelFileDescriptor.open(find(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        String[] columns = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(columns);
        try {
            File file = find(uri);
            Object[] row = new Object[columns.length];
            for (int i = 0; i < columns.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) row[i] = file.getName();
                else if (OpenableColumns.SIZE.equals(columns[i])) row[i] = file.length();
            }
            cursor.addRow(row);
        } catch (FileNotFoundException e) {
            android.util.Log.w("CallerTune", "Query for a missing file", e);
        }
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        String name = String.valueOf(uri.getLastPathSegment());
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.US);
        String type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
        return type != null ? type : "application/octet-stream";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read only");
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException("Read only");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException("Read only");
    }
}