package com.callertune.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;

public class PermissionManager {
    public static final int REQUEST_READ = 11;
    public static final int REQUEST_WRITE = 12;
    public static final int REQUEST_STORAGE = 13;

    public static boolean has(Context context, String permission) {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean canRead(Context context) {
        return has(context, Manifest.permission.READ_CONTACTS);
    }

    public static boolean canWrite(Context context) {
        return has(context, Manifest.permission.WRITE_CONTACTS);
    }

    public static void requestRead(Activity activity) {
        activity.requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQUEST_READ);
    }

    public static void requestWrite(Activity activity) {
        activity.requestPermissions(new String[]{Manifest.permission.WRITE_CONTACTS}, REQUEST_WRITE);
    }

    public static void openAppSettings(Activity activity) {
        activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", activity.getPackageName(), null)));
    }

    /** Shown after a denial, including "don't ask again". */
    public static void explainDenied(Activity activity, String why) {
        new AlertDialog.Builder(activity)
                .setTitle("Permission needed")
                .setMessage(why)
                .setPositiveButton("Open settings", (d, w) -> openAppSettings(activity))
                .setNegativeButton("Not now", null)
                .show();
    }
}