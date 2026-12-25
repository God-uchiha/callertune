package com.callertune.app;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.Contacts;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Shared Ringtone. Nothing on the other phone changes unless its owner opens the invitation
 * and accepts it; the sound is then saved on their contact for you, and Android plays it.
 */
public class SharedActivity extends BaseActivity {
    private static final int PICK_PERSON = 81;
    private static final int PICK_SOUND = 82;
    private static final int PICK_FILE = 83;
    private static final int PICK_CALLER = 84;
    private static final int ASK_CONTACTS = 85;

    private SharedStore store;
    private PlayerBar player;
    private String draftPerson;
    private AudioTrack draftSound;
    private SharePackage incoming;

    private static class Row {
        JSONObject link;
        String detail;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_shared);
        store = new SharedStore(this);
        player = new PlayerBar(this);
        click(R.id.send, v -> pickContact(PICK_PERSON));
        click(R.id.openFile, v -> pickFile());
        click(R.id.draftListen, v -> {
            if (draftSound != null) player.play(draftSound);
        });
        click(R.id.draftShare, v -> createInvitation());
        click(R.id.draftCancel, v -> clearPanels());
        click(R.id.reviewListen, v -> {
            if (incoming != null) {
                player.play(new AudioTrack(Uri.fromFile(incoming.audio), incoming.audioName, 0));
            }
        });
        click(R.id.accept, v -> accept());
        click(R.id.reject, v -> reject());
        click(R.id.later, v -> clearPanels());

