package com.callertune.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;

import java.io.File;
import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Checks for a newer CallerTune, downloads it, verifies it and hands it to Android's installer. */
public class UpdateActivity extends BaseActivity {
    private static volatile boolean busy;
    private static final AtomicBoolean CANCEL = new AtomicBoolean();

    private UpdateStore store;
    private UpdateInfo info;
    private int installed;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_update);
        store = new UpdateStore(this);
        installed = UpdateInfo.installedCode(this);
        ((EditText) findViewById(R.id.manifestUrl)).setText(store.manifestUrl());
        findViewById(R.id.checkNow).setOnClickListener(v -> check());
        findViewById(R.id.installNow).setOnClickListener(v -> startInstall());
        findViewById(R.id.cancelDownload).setOnClickListener(v -> CANCEL.set(true));
        findViewById(R.id.releaseInfo).setOnClickListener(v -> {
            if (info != null && info.hasReleasePage()) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)));
            }
        });
        findViewById(R.id.saveUrl).setOnClickListener(v -> saveUrl());
        info = store.cached();
    }

    @Override
    protected void onResume() {
        super.onResume();
        installed = UpdateInfo.installedCode(this);
        render();
    }

    private void saveUrl() {
        String url = ((EditText) findViewById(R.id.manifestUrl)).getText().toString().trim();
        if (!url.isEmpty() && !url.startsWith("https://")) {
            toast("The address must start with https://");
            return;
        }
        store.setUrl(url);
        toast(url.isEmpty() ? "Address cleared." : "Address saved.");
    }

    private void check() {
        if (busy) return;
        saveUrlQuiet();
        setText(R.id.updateStatus, "Checking…");
        UpdateChecker.check(this, (found, error) -> {
            if (isDestroyed()) return;
            if (error != null) {
                store.setStatus("");
                setText(R.id.updateStatus, error);
                return;
            }
            info = found;
            // A manual check shows an update again, even one put off with Later.
            store.setLater(0);
            store.log("Checked: latest is " + found.versionName + ".");
            render();
        });
    }

    private void saveUrlQuiet() {
        String url = ((EditText) findViewById(R.id.manifestUrl)).getText().toString().trim();
        if (url.isEmpty() || url.startsWith("https://")) store.setUrl(url);
    }

    private void render() {
        setText(R.id.versions, "Installed version: " + UpdateInfo.installedName(this) + " (" + installed + ")");
        long last = store.lastChecked();
        setText(R.id.lastChecked, last == 0 ? "Never checked."
                : "Last checked: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(last)));
        List<String> history = store.history();
        setText(R.id.updateHistory, history.isEmpty() ? "Nothing yet." : String.join("\n", history));

        boolean newer = info != null && info.isNewerThan(installed);
        boolean critical = info != null && info.isCriticalFor(installed);
        String status;
        if (!store.status().isEmpty()) status = store.status();
        else if (info == null) status = "Tap Check for updates.";
        else if (!newer) status = "You have the latest version.";
        else status = (critical ? "Important update: " : "Update available: ") + info.versionName;
        if (!busy) setText(R.id.updateStatus, status);

        StringBuilder notes = new StringBuilder();
        if (newer) {
            if (!info.title.isEmpty()) notes.append(info.title).append("\n\n");
            if (!info.notes.isEmpty()) notes.append("What's new\n").append(info.notesText());
            if (!info.canDownload()) {
                notes.append("\n\nThis release cannot be installed from the app: it has no https download "
                        + "address or SHA-256 checksum.");
            }
        }
        setText(R.id.updateNotes, notes);
        findViewById(R.id.installNow).setVisibility(newer && info.canDownload() && !busy ? View.VISIBLE : View.GONE);
        findViewById(R.id.releaseInfo).setVisibility(newer && info.hasReleasePage() ? View.VISIBLE : View.GONE);
        findViewById(R.id.cancelDownload).setVisibility(busy ? View.VISIBLE : View.GONE);
        findViewById(R.id.updateBar).setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    private void startInstall() {
        if (busy || info == null) return;
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this).setTitle("Allow installing updates")
                    .setMessage("Android needs your permission before CallerTune can hand it an update. "
                            + "Allow it on the next screen, come back, and tap Download again. "
                            + "You will still confirm every install.")
                    .setPositiveButton("Open settings", (d, w) -> startActivity(
                            new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + getPackageName()))))
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        UpdateInfo target = info;
        busy = true;
        CANCEL.set(false);
        store.setStatus("");
        ProgressBar bar = findViewById(R.id.updateBar);
        bar.setProgress(0);
        render();
        setText(R.id.updateStatus, "Downloading…");
        new Thread(() -> {
            String problem = null;
            try {
                File apk = UpdateInstaller.download(getApplicationContext(), target, (done, total) -> {
                    int percent = total > 0 ? (int) (done * 100 / total) : 0;
                    runOnUiThread(() -> {
                        bar.setProgress(percent);
                        setText(R.id.updateStatus, "Downloading… " + percent + "%");
                    });
                }, CANCEL);
                runOnUiThread(() -> setText(R.id.updateStatus, "Checked. Waiting for Android to confirm…"));
                store.setPendingTo(target.versionCode);
                UpdateInstaller.install(getApplicationContext(), apk);
                store.log("Download of " + target.versionName + " verified. Android asked for confirmation.");
            } catch (IOException e) {
                problem = e.getMessage();
                store.setPendingTo(0);
                store.log("Update failed: " + problem);
            } catch (RuntimeException e) {
                Diagnostics.problem("Update download or install", e);
                problem = "The update could not be installed because of an unexpected error.";
                store.setPendingTo(0);
                store.log("Update failed: unexpected error");
            }
            String error = problem;
            runOnUiThread(() -> {
                busy = false;
                if (isDestroyed()) return;
                render();
                if (error != null) setText(R.id.updateStatus, error);
                else setText(R.id.updateStatus, "Confirm the install on the Android screen. Nothing is "
                        + "installed until you do.");
            });
        }).start();
    }
}