package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;

public class ContactDetailsActivity extends BaseActivity {
    private static final int REQUEST_TRACK = 51;

    private static class State {
        Contact contact;
        AudioTrack track;
        String toneName;
        String status;
        boolean canRestore;
    }

    private String lookupKey;
    private long contactId;
    private State current;
    private PlayerBar player;
    private AudioTrack pending;
    private boolean openPicker;

    public static Intent intent(Context context, Contact contact, boolean quick) {
        return new Intent(context, ContactDetailsActivity.class)
                .putExtra("key", contact.lookupKey).putExtra("id", contact.id).putExtra("quick", quick);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_contact_details);
        lookupKey = getIntent().getStringExtra("key");
        contactId = getIntent().getLongExtra("id", -1);
        openPicker = state == null && getIntent().getBooleanExtra("quick", false);
        if (state != null && state.getString("pendingUri") != null) {
            pending = new AudioTrack(Uri.parse(state.getString("pendingUri")), state.getString("pendingName"), 0);
        }
        player = new PlayerBar(this);
        findViewById(R.id.change).setOnClickListener(v -> pickTrack());
        findViewById(R.id.preview).setOnClickListener(v -> {
            if (current != null && current.track != null) player.play(current.track);
        });
        findViewById(R.id.remove).setOnClickListener(v -> confirmRestore());
        if (lookupKey == null) {
            toast("Invalid contact.");
            finish();
        } else if (openPicker) {
            openPicker = false;
            pickTrack();
        }
    }

    private void pickTrack() {
        player.stop();
        startActivityForResult(new Intent(this, AudioLibraryActivity.class)
                .putExtra(AudioLibraryActivity.EXTRA_PICK, true), REQUEST_TRACK);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onStop() {
        player.stop();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (pending != null) {
            out.putString("pendingUri", pending.uri.toString());
            out.putString("pendingName", pending.name);
        }
    }

    private void refresh() {
        if (!PermissionManager.canRead(this)) {
            toast("Contacts permission is required.");
            finish();
            return;
        }
        runAsync(this::load, this::show);
    }

    private State load() {
        State state = new State();
        state.contact = new ContactManager(this).find(lookupKey, contactId);
        if (state.contact == null) return state;
        String tone = state.contact.ringtone;
        Assignment saved = prefs.getAssignment(state.contact.lookupKey);
        state.canRestore = tone != null || saved != null;
        if (tone == null) {
            state.toneName = "Default ringtone";
            state.status = saved == null ? "No custom ringtone assigned."
                    : "The assignment was removed outside CallerTune. Assign it again.";
            return state;
        }
        state.toneName = "Custom ringtone";
        for (AudioTrack t : prefs.getTracks()) {
            if (t.uri.toString().equals(tone)) state.toneName = t.name;
        }
        Uri uri = Uri.parse(tone);
        if (!AudioPickerManager.isReadable(this, uri)) {
            state.status = "The assigned file is missing or cannot be read. Choose another one.";
            return state;
        }
        state.track = new AudioTrack(uri, state.toneName, 0);
        state.status = saved != null && TextUtils.equals(saved.audioUri, tone)
                ? "Verified: saved in this contact."
                : "This ringtone was set outside CallerTune.";
        return state;
    }

    private void show(State state) {
        if (state.contact == null) {
            prefs.removeAssignment(lookupKey);
            toast("This contact was deleted.");
            finish();
            return;
        }
        current = state;
        Contact c = state.contact;
        lookupKey = c.lookupKey;
        contactId = c.id;
        setText(R.id.name, c.name);
        setText(R.id.number, c.numbers.isEmpty() ? "No phone number. A ringtone only plays for calls "
                + "from a saved number." : TextUtils.join("\n", c.numbers));
        setText(R.id.tone, state.toneName);
        setText(R.id.status, state.status);
        ContactRow.avatar(findViewById(R.id.photo), findViewById(R.id.initial), c);
        findViewById(R.id.preview).setEnabled(state.track != null);
        findViewById(R.id.remove).setVisibility(state.canRestore ? View.VISIBLE : View.GONE);
        if (pending != null && PermissionManager.canWrite(this)) confirmAssign();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != REQUEST_TRACK || result != RESULT_OK || data == null || data.getData() == null) return;
        pending = new AudioTrack(data.getData(), data.getStringExtra(AudioLibraryActivity.EXTRA_NAME), 0);
        if (!PermissionManager.canWrite(this)) PermissionManager.requestWrite(this);
        // Otherwise onResume loads the contact and then asks for confirmation.
    }

    private void confirmAssign() {
        AudioTrack track = pending;
        pending = null;
        Contact contact = current.contact;
        new AlertDialog.Builder(this)
                .setTitle("Assign ringtone?")
                .setMessage("Use \"" + track.name + "\" for " + contact.name + "? It applies to all of "
                        + "this contact's numbers.")
                .setPositiveButton("Assign", (d, w) -> apply(
                        () -> new ContactRingtoneManager(this).assign(contact, track),
                        "Ringtone assigned and verified."))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmRestore() {
        if (current == null) return;
        if (!PermissionManager.canWrite(this)) {
            PermissionManager.requestWrite(this);
            return;
        }
        player.stop();
        new AlertDialog.Builder(this)
                .setTitle("Remove custom ringtone?")
                .setMessage("The contact goes back to what it had before CallerTune, or the phone default.")
                .setPositiveButton("Remove", (d, w) -> apply(
                        () -> new ContactRingtoneManager(this).restore(current.contact),
                        "Ringtone restored."))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void apply(java.util.concurrent.Callable<String> work, String success) {
        // assign/restore return null on success, otherwise the error message
        runAsync(work, error -> {
            if (error == null) toast(success);
            else new AlertDialog.Builder(this).setTitle("Not saved").setMessage(error)
                    .setPositiveButton("OK", null).show();
            refresh();
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (results.length == 0) return;
        if (results[0] == PackageManager.PERMISSION_GRANTED) {
            refresh();
        } else {
            pending = null;
            PermissionManager.explainDenied(this, "Saving a ringtone to a contact needs permission to edit contacts.");
        }
    }
}