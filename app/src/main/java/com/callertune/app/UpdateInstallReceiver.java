package com.callertune.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/** Receives Android's answer about an install and shows its confirmation screen when needed. */
public class UpdateInstallReceiver extends BroadcastReceiver {
    @SuppressWarnings("deprecation")
    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String note = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        UpdateStore store = new UpdateStore(context);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(confirm);
            }
            return;
        }
        if (status == PackageInstaller.STATUS_SUCCESS) {
            store.log("Android installed the update.");
            return;
        }
        String reason;
        if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            reason = "The install was cancelled.";
        } else if (status == PackageInstaller.STATUS_FAILURE_CONFLICT) {
            reason = "Android says this file conflicts with the installed app. It must be signed with "
                    + "the same key as the app you have now.";
        } else if (status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) {
            reason = "This phone cannot run that version.";
        } else if (status == PackageInstaller.STATUS_FAILURE_STORAGE) {
            reason = "There is not enough storage to install it.";
        } else {
            reason = "The install failed" + (note == null ? "." : ": " + note);
        }
        store.setPendingTo(0);
        store.setStatus(reason);
        store.log(reason);
    }
}