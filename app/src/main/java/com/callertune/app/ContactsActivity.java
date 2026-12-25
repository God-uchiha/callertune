package com.callertune.app;

import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ContactsActivity extends BaseActivity {
    public static final String EXTRA_QUICK = "quick";

    private final List<Contact> all = new ArrayList<>();
    private final List<Contact> shown = new ArrayList<>();
    private final Map<String, String> toneNames = new HashMap<>();
    private EditText search;
    private CheckBox withoutOnly;
    private PlayerBar player;
    private Set<String> missing = new HashSet<>();

    private static class Loaded {
        List<Contact> contacts;
        final Set<String> missing = new HashSet<>();
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() {
            return shown.size();
        }

        public Object getItem(int position) {
            return shown.get(position);
        }

        public long getItemId(int position) {
            return shown.get(position).id;
        }

        public View getView(int position, View view, ViewGroup parent) {
            if (view == null) view = getLayoutInflater().inflate(R.layout.item_person, parent, false);
            Contact c = shown.get(position);
            boolean custom = c.ringtone != null;
            boolean broken = custom && missing.contains(c.ringtone);
            String tone = "Default ringtone";
            if (custom) {
                String known = toneNames.get(c.ringtone);
                tone = known != null ? known : "Custom ringtone (set outside CallerTune)";
                if (broken) tone = "File missing: " + tone;
            }
            ContactRow.bind(view, c, tone);

            Button preview = view.findViewById(R.id.rowPreview);
            Button change = view.findViewById(R.id.rowChange);
            Button remove = view.findViewById(R.id.rowRemove);
            preview.setVisibility(custom && !broken ? View.VISIBLE : View.GONE);
            remove.setVisibility(custom ? View.VISIBLE : View.GONE);
            change.setText(custom ? "Change" : "Choose a sound");
            String label = tone;
            preview.setOnClickListener(v -> player.play(new AudioTrack(Uri.parse(c.ringtone), label, 0)));
            change.setOnClickListener(v -> open(ContactDetailsActivity.intent(ContactsActivity.this, c, true)));
            remove.setOnClickListener(v -> confirmRemove(c));
            return view;
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_contacts);
        search = findViewById(R.id.search);
        withoutOnly = findViewById(R.id.withoutOnly);
        player = new PlayerBar(this);
        ListView list = findViewById(R.id.list);
        list.setEmptyView(findViewById(R.id.empty));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> open(ContactDetailsActivity.intent(
                this, shown.get(position), getIntent().getBooleanExtra(EXTRA_QUICK, false))));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter();
            }

            public void afterTextChanged(Editable s) {
            }
        });
        withoutOnly.setOnCheckedChangeListener((button, checked) -> filter());
        if (!PermissionManager.canRead(this) && state == null) PermissionManager.requestRead(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!PermissionManager.canRead(this)) {
            setText(R.id.empty, "Contacts permission is required.\nTap here to allow it.");
            findViewById(R.id.empty).setOnClickListener(v -> PermissionManager.requestRead(this));
            return;
        }
        setText(R.id.empty, "Loading contacts…");
        load();
    }

    @Override
    protected void onStop() {
        player.stop();
        super.onStop();
    }

    private void load() {
        toneNames.clear();
        for (AudioTrack t : prefs.getTracks()) toneNames.put(t.uri.toString(), t.name);
        runAsync(() -> {
            Loaded loaded = new Loaded();
            loaded.contacts = new ContactManager(this).loadAll();
            Set<String> checked = new HashSet<>();
            for (Contact c : loaded.contacts) {
                if (c.ringtone != null && checked.add(c.ringtone)
                        && !AudioPickerManager.isReadable(this, Uri.parse(c.ringtone))) {
                    loaded.missing.add(c.ringtone);
                }
            }
            return loaded;
        }, loaded -> {
            all.clear();
            all.addAll(loaded.contacts);
            missing = loaded.missing;
            setText(R.id.empty, "No matching contacts.");
            filter();
        });
    }

    private void confirmRemove(Contact c) {
        if (!PermissionManager.canWrite(this)) {
            PermissionManager.requestWrite(this);
            return;
        }
        player.stop();
        Assignment saved = prefs.getAssignment(c.lookupKey);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("Remove ringtone?")
                .setMessage(c.name + " will ring with the phone's default sound.")
                .setPositiveButton("Use default", (d, w) -> apply(
                        () -> new ContactRingtoneManager(this).useDefault(c), "Default ringtone restored."))
                .setNegativeButton("Cancel", null);
        if (saved != null && saved.originalRingtone != null) {
            dialog.setNeutralButton("Use earlier one", (d, w) -> apply(
                    () -> new ContactRingtoneManager(this).restore(c), "Earlier ringtone restored."));
        }
        dialog.show();
    }

    private void apply(java.util.concurrent.Callable<String> work, String success) {
        // The manager returns null only after reading the change back.
        runAsync(work, error -> {
            if (error == null) {
                toast(success);
            } else {
                new AlertDialog.Builder(this).setTitle("Not saved").setMessage(error)
                        .setPositiveButton("OK", null).show();
            }
            load();
        });
    }

    private void filter() {
        String query = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        String digits = query.replaceAll("[^0-9]", "");
        shown.clear();
        for (Contact c : all) {
            if (withoutOnly.isChecked() && c.ringtone != null) continue;
            if (c.matches(query, digits)) shown.add(c);
        }
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (results.length == 0) return;
        if (results[0] == PackageManager.PERMISSION_GRANTED) {
            onResume();
        } else {
            PermissionManager.explainDenied(this, code == PermissionManager.REQUEST_WRITE
                    ? "Removing a ringtone needs permission to edit contacts."
                    : "Without contacts permission the list cannot be shown.");
        }
    }
}