        if (state != null) {
            draftPerson = state.getString("person");
            if (state.getString("sound") != null) {
                draftSound = new AudioTrack(Uri.parse(state.getString("sound")), state.getString("soundName"), 0);
            }
            if (state.getString("inId") != null) {
                incoming = new SharePackage();
                incoming.id = state.getString("inId");
                incoming.from = state.getString("inFrom");
                incoming.audioName = state.getString("inAudio");
                incoming.audio = new File(state.getString("inPath"));
            }
            showPanels();
        } else {
            receive(getIntent());
        }
    }

    private void click(int id, View.OnClickListener action) {
        findViewById(id).setOnClickListener(action);
    }

    private void receive(Intent intent) {
        Uri uri = null;
        if (Intent.ACTION_VIEW.equals(intent.getAction())) uri = intent.getData();
        else if (Intent.ACTION_SEND.equals(intent.getAction())) uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if (uri != null && "content".equals(uri.getScheme())) read(uri);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("person", draftPerson);
        if (draftSound != null) {
            out.putString("sound", draftSound.uri.toString());
            out.putString("soundName", draftSound.name);
        }
        if (incoming != null) {
            out.putString("inId", incoming.id);
            out.putString("inFrom", incoming.from);
            out.putString("inAudio", incoming.audioName);
            out.putString("inPath", incoming.audio.getPath());
        }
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

    // ---- pickers ----

    private void pickContact(int request) {
        try {
            startActivityForResult(new Intent(Intent.ACTION_PICK, Contacts.CONTENT_URI), request);
        } catch (ActivityNotFoundException e) {
            toast("No contacts app is available.");
        }
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            startActivityForResult(intent, PICK_FILE);
        } catch (ActivityNotFoundException e) {
            toast("No file picker is available on this phone.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (request == PICK_PERSON) {
            draftPerson = nameOf(uri);
            startActivityForResult(new Intent(this, AudioLibraryActivity.class)
                    .putExtra(AudioLibraryActivity.EXTRA_PICK, true), PICK_SOUND);
        } else if (request == PICK_SOUND) {
            draftSound = new AudioTrack(uri, data.getStringExtra(AudioLibraryActivity.EXTRA_NAME), 0);
            incoming = null;
            showPanels();
        } else if (request == PICK_FILE) {
            read(uri);
        } else if (request == PICK_CALLER) {
            applyTo(uri);
        }
    }

    private String nameOf(Uri contact) {
        try (Cursor c = getContentResolver().query(contact,
                new String[]{Contacts.DISPLAY_NAME_PRIMARY}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        } catch (SecurityException e) {
            android.util.Log.w("CallerTune", "Cannot read the picked contact", e);
        }
        return "Contact";
    }

    // ---- sending ----

    private void showPanels() {
        boolean drafting = draftPerson != null && draftSound != null;
        findViewById(R.id.draft).setVisibility(drafting ? View.VISIBLE : View.GONE);
        if (drafting) setText(R.id.draftText, "For " + draftPerson + "\n" + draftSound.name);
        findViewById(R.id.review).setVisibility(incoming != null ? View.VISIBLE : View.GONE);
        if (incoming != null) {
            setText(R.id.reviewText, "A file saying it is from \"" + incoming.from + "\" suggests the sound "
                    + incoming.audioName + " for their calls to you. Accept only if you were expecting it.");
        }
    }

    private void clearPanels() {
        player.stop();
        draftPerson = null;
        draftSound = null;
        incoming = null;
        showPanels();
    }

    private void createInvitation() {
        String me = ((EditText) findViewById(R.id.myName)).getText().toString().trim();
        if (me.isEmpty()) {
            toast("Type your name so they know who is asking.");
            return;
        }
        String person = draftPerson;
        AudioTrack sound = draftSound;
        String id = UUID.randomUUID().toString();
        runAsync(() -> {
            File file = SharePackage.write(getApplicationContext(), SharePackage.REQUEST, id, me, sound, "");
            JSONObject link = SharedStore.link(id, false, person, sound.name, SharedStore.WAITING);
            SharedStore.put(link, "me", me);
            store.save(link);
            return file;
        }, file -> {
            clearPanels();
            refresh();
            share(file, "Open this in CallerTune: Shared Ringtone, then Open a file.");
        });
    }

    private void share(File file, String message) {
        if (!file.exists()) {
            toast("That file is gone. Remove this connection and send a new request.");
            return;
        }
        Uri uri = ShareProvider.uri(file);
        Intent send = new Intent(Intent.ACTION_SEND).setType("application/octet-stream")
                .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, message)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri(file.getName(), uri));
        try {
            startActivity(Intent.createChooser(send, "Send to them"));
        } catch (ActivityNotFoundException e) {
            toast("No app on this phone can send the file.");
        }
    }

    // ---- receiving ----

    private void read(Uri uri) {
        runAsync(() -> SharePackage.read(getApplicationContext(), uri), this::handle);
    }

    private void handle(SharePackage p) {
        JSONObject link = store.get(p.id);
        boolean mine = link != null && !link.optBoolean("incoming");
        if (p.type.equals(SharePackage.REQUEST)) {
            if (mine) {
                toast("This is your own request. Send it to the other person.");
            } else if (link != null) {
                toast("You already answered this request. See your connections.");
            } else {
                draftPerson = null;
                draftSound = null;
                incoming = p;
                showPanels();
            }
        } else if (p.type.equals(SharePackage.REPLY)) {
            if (!mine) {
                toast("This reply does not match a request sent from this phone.");
                return;
            }
            boolean known = p.status.equals(SharedStore.ACCEPTED) || p.status.equals(SharedStore.REJECTED)
                    || p.status.equals(SharedStore.OFF);
            if (!known) {
                toast("That reply could not be understood.");
                return;
            }
            // An old "accepted" must not undo a later stop request.
            if (link.optString("status").equals(SharedStore.STOPPED) && !p.status.equals(SharedStore.OFF)) {
                toast("You asked them to stop after this reply was made.");
                return;
            }
            SharedStore.put(link, "status", p.status);
            store.save(link);
            refresh();
            toast("Reply saved.");
        } else {
            if (link == null || mine || !link.optString("status").equals(SharedStore.ACCEPTED)) {
                toast("There is no active shared ringtone to stop.");
                return;
            }
            confirm("Stop this ringtone?", link.optString("who") + " asks you to stop using their sound.",
                    "Turn off", () -> turnOff(link, false));
        }
    }

    private void accept() {
        if (!PermissionManager.canRead(this) || !PermissionManager.canWrite(this)) {
            requestPermissions(new String[]{Manifest.permission.READ_CONTACTS,
                    Manifest.permission.WRITE_CONTACTS}, ASK_CONTACTS);
            return;
        }
        toast("Choose the contact that is " + incoming.from + ".");
        pickContact(PICK_CALLER);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code != ASK_CONTACTS || results.length == 0) return;
        for (int result : results) {
            if (result != PackageManager.PERMISSION_GRANTED) {
                PermissionManager.explainDenied(this,
                        "Accepting saves the sound on one contact, so CallerTune needs contact access.");
                return;
            }
        }
        if (incoming != null) accept();
    }

    private void applyTo(Uri picked) {
        SharePackage p = incoming;
        if (p == null) return;
        String person = nameOf(picked);
        confirm("Use this sound?", "When " + person + " calls, this phone will play " + p.audioName + ".",
                "Accept", () -> runAsync(() -> assign(p, picked), error -> {
                    if (error != null) {
                        alert("Not saved", error);
                        return;
                    }
                    clearPanels();
                    refresh();
                    offerReply(store.get(p.id));
                }));
    }

    /** Off the main thread. Returns null only after the contact is verified. */
    private String assign(SharePackage p, Uri picked) throws Exception {
        String key;
        long contactId;
        try (Cursor c = getContentResolver().query(picked,
                new String[]{Contacts.LOOKUP_KEY, Contacts._ID}, null, null, null)) {
            if (c == null || !c.moveToFirst()) return "That contact could not be read.";
            key = c.getString(0);
            contactId = c.getLong(1);
        }
        Contact contact = new ContactManager(this).find(key, contactId);
        if (contact == null) return "That contact no longer exists.";

        // Remember what to go back to if this is turned off.
        Assignment before = prefs.getAssignment(contact.lookupKey);
        String previousUri = before == null ? null : before.audioUri;
        String previousName = before == null ? null : before.audioName;
        List<JSONObject> replaced = new ArrayList<>();
        for (JSONObject old : store.list()) {
            if (old.optBoolean("incoming") && old.optString("status").equals(SharedStore.ACCEPTED)
                    && old.optString("contact").equals(contact.lookupKey)) {
                previousUri = old.has("prevUri") ? old.optString("prevUri") : null;
                previousName = old.has("prevName") ? old.optString("prevName") : null;
                replaced.add(old);
            }
        }

        AudioTrack track = AudioPickerManager.importAudio(getApplicationContext(), ShareProvider.uri(p.audio));
        String error = new ContactRingtoneManager(this).assign(contact, track);
        if (error != null) {
            getContentResolver().delete(track.uri, null, null);
            return error;
        }
        prefs.addTrack(track);
        for (JSONObject old : replaced) {
            SharedStore.put(old, "status", SharedStore.OFF);
            store.save(old);
        }
        JSONObject link = SharedStore.link(p.id, true, p.from, p.audioName, SharedStore.ACCEPTED);
        SharedStore.put(link, "contact", contact.lookupKey);
        SharedStore.put(link, "contactId", contact.id);
        SharedStore.put(link, "uri", track.uri.toString());
        if (previousUri != null) {
            SharedStore.put(link, "prevUri", previousUri);
            SharedStore.put(link, "prevName", previousName);
        }
        store.save(link);
        return null;
    }

    private void reject() {
        if (incoming == null) return;
        JSONObject link = SharedStore.link(incoming.id, true, incoming.from, incoming.audioName,
                SharedStore.REJECTED);
        store.save(link);
        if (incoming.audio.exists() && !incoming.audio.delete()) {
            android.util.Log.w("CallerTune", "Could not delete the rejected audio");
        }
        clearPanels();
        refresh();
        offerReply(link);
    }

    private void offerReply(JSONObject link) {
        confirm("Tell them?", "Their phone only learns your answer if you send this reply.",
                "Send reply", () -> sendReply(link));
    }

    private void sendReply(JSONObject link) {
        runAsync(() -> SharePackage.write(getApplicationContext(), SharePackage.REPLY, link.getString("id"),
                        "", null, link.getString("status")),
                file -> share(file, "My CallerTune answer. Open it in Shared Ringtone."));
    }

    // ---- turning off and removing ----

    private void turnOff(JSONObject link, boolean thenRemove) {
        if (!PermissionManager.canRead(this) || !PermissionManager.canWrite(this)) {
            toast("Allow contacts access first, then try again.");
            PermissionManager.openAppSettings(this);
            return;
        }
        runAsync(() -> {
            ContactRingtoneManager manager = new ContactRingtoneManager(this);
            Contact contact = new ContactManager(this).find(link.optString("contact"), link.optLong("contactId"));
            // Leave the contact alone if it was deleted or given another sound since.
            if (contact != null && link.optString("uri").equals(contact.ringtone)) {
                String error;
                Uri previous = link.has("prevUri") ? Uri.parse(link.optString("prevUri")) : null;
                if (previous != null && AudioPickerManager.isReadable(this, previous)) {
                    error = manager.assign(contact, new AudioTrack(previous, link.optString("prevName"), 0));
                } else {
                    error = manager.restore(contact);
                }
                if (error != null) return error;
            }
            SharedStore.put(link, "status", SharedStore.OFF);
            store.save(link);
            return null;
        }, error -> {
            if (error != null) {
                alert("Still on", error);
                return;
            }
            if (thenRemove) store.remove(link.optString("id"));
            refresh();
            if (!thenRemove) offerReply(link);
        });
    }

    private void askToStop(JSONObject link) {
        runAsync(() -> {
            File file = SharePackage.write(getApplicationContext(), SharePackage.STOP, link.getString("id"),
                    link.optString("me"), null, "");
            SharedStore.put(link, "status", SharedStore.STOPPED);
            store.save(link);
            return file;
        }, file -> {
            refresh();
            share(file, "Please stop my CallerTune sound. Open this in Shared Ringtone.");
        });
    }

    private void remove(JSONObject link) {
        boolean active = link.optBoolean("incoming") && link.optString("status").equals(SharedStore.ACCEPTED);
        String note = active ? "The shared sound is turned off and the connection is forgotten."
                : link.optBoolean("incoming") ? "The connection is forgotten on this phone."
                : "Forgotten on this phone only. If they accepted, ask them to stop first.";
        confirm("Remove connection?", note, "Remove", () -> {
            if (active) {
                turnOff(link, true);
                return;
            }
            store.remove(link.optString("id"));
            refresh();
        });
    }

    // ---- list ----

    private void refresh() {
        runAsync(this::load, this::show);
    }

    private List<Row> load() {
        List<Row> rows = new ArrayList<>();
        ContactManager contacts = new ContactManager(this);
        for (JSONObject link : store.list()) {
            Row row = new Row();
            row.link = link;
            String status = link.optString("status");
            if (!link.optBoolean("incoming")) {
                if (status.equals(SharedStore.WAITING)) {
                    row.detail = "Pending. No reply yet, so assume their phone rings as normal.";
                } else if (status.equals(SharedStore.ACCEPTED)) {
                    row.detail = "Accepted, according to their last reply.";
                } else if (status.equals(SharedStore.REJECTED)) {
                    row.detail = "Rejected. Their phone rings as normal.";
                } else if (status.equals(SharedStore.STOPPED)) {
                    row.detail = "You asked them to stop. Not confirmed yet.";
                } else {
                    row.detail = "They turned it off.";
                }
            } else if (status.equals(SharedStore.REJECTED)) {
                row.detail = "You rejected this.";
            } else if (status.equals(SharedStore.OFF)) {
                row.detail = "Turned off.";
            } else if (!PermissionManager.canRead(this)) {
                row.detail = "Accepted. Allow contacts access to check it is still active.";
            } else {
                Contact contact = contacts.find(link.optString("contact"), link.optLong("contactId"));
                row.detail = contact != null && link.optString("uri").equals(contact.ringtone)
                        ? "Active. Saved on " + contact.name + " and verified."
                        : "Not active: that contact was deleted or its ringtone was changed.";
            }
            rows.add(row);
        }
        return rows;
    }

    private void show(List<Row> rows) {
        ViewGroup list = findViewById(R.id.connections);
        list.removeAllViews();
        findViewById(R.id.noConnections).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        for (Row row : rows) {
            JSONObject link = row.link;
            View view = getLayoutInflater().inflate(R.layout.item_shared, list, false);
            boolean in = link.optBoolean("incoming");
            String status = link.optString("status");
            ((android.widget.TextView) view.findViewById(R.id.sharedWho))
                    .setText((in ? "From " : "To ") + link.optString("who"));
            ((android.widget.TextView) view.findViewById(R.id.sharedDetail))
                    .setText(link.optString("audio") + "\n" + row.detail);
            Button first = view.findViewById(R.id.sharedFirst);
            Button second = view.findViewById(R.id.sharedSecond);
            String id = link.optString("id");
            if (in) {
                action(first, "Send my reply", () -> sendReply(link));
                if (status.equals(SharedStore.ACCEPTED)) {
                    action(second, "Turn off", () -> turnOff(link, false));
                }
            } else if (status.equals(SharedStore.WAITING)) {
                action(first, "Send request again",
                        () -> share(SharePackage.file(this, SharePackage.REQUEST, id), "My CallerTune request."));
            } else if (status.equals(SharedStore.ACCEPTED)) {
                action(first, "Ask them to stop", () -> askToStop(link));
            } else if (status.equals(SharedStore.STOPPED)) {
                action(first, "Send stop request again",
                        () -> share(SharePackage.file(this, SharePackage.STOP, id), "Please stop my sound."));
            }
            view.findViewById(R.id.sharedRemove).setOnClickListener(v -> remove(link));
            list.addView(view);
        }
    }

    private static void action(Button button, String text, Runnable work) {
        button.setVisibility(View.VISIBLE);
        button.setText(text);
        button.setOnClickListener(v -> work.run());
    }

    private void confirm(String title, String message, String yes, Runnable work) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton(yes, (d, w) -> work.run())
                .setNegativeButton("Not now", null).show();
    }

    private void alert(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show();
    }
}