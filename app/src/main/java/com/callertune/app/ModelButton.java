package com.callertune.app;

import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.util.AttributeSet;
import android.widget.Button;
import android.widget.Toast;

/** Downloads the AI model, shows progress, and deletes it. */
public class ModelButton extends Button {
    private final DownloadManager downloads;
    private final SharedPreferences saved;
    private final Runnable tick = this::refresh;

    public ModelButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        LocalAi.use(context);
        downloads = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        saved = context.getSharedPreferences("model", Context.MODE_PRIVATE);
        setOnClickListener(v -> tapped());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private long id() {
        return saved.getLong("download", -1);
    }

    private void refresh() {
        removeCallbacks(tick);
        if (id() == -1) {
            setText(LocalAi.installed(getContext()) ? "AI model ready (tap to delete)"
                    : "Download AI model (about 345 MB)");
            return;
        }
        try (Cursor c = downloads.query(new DownloadManager.Query().setFilterById(id()))) {
            if (c == null || !c.moveToFirst()) {
                stopped("Download cancelled.");
                return;
            }
            int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                saved.edit().remove("download").apply();
                refresh();
            } else if (status == DownloadManager.STATUS_FAILED) {
                int reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
                downloads.remove(id());
                stopped("Download failed (error " + reason + ").");
            } else {
                setText(status == DownloadManager.STATUS_PAUSED ? "Download waiting for network (tap to cancel)"
                        : "Downloading " + (total > 0 ? done * 100 / total : 0) + "% (tap to cancel)");
                postDelayed(tick, 1000);
            }
        }
    }

    private void stopped(String message) {
        saved.edit().remove("download").apply();
        LocalAi.model(getContext()).delete();
        Toast.makeText(getContext(), message, Toast.LENGTH_LONG).show();
        refresh();
    }

    private void tapped() {
        boolean busy = id() != -1;
        boolean have = !busy && LocalAi.installed(getContext());
        new AlertDialog.Builder(getContext())
                .setTitle(busy ? "Cancel the download?" : have ? "Delete the AI model?" : "Download the AI model?")
                .setMessage(busy || have ? null : "About 345 MB from Hugging Face. Use Wi-Fi if you can. "
                        + "Running it can use around 2 GB of memory.")
                .setPositiveButton("Yes", (d, w) -> {
                    if (busy) {
                        downloads.remove(id());
                        stopped("Download cancelled.");
                    } else if (have) {
                        LocalAi.unload();
                        LocalAi.model(getContext()).delete();
                        refresh();
                    } else {
                        start();
                    }
                })
                .setNegativeButton("No", null).show();
    }

    private void start() {
        LocalAi.model(getContext()).delete();
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(LocalAi.URL))
                    .setTitle("CallerTune AI model")
                    .setDestinationInExternalFilesDir(getContext(), null, LocalAi.FILE);
            saved.edit().putLong("download", downloads.enqueue(request)).apply();
        } catch (RuntimeException e) {
            Toast.makeText(getContext(), "Could not start: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        refresh();
    }
}