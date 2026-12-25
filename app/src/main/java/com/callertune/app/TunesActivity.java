package com.callertune.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.Contacts;
import android.telephony.TelephonyManager;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;

/**
 * Caller tunes are played by the mobile network. This screen opens the operator's own app and
 * keeps the person's notes. It cannot set, read or confirm a tune.
 */
public class TunesActivity extends BaseActivity {
    private static final int PICK_PERSON = 91;

    private SharedPreferences notes;
    private String simName;
    private CarrierInfo carrier;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_tunes);
        notes = getSharedPreferences("tunes", MODE_PRIVATE);
        TelephonyManager phone = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
        simName = phone == null ? "" : phone.getSimOperatorName();
        findViewById(R.id.operator).setOnClickListener(v -> chooseOperator());
        findViewById(R.id.openOperator).setOnClickListener(v -> openOperatorApp());
        findViewById(R.id.noteDefault).setOnClickListener(v -> editDefault());
        findViewById(R.id.addPerson).setOnClickListener(v -> addPerson());
        show();
    }

    private void show() {
        int chosen = notes.getInt("operator", -1);
        carrier = chosen >= 0 && chosen < CarrierInfo.values().length
                ? CarrierInfo.values()[chosen] : CarrierInfo.fromSim(simName);
        setText(R.id.carrier, carrier.label + (chosen >= 0 ? " (chosen by you)"
                : simName == null || simName.isEmpty() ? " (no SIM name found)" : " (SIM says " + simName + ")"));
        setText(R.id.steps, carrier.steps);
        setText(R.id.perCaller, carrier.perCaller);

        Button open = findViewById(R.id.openOperator);
        open.setVisibility(carrier.appPackage == null ? View.GONE : View.VISIBLE);
        open.setText("Open " + carrier.appName);

        String song = notes.getString("default_" + carrier.name(), null);
        setText(R.id.current, song == null ? "Nothing noted yet" : song);
        setText(R.id.currentState, song == null
                ? "CallerTune cannot read your tune or subscription from the network."
                : "Your own note. Not confirmed by the operator.");

        boolean perContact = carrier.contactLimit > 0;
        findViewById(R.id.peopleSection).setVisibility(perContact ? View.VISIBLE : View.GONE);
        LinearLayout list = findViewById(R.id.people);
        list.removeAllViews();
        if (!perContact) return;
        JSONObject people = people();
        Iterator<String> names = people.keys();
        while (names.hasNext()) {
            String name = names.next();
            Button row = new Button(this);
            row.setAllCaps(false);
            row.setTextColor(getColor(R.color.white));
            row.setText(name + ": " + people.optString(name));
            row.setOnClickListener(v -> removePerson(name));
            list.addView(row);
        }
    }

    private void chooseOperator() {
        CarrierInfo[] all = CarrierInfo.values();
        String[] names = new String[all.length + 1];
        names[0] = "Detect from SIM";
        for (int i = 0; i < all.length; i++) names[i + 1] = all[i].label;
        new AlertDialog.Builder(this).setTitle("Which number are people calling?")
                .setItems(names, (d, which) -> {
                    notes.edit().putInt("operator", which - 1).apply();
                    show();
                }).show();
    }

    private void openOperatorApp() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(carrier.appPackage);
        if (intent == null) {
            intent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("market://search?q=" + Uri.encode(carrier.appName)));
        }
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("Open or install the " + carrier.appName + " app yourself.");
        }
    }

    private void askSong(String title, String old, java.util.function.Consumer<String> save) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Song name");
        input.setText(old);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("Save note", (d, w) -> save.accept(input.getText().toString().trim()))
                .setNegativeButton("Cancel", null).show();
    }

    private void editDefault() {
        String key = "default_" + carrier.name();
        askSong("Which song did you set?", notes.getString(key, ""), song -> {
            if (song.isEmpty()) notes.edit().remove(key).apply();
            else notes.edit().putString(key, song).apply();
            show();
        });
    }

    private JSONObject people() {
        try {
            return new JSONObject(notes.getString("people_" + carrier.name(), "{}"));
        } catch (JSONException e) {
            android.util.Log.e("CallerTune", "Tune notes are damaged", e);
            return new JSONObject();
        }
    }

    private void addPerson() {
        if (people().length() >= carrier.contactLimit) {
            toast(carrier.label + " allows " + carrier.contactLimit + " contacts. Remove a note first.");
            return;
        }
        try {
            startActivityForResult(new Intent(Intent.ACTION_PICK, Contacts.CONTENT_URI), PICK_PERSON);
        } catch (ActivityNotFoundException e) {
            toast("No contacts app is available.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_PERSON || result != RESULT_OK || data == null || data.getData() == null) return;
        String name = null;
        try (Cursor c = getContentResolver().query(data.getData(),
                new String[]{Contacts.DISPLAY_NAME_PRIMARY}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (SecurityException e) {
            android.util.Log.w("CallerTune", "Cannot read the picked contact", e);
        }
        if (name == null) {
            toast("That contact could not be read.");
            return;
        }
        String person = name;
        askSong("Song you set for " + person, "", song -> {
            if (song.isEmpty()) return;
            JSONObject people = people();
            try {
                people.put(person, song);
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            notes.edit().putString("people_" + carrier.name(), people.toString()).apply();
            show();
        });
    }

    private void removePerson(String name) {
        new AlertDialog.Builder(this).setTitle("Remove this note?")
                .setMessage("This does not change your tune. Remove it in the operator's app too.")
                .setPositiveButton("Remove note", (d, w) -> {
                    JSONObject people = people();
                    people.remove(name);
                    notes.edit().putString("people_" + carrier.name(), people.toString()).apply();
                    show();
                })
                .setNegativeButton("Cancel", null).show();
    }
}