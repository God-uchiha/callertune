package com.callertune.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

/** A contact's ringtone collection: add, preview, reorder, remove and choose how it rotates. */
public class CollectionActivity extends BaseActivity {
    private static final int REQUEST_TRACK = 61;
    private static final int REQUEST_PHONE = 63;

    private String key;
    private long id;
    private Contact contact;
    private CollectionStore store;
    private CollectionStore.Collection collection;
    private PlayerBar player;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_collection);
        key = getIntent().getStringExtra("key");
        id = getIntent().getLongExtra("id", -1);
        store = new CollectionStore(this);
        player = new PlayerBar(this);
        if (key == null) {
            toast("Invalid contact.");
            finish();
            return;
        }
        findViewById(R.id.addTrack).setOnClickListener(v -> {
            player.stop();
            startActivityForResult(new Intent(this, AudioLibraryActivity.class)
                    .putExtra(AudioLibraryActivity.EXTRA_PICK, true), REQUEST_TRACK);
        });
        findViewById(R.id.mode).setOnClickListener(v -> {
            if (collection == null) return;
            collection.shuffle = !collection.shuffle;
            save();
            render();
        });
        findViewById(R.id.applyNow).setOnClickListener(v -> applyNow());
        findViewById(R.id.allowPhone).setOnClickListener(v -> requestPermissions(
                new String[]{Manifest.permission.READ_PHONE_STATE}, REQUEST_PHONE));
        findViewById(R.id.removeCollection).setOnClickListener(v -> confirmRemove());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!PermissionManager.canRead(this)) {
            toast("Contacts permission is required.");
            finish();
            return;
        }
        runAsync(() -> new ContactManager(this).find(key, id), found -> {
            if (found == null) {
                toast("This contact was deleted.");
                store.remove(key);
                finish();
                return;
            }
            contact = found;
            CollectionStore.Collection saved = store.get(found.lookupKey);
            if (saved == null) saved = store.get(key);
            if (saved == null) {
                saved = new CollectionStore.Collection();
                saved.key = found.lookupKey;
                saved.contactId = found.id;
            } else if (!found.lookupKey.equals(saved.key)) {
                store.remove(saved.key);
                saved.key = found.lookupKey;
            }
            saved.contactId = found.id;
            saved.contactName = found.name;
            collection = saved;
            key = found.lookupKey;
            id = found.id;
            setText(R.id.name, found.name);
            render();
        });
    }

    @Override
    protected void onStop() {
        player.stop();
        super.onStop();
    }

    private void save() {
        if (collection != null) store.save(collection);
    }

    private void render() {
        if (collection == null) return;
        LinearLayout list = findViewById(R.id.trackList);
        list.removeAllViews();
        findViewById(R.id.emptyTracks).setVisibility(collection.items.isEmpty() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < collection.items.size(); i++) {
            CollectionStore.Item item = collection.items.get(i);
            final int index = i;
            View row = getLayoutInflater().inflate(R.layout.item_collection_track, list, false);
            boolean readable = AudioPickerManager.isReadable(this, Uri.parse(item.uri));
            setRowText(row, R.id.trackName, item.name);
            String meta = AudioTrack.time(item.duration);
            if (!readable) meta = "File missing. Add it again or remove it.";
            else if (item.uri.equals(collection.current)) meta += "  ·  set on the contact now";
            setRowText(row, R.id.trackMeta, meta);
            row.findViewById(R.id.trackPlay).setEnabled(readable);
            row.findViewById(R.id.trackPlay).setOnClickListener(v ->
                    player.play(new AudioTrack(Uri.parse(item.uri), item.name, item.duration)));
            row.findViewById(R.id.trackUp).setEnabled(index > 0);
            row.findViewById(R.id.trackUp).setOnClickListener(v -> move(index, -1));
            row.findViewById(R.id.trackDown).setEnabled(index < collection.items.size() - 1);
            row.findViewById(R.id.trackDown).setOnClickListener(v -> move(index, 1));
            row.findViewById(R.id.trackRemove).setOnClickListener(v -> remove(index));
            list.addView(row);
        }
        ((android.widget.Button) findViewById(R.id.mode)).setText(collection.shuffle
                ? "Order: random, never the same twice in a row" : "Order: in the order listed");
        findViewById(R.id.applyNow).setEnabled(!collection.items.isEmpty());
        boolean allowed = checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED;
        findViewById(R.id.allowPhone).setVisibility(allowed ? View.GONE : View.VISIBLE);
        StringBuilder status = new StringBuilder();
        if (collection.items.size() < 2) {
            status.append("Add at least two tracks to rotate between them.");
        } else if (allowed) {
            status.append("When a call from this contact ends, CallerTune picks the track for their next "
                    + "call. Android reads the ringtone when the call arrives, so a change shows on the "
                    + "next call, not the current one.");
        } else {
            status.append("Automatic change is off. Allow phone state so CallerTune knows when a call "
                    + "ends. It only sees that a call ended, never the audio.");
        }
        if (!collection.lastError.isEmpty()) status.append("\n\nLast change failed: ").append(collection.lastError);
        setText(R.id.rotationStatus, status);
    }

    private void setRowText(View row, int id, CharSequence text) {
        ((android.widget.TextView) row.findViewById(id)).setText(text);
    }

    private void move(int index, int by) {
        player.stop();
        CollectionStore.Item item = collection.items.remove(index);
        collection.items.add(index + by, item);
        save();
        render();
    }

    private void remove(int index) {
        player.stop();
        CollectionStore.Item gone = collection.items.remove(index);
        if (gone.uri.equals(collection.current)) collection.current = null;
        save();
        render();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != REQUEST_TRACK || result != RESULT_OK || data == null || data.getData() == null
                || collection == null) return;
        String uri = data.getData().toString();
        for (CollectionStore.Item item : collection.items) {
            if (item.uri.equals(uri)) {
                toast("That track is already in the collection.");
                return;
            }
        }
        String name = data.getStringExtra(AudioLibraryActivity.EXTRA_NAME);
        long duration = 0;
        for (AudioTrack t : prefs.getTracks()) {
            if (t.uri.toString().equals(uri)) duration = t.durationMs;
        }
        collection.items.add(new CollectionStore.Item(uri, name == null ? "Audio" : name, duration));
        save();
        render();
    }

    private void applyNow() {
        if (collection == null || contact == null) return;
        if (!PermissionManager.canWrite(this)) {
            PermissionManager.requestWrite(this);
            return;
        }
        player.stop();
        CollectionStore.Collection c = collection;
        runAsync(() -> Rotator.apply(this, store, c, Rotator.forNow(this, c)), error -> {
            if (error == null) toast("Saved and verified on the contact.");
            else new AlertDialog.Builder(this).setTitle("Not saved").setMessage(error)
                    .setPositiveButton("OK", null).show();
            render();
        });
    }

    private void confirmRemove() {
        if (collection == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Delete this collection?")
                .setMessage("The track now on the contact stays. It just stops changing. You can remove "
                        + "it from the contact screen.")
                .setPositiveButton("Delete", (d, w) -> {
                    store.remove(collection.key);
                    finish();
                })
                .setNegativeButton("Cancel", null).show();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (code == PermissionManager.REQUEST_WRITE) {
            if (granted) applyNow();
            else PermissionManager.explainDenied(this, "Saving a ringtone to a contact needs permission to edit contacts.");
        } else if (code == REQUEST_PHONE) {
            if (!granted) PermissionManager.explainDenied(this,
                    "Without phone state, CallerTune can't tell when a call ends, so it can't change the ringtone.");
            render();
        }
    }
}