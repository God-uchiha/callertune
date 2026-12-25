package com.callertune.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.telephony.TelephonyManager;

/** Decides when to tell the person about an update, and shows the dialog. */
public final class UpdatePrompt {
    private static boolean showing;

    private UpdatePrompt() {
    }

    /** Called when Home opens. Quiet unless there is something worth saying. */
    public static void maybeShow(Activity activity) {
        UpdateStore store = new UpdateStore(activity);
        if (store.manifestUrl().isEmpty() || showing) return;
        if (store.autoCheckDue(System.currentTimeMillis())) {
            UpdateChecker.check(activity, (info, error) -> {
                if (info != null) decide(activity, info);
            });
        } else {
            UpdateInfo cached = store.cached();
            if (cached != null) decide(activity, cached);
        }
    }

    private static boolean onCall(Activity activity) {
        try {
            TelephonyManager phone = (TelephonyManager) activity.getSystemService(Activity.TELEPHONY_SERVICE);
            return phone != null && phone.getCallState() != TelephonyManager.CALL_STATE_IDLE;
        } catch (SecurityException e) {
            return false;
        }
    }

    private static void decide(Activity activity, UpdateInfo info) {
        int installed = UpdateInfo.installedCode(activity);
        UpdateStore store = new UpdateStore(activity);
        if (!info.isNewerThan(installed) || showing || activity.isFinishing() || activity.isDestroyed()) return;
        boolean critical = info.isCriticalFor(installed);
        if (!critical && store.laterCode() == info.versionCode) return;
        // Never put a dialog over a phone call.
        if (onCall(activity)) return;
        show(activity, info, critical);
    }

    private static void show(Activity activity, UpdateInfo info, boolean critical) {
        UpdateStore store = new UpdateStore(activity);
        StringBuilder text = new StringBuilder();
        if (critical) text.append("CRITICAL UPDATE\n\n");
        text.append("Installed: ").append(UpdateInfo.installedName(activity)).append("\n")
                .append("Latest: ").append(info.versionName).append("\n");
        if (!info.title.isEmpty()) text.append("\n").append(info.title).append("\n");
        if (!info.notes.isEmpty()) text.append("\nWhat's new\n").append(info.notesText()).append("\n");
        if (info.sizeBytes > 0) text.append("\nDownload size: ").append(info.sizeBytes / 1024 / 1024).append(" MB\n");
        AlertDialog.Builder dialog = new AlertDialog.Builder(activity)
                .setTitle(critical ? "Important update available" : "New update available")
                .setMessage(text.toString().trim())
                .setCancelable(!critical)
                .setPositiveButton("Update", (d, w) -> {
                    showing = false;
                    activity.startActivity(new Intent(activity, UpdateActivity.class));
                })
                .setNegativeButton(critical ? "Not now" : "Later", (d, w) -> {
                    showing = false;
                    // A critical update asks again next time; an optional one stays quiet.
                    if (!critical) store.setLater(info.versionCode);
                });
        if (info.hasReleasePage()) {
            dialog.setNeutralButton("Release info", (d, w) -> {
                showing = false;
                activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)));
            });
        }
        showing = true;
        android.app.AlertDialog shown = dialog.show();
        shown.setOnDismissListener(d -> showing = false);
    }
}