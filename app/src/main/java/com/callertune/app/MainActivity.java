package com.callertune.app;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** Home dashboard. */
public class MainActivity extends BaseActivity {
    private static class Summary {
        int total;
        int custom;
        String system;
        final List<Contact> recent = new ArrayList<>();
        final List<String> recentTones = new ArrayList<>();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        findViewById(R.id.quickAssign).setOnClickListener(v ->
                open(new Intent(this, ContactsActivity.class).putExtra(ContactsActivity.EXTRA_QUICK, true)));
        findViewById(R.id.manageContacts).setOnClickListener(v -> open(ContactsActivity.class));
        findViewById(R.id.audioLibrary).setOnClickListener(v -> open(AudioLibraryActivity.class));
        findViewById(R.id.defaultCard).setOnClickListener(v -> open(DefaultRingtoneActivity.class));
        findViewById(R.id.settings).setOnClickListener(v -> open(SettingsActivity.class));
        findViewById(R.id.sharedLink).setOnClickListener(v -> open(SharedActivity.class));
        findViewById(R.id.grant).setOnClickListener(v -> PermissionManager.requestRead(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        AudioTrack own = prefs.getDefaultTrack();
        setText(R.id.appDefault, "CallerTune choice: " + (own == null ? "not set" : own.name));
        boolean allowed = PermissionManager.canRead(this);
        findViewById(R.id.grant).setVisibility(allowed ? View.GONE : View.VISIBLE);
        if (!allowed) {
            setText(R.id.totalCount, "–");
            setText(R.id.customCount, "–");
            ((LinearLayout) findViewById(R.id.recent)).removeAllViews();
        }
        runAsync(() -> load(allowed), this::show);
    }

    private Summary load(boolean allowed) {
        Summary summary = new Summary();
        Uri uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE);
        summary.system = "None";
        if (uri != null) {
            try {
                Ringtone tone = RingtoneManager.getRingtone(this, uri);
                summary.system = tone == null ? "Unknown" : tone.getTitle(this);
            } catch (SecurityException e) {
                summary.system = "Set (name not readable)";
            }
        }
        if (!allowed) return summary;
        ContactManager manager = new ContactManager(this);
        List<Contact> all = manager.loadAll();
        summary.total = all.size();
        for (Contact c : all) {
            if (c.ringtone != null) summary.custom++;
        }
        for (Assignment a : prefs.getAssignments()) {
            if (summary.recent.size() == 5) break;
            Contact c = manager.find(a.lookupKey, a.contactId);
            if (c == null) continue;
            summary.recent.add(c);
            summary.recentTones.add(a.audioUri.equals(c.ringtone) ? a.audioName : "Changed outside CallerTune");
        }
        return summary;
    }

    private void show(Summary summary) {
        setText(R.id.systemDefault, "Phone ringtone: " + summary.system);
        if (!PermissionManager.canRead(this)) return;
        setText(R.id.totalCount, String.valueOf(summary.total));
        setText(R.id.customCount, String.valueOf(summary.custom));
        LinearLayout recent = findViewById(R.id.recent);
        recent.removeAllViews();
        findViewById(R.id.noRecent).setVisibility(summary.recent.isEmpty() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < summary.recent.size(); i++) {
            Contact c = summary.recent.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_contact, recent, false);
            ContactRow.bind(row, c, summary.recentTones.get(i));
            row.setOnClickListener(v -> open(ContactDetailsActivity.intent(this, c, false)));
            recent.addView(row);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (results.length == 0) return;
        if (results[0] == PackageManager.PERMISSION_GRANTED) onResume();
        else PermissionManager.explainDenied(this,
                "CallerTune needs to read contacts so you can give them ringtones.");
    }
}