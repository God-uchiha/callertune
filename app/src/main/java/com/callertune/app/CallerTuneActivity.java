package com.callertune.app;

import android.content.Intent;
import android.os.Bundle;

/** The CallerTune tab: everything about ringtones, caller tunes and the assistants. */
public class CallerTuneActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_callertune);
        findViewById(R.id.hubGive).setOnClickListener(v ->
                open(new Intent(this, ContactsActivity.class).putExtra(ContactsActivity.EXTRA_QUICK, true)));
        findViewById(R.id.hubPeople).setOnClickListener(v -> open(ContactsActivity.class));
        findViewById(R.id.hubLibrary).setOnClickListener(v -> open(AudioLibraryActivity.class));
        findViewById(R.id.hubDefault).setOnClickListener(v -> open(DefaultRingtoneActivity.class));
        findViewById(R.id.hubShared).setOnClickListener(v -> open(SharedActivity.class));
        findViewById(R.id.hubSettings).setOnClickListener(v -> open(SettingsActivity.class));
    }

    @Override
    protected void onResume() {
        super.onResume();
        int people = prefs.getAssignments().size();
        AudioTrack own = prefs.getDefaultTrack();
        setText(R.id.hubSummary, people + (people == 1 ? " person has" : " people have")
                + " their own sound.\nEveryone else: " + (own == null ? "the phone's ringtone" : own.name));
    }
}