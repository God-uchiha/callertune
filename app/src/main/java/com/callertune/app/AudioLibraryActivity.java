package com.callertune.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Imported audio with preview. In pick mode a row can be chosen and returned. */
public class AudioLibraryActivity extends BaseActivity {
    public static final String EXTRA_PICK = "pick";
    public static final String EXTRA_NAME = "name";

    private final List<AudioTrack> tracks = new ArrayList<>();
    private static final String[] SORTS = {"Newest", "Name", "Longest"};

    private PlayerBar player;
    private EditText search;
    private int sort;
    private boolean picking;

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() {
            return tracks.size();
        }

        public Object getItem(int position) {
            return tracks.get(position);
        }

        public long getItemId(int position) {
            return position;
        }

        public View getView(int position, View view, ViewGroup parent) {
            if (view == null) view = getLayoutInflater().inflate(R.layout.item_audio, parent, false);
            AudioTrack track = tracks.get(position);
            ((android.widget.TextView) view.findViewById(R.id.name)).setText(track.name);
            ((android.widget.TextView) view.findViewById(R.id.duration)).setText(AudioTrack.time(track.durationMs));
            view.findViewById(R.id.play).setOnClickListener(v -> player.play(track));
            Button action = view.findViewById(R.id.action);
            ((SoundMark) view.findViewById(R.id.mark)).setSeed(track.name);
            action.setText(picking ? "Use" : "Delete");
            action.setOnClickListener(v -> {
                if (picking) choose(track);
                else delete(track);
            });
            return view;
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_audio);
        picking = getIntent().getBooleanExtra(EXTRA_PICK, false);
        if (picking) setText(R.id.title, "Choose a ringtone");
        player = new PlayerBar(this);
        ListView list = findViewById(R.id.list);
        list.setEmptyView(findViewById(R.id.empty));
        list.setAdapter(adapter);
        findViewById(R.id.importButton).setOnClickListener(v -> startImport());
        search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
                reload();
            }

            public void afterTextChanged(Editable s) {
            }
        });
        sort = getPreferences(MODE_PRIVATE).getInt("sort", 0);
        findViewById(R.id.sort).setOnClickListener(v -> {
            sort = (sort + 1) % SORTS.length;
            getPreferences(MODE_PRIVATE).edit().putInt("sort", sort).apply();
            reload();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    @Override
    protected void onStop() {
        player.stop();
        super.onStop();
    }

    private void reload() {
        List<AudioTrack> all = prefs.getTracks();
        String query = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        tracks.clear();
        for (AudioTrack t : all) {
            if (t.name.toLowerCase(Locale.getDefault()).contains(query)) tracks.add(t);
        }
        // The saved list is already newest first.
        if (sort == 1) tracks.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        if (sort == 2) tracks.sort((a, b) -> Long.compare(b.durationMs, a.durationMs));
        setText(R.id.sort, "Sorted by: " + SORTS[sort]);
        setText(R.id.empty, all.isEmpty() ? "No sounds yet. Import one to begin."
                : "No sound matches that search.");
        adapter.notifyDataSetChanged();
    }

    private void startImport() {
        if (Build.VERSION.SDK_INT < 29
                && !PermissionManager.has(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    PermissionManager.REQUEST_STORAGE);
            return;
        }
        AudioPickerManager.openPicker(this);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (results.length == 0) return;
        if (results[0] == PackageManager.PERMISSION_GRANTED) AudioPickerManager.openPicker(this);
        else PermissionManager.explainDenied(this,
                "On this Android version, storage permission is needed to save ringtone files.");
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != AudioPickerManager.REQUEST_PICK || result != RESULT_OK
                || data == null || data.getData() == null) return;
        Uri source = data.getData();
        toast("Importing…");
        runAsync(() -> {
            AudioTrack track = AudioPickerManager.importAudio(getApplicationContext(), source);
            // Saved here so it is kept even if this screen closes meanwhile.
            prefs.addTrack(track);
            return track;
        }, track -> {
            reload();
            toast("Added " + track.name);
        });
    }

    private void choose(AudioTrack track) {
        if (!AudioPickerManager.isReadable(this, track.uri)) {
            toast("This file is missing. Delete it from the list and import it again.");
            return;
        }
        setResult(RESULT_OK, new Intent().setData(track.uri).putExtra(EXTRA_NAME, track.name));
        finish();
    }

    private void delete(AudioTrack track) {
        if (!PermissionManager.canRead(this)) {
            toast("Allow contacts access first, so CallerTune can check the file is not in use.");
            PermissionManager.openAppSettings(this);
            return;
        }
        player.stop();
        runAsync(() -> {
            for (Contact c : new ContactManager(this).loadAll()) {
                if (track.uri.toString().equals(c.ringtone)) return c.name;
            }
            Uri system = android.media.RingtoneManager.getActualDefaultRingtoneUri(this,
                    android.media.RingtoneManager.TYPE_RINGTONE);
            return track.uri.equals(system) ? "the phone ringtone" : null;
        }, user -> {
            if (user != null) {
                toast("In use by " + user + ". Change that first.");
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Delete " + track.name + "?")
                    .setMessage("This removes CallerTune's copy. Your original file is kept.")
                    .setPositiveButton("Delete", (d, w) -> remove(track))
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void remove(AudioTrack track) {
        try {
            getContentResolver().delete(track.uri, null, null);
        } catch (SecurityException e) {
            toast("Android would not delete the file. Removed from the list only.");
        }
        prefs.removeTrack(track.uri);
        AudioTrack own = prefs.getDefaultTrack();
        if (own != null && own.uri.equals(track.uri)) prefs.setDefaultTrack(null);
        reload();
    }
}