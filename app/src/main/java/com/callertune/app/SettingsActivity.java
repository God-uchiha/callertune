package com.callertune.app;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.CheckBox;

public class SettingsActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);
        findViewById(R.id.defaultRingtone).setOnClickListener(v -> open(DefaultRingtoneActivity.class));
        findViewById(R.id.library).setOnClickListener(v -> open(AudioLibraryActivity.class));
        findViewById(R.id.permissions).setOnClickListener(v -> PermissionManager.openAppSettings(this));
        findViewById(R.id.about).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("About CallerTune")
                .setMessage("CallerTune saves a ringtone into each contact using Android's own contact "
                        + "settings. It does not listen to or intercept calls.\n\nSome phone makers, "
                        + "dialer apps or dual-SIM settings ignore per-contact ringtones. Calls inside "
                        + "apps such as WhatsApp do not use them.")
                .setPositiveButton("OK", null)
                .setNeutralButton("Check for updates", (d, w) -> open(UpdateActivity.class)).show());
        CheckBox black = findViewById(R.id.pureBlack);
        black.setChecked(prefs.isPureBlack());
        black.setOnCheckedChangeListener((b, checked) -> {
            prefs.setPureBlack(checked);
            recreate();
        });
        findViewById(R.id.restore).setOnClickListener(v -> confirmRestore());
        findViewById(R.id.eraseAll).setOnClickListener(v -> confirmErase());
        findViewById(R.id.phoneApp).setOnClickListener(v -> phoneApp());
        try {
            setText(R.id.version, "Version " + getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            setText(R.id.version, "Version unknown");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        showPhoneApp();
    }

    private void showPhoneApp() {
        ((Button) findViewById(R.id.phoneApp)).setText(DefaultPhoneApp.isDefault(this)
                ? "CallerTune is your phone app (tap to change)" : "Make CallerTune my phone app");
    }

    private void phoneApp() {
        if (DefaultPhoneApp.isDefault(this)) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
            } catch (ActivityNotFoundException e) {
                toast("Open Android Settings, then Apps, then Default apps, then Phone app.");
            }
            return;
        }
        if (!DefaultPhoneApp.available(this)) {
            toast("This phone does not let apps become the phone app.");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Make CallerTune your phone app?")
                .setMessage("CallerTune will then show every incoming and outgoing call. Android asks you "
                        + "to confirm on the next screen, and nothing changes unless you say yes there.\n\n"
                        + "To switch back: Android Settings, Apps, Default apps, Phone app.\n\n"
                        + "Emergency calls always go through Android. Try it when you are not waiting for "
                        + "an important call, and test it with a call from another phone first.")
                .setPositiveButton("Continue", (d, w) -> askRole())
                .setNegativeButton("Not now", null).show();
    }

    private void askRole() {
        try {
            startActivityForResult(DefaultPhoneApp.requestIntent(this), DefaultPhoneApp.REQUEST);
        } catch (ActivityNotFoundException | IllegalStateException e) {
            android.util.Log.w("CallerTune", "Phone app request could not open", e);
            toast("Android could not open the phone app question on this phone.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != DefaultPhoneApp.REQUEST) return;
        // Trust Android's answer, not the button that was pressed.
        if (DefaultPhoneApp.isDefault(this)) {
            toast("CallerTune is now your phone app.");
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 82);
            }
        } else {
            toast("The phone app was not changed.");
        }
        showPhoneApp();
    }

    private void confirmRestore() {
        new AlertDialog.Builder(this)
                .setTitle("Restore all settings?")
                .setMessage("Contacts changed by CallerTune get their earlier ringtone back and app "
                        + "preferences are reset. Imported audio is kept.")
                .setPositiveButton("Restore", (d, w) -> restoreAll())
                .setNegativeButton("Cancel", null).show();
    }

    private void restoreAll() {
        if (!prefs.getAssignments().isEmpty()
                && (!PermissionManager.canRead(this) || !PermissionManager.canWrite(this))) {
            toast("Allow Contacts permission first.");
            PermissionManager.openAppSettings(this);
            return;
        }
        runAsync(() -> {
            ContactRingtoneManager manager = new ContactRingtoneManager(this);
            int failed = 0;
            for (Assignment a : prefs.getAssignments()) {
                Contact c = new Contact();
                c.id = a.contactId;
                c.lookupKey = a.lookupKey;
                // A deleted contact is dropped from the list and needs no restore.
                if (manager.restore(c) != null && prefs.getAssignment(a.lookupKey) != null) failed++;
            }
            prefs.resetPreferences();
            return failed;
        }, failed -> {
            toast(failed == 0 ? "Settings restored." : failed + " contact(s) could not be restored.");
            recreate();
        });
    }

    private void confirmErase() {
        new AlertDialog.Builder(this)
                .setTitle("Erase all CallerTune data?")
                .setMessage("This removes your saved lists, settings, SIP and voice keys, the downloaded "
                        + "AI model and CallerTune's access to your audio files. It cannot be undone, and "
                        + "the app will close.\n\nRingtones already saved inside your contacts are not "
                        + "changed. Use Restore settings first if you want those put back.")
                .setPositiveButton("Erase everything", (d, w) -> eraseAll())
                .setNegativeButton("Cancel", null).show();
    }

    private void eraseAll() {
        runAsync(() -> DataEraser.eraseAll(this), result -> {
            if (result.remaining == 0) {
                toast("All CallerTune data was erased. The app will close.");
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    finishAffinity();
                    android.os.Process.killProcess(android.os.Process.myPid());
                }, 1500);
            } else {
                toast(result.remaining + " item(s) could not be erased. Clear them in Android's app settings: "
                        + "Storage, then Clear data.");
            }
        });
    }
}