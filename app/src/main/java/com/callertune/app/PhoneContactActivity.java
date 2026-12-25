package com.callertune.app;

import android.content.ActivityNotFoundException;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.Contacts;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** One contact: numbers to call or message, favourite, edit, and the CallerTune ringtone. */
public class PhoneContactActivity extends BaseActivity {
    private String lookupKey;
    private long contactId;
    private People.Person person;
    private PhoneStore store;
    private boolean recentBlocked;

    public static Intent intent(Context context, Contact contact) {
        return new Intent(context, PhoneContactActivity.class)
                .putExtra("key", contact.lookupKey).putExtra("id", contact.id);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_phone_contact);
        store = new PhoneStore(this);
        lookupKey = getIntent().getStringExtra("key");
        contactId = getIntent().getLongExtra("id", -1);
        findViewById(R.id.favorite).setOnClickListener(v -> toggleFavorite());
        findViewById(R.id.edit).setOnClickListener(v -> edit());
        findViewById(R.id.recentAllow).setOnClickListener(v -> {
            if (recentBlocked) PermissionManager.openAppSettings(this);
            else CallLogReader.request(this);
        });
        findViewById(R.id.ringtoneBtn).setOnClickListener(v -> {
            if (person != null) open(ContactDetailsActivity.intent(this, person, false));
        });
        if (lookupKey == null) {
            toast("Invalid contact.");
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lookupKey == null) return;
        if (!PermissionManager.canRead(this)) {
            toast("Contacts permission is required.");
            finish();
            return;
        }
        runAsync(() -> People.find(this, lookupKey, contactId), found -> {
            if (found == null) {
                toast("This contact no longer exists.");
                finish();
                return;
            }
            person = found;
            contactId = found.id;
            show();
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (CallHelper.onResult(this, code, permissions, results)) return;
        if (code == CallLogReader.REQUEST) {
            if (!CallLogReader.canRead(this)) {
                recentBlocked = !shouldShowRequestPermissionRationale(android.Manifest.permission.READ_CALL_LOG);
            }
            loadRecent();
            return;
        }
        if (code == PermissionManager.REQUEST_WRITE) {
            if (PermissionManager.canWrite(this)) toggleFavorite();
            else PermissionManager.explainDenied(this, "Changing a favourite edits the contact, so CallerTune "
                    + "needs permission to edit contacts.");
        }
    }

    private void show() {
        Design design = Design.of(this);
        ContactRow.avatar(findViewById(R.id.photo), findViewById(R.id.initial), person);
        setText(R.id.name, person.name);
        setText(R.id.subtitle, person.starred ? "Favorite" : "");
        ImageView favorite = findViewById(R.id.favorite);
        favorite.setImageResource(person.starred ? R.drawable.ic_star : R.drawable.ic_star_border);
        favorite.setImageTintList(ColorStateList.valueOf(design.accent));
        favorite.setContentDescription(person.starred ? "Remove from favorites" : "Add to favorites");
        ((ImageView) findViewById(R.id.edit)).setImageTintList(ColorStateList.valueOf(design.ink));

        LinearLayout list = findViewById(R.id.numbers);
        list.removeAllViews();
        if (person.nums.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("This contact has no phone number. Use Edit to add one.");
            none.setTextColor(design.muted);
            list.addView(none);
        }
        String chosen = store.preferred(person.lookupKey);
        People.Num current = person.pick(store);
        for (People.Num n : person.nums) {
            View row = getLayoutInflater().inflate(R.layout.item_number, list, false);
            ((TextView) row.findViewById(R.id.label)).setText(n.label);
            ((TextView) row.findViewById(R.id.number)).setText(n.number);
            TextView preferred = row.findViewById(R.id.preferred);
            boolean isPreferred = current != null && current.digits.equals(n.digits) && chosen != null;
            if (person.nums.size() < 2) {
                preferred.setVisibility(View.GONE);
            } else {
                preferred.setText(isPreferred ? "Preferred number" : "Make preferred");
                preferred.setOnClickListener(v -> {
                    store.setPreferred(person.lookupKey, n.digits);
                    toast("Preferred number saved.");
                    show();
                });
            }
            ImageView call = row.findViewById(R.id.call);
            call.setImageTintList(ColorStateList.valueOf(design.accent));
            call.setContentDescription("Call " + n.number);
            call.setOnClickListener(v -> CallHelper.call(this, n.number));
            ImageView message = row.findViewById(R.id.message);
            message.setImageTintList(ColorStateList.valueOf(design.ink));
            message.setContentDescription("Message " + n.number);
            message.setOnClickListener(v -> sendMessage(n.number));
            list.addView(row);
        }
        String tone = person.ringtone == null ? "Default ringtone" : toneName(person.ringtone);
        setText(R.id.ringtoneName, tone);
        loadRecent();
    }

    /** The last few calls with this contact, read from the phone's call history. Never saved. */
    private void loadRecent() {
        if (person == null) return;
        Design design = Design.of(this);
        LinearLayout list = findViewById(R.id.recentList);
        TextView note = findViewById(R.id.recentNote);
        View allow = findViewById(R.id.recentAllow);
        list.removeAllViews();
        if (!CallLogReader.canRead(this)) {
            note.setVisibility(View.VISIBLE);
            note.setText("To show recent calls with this contact, CallerTune needs permission to read the "
                    + "call history. It is only shown here and is never saved or sent anywhere."
                    + (recentBlocked ? "\n\nAndroid will not ask again. Turn it on in the app settings: "
                    + "Permissions, then Call logs." : ""));
            ((TextView) allow).setText(recentBlocked ? "Open app settings" : "Allow call history");
            allow.setVisibility(View.VISIBLE);
            return;
        }
        allow.setVisibility(View.GONE);
        List<String> numbers = new ArrayList<>();
        for (People.Num n : person.nums) numbers.add(n.number);
        if (numbers.isEmpty()) {
            note.setVisibility(View.VISIBLE);
            note.setText("This contact has no phone number, so there are no calls to show.");
            return;
        }
        long forId = person.id;
        runAsync(() -> CallLogReader.forNumbers(this, numbers, 5), entries -> {
            if (person == null || person.id != forId) return;
            list.removeAllViews();
            if (entries.isEmpty()) {
                note.setVisibility(View.VISIBLE);
                note.setText("No recent calls with this contact.");
                return;
            }
            note.setVisibility(View.GONE);
            for (CallLogReader.Entry e : entries) {
                View row = getLayoutInflater().inflate(R.layout.item_recent, list, false);
                boolean missed = e.type == android.provider.CallLog.Calls.MISSED_TYPE;
                ImageView dir = row.findViewById(R.id.dir);
                dir.setImageResource(e.type == android.provider.CallLog.Calls.OUTGOING_TYPE ? R.drawable.ic_call_made
                        : missed ? R.drawable.ic_call_missed : R.drawable.ic_call_received);
                dir.setImageTintList(ColorStateList.valueOf(missed ? 0xFFE5534B : design.muted));
                TextView title = row.findViewById(R.id.name);
                title.setText(CallLogReader.kind(e.type) + (e.count > 1 ? " (" + e.count + ")" : ""));
                title.setTextSize(16);
                if (missed) title.setTextColor(0xFFE5534B);
                String when = CallLogReader.when(this, e.date);
                String length = CallLogReader.length(e.duration);
                ((TextView) row.findViewById(R.id.sub)).setText(when
                        + (length.isEmpty() || missed ? "" : " · " + length) + " · " + e.number);
                row.findViewById(R.id.call).setVisibility(View.GONE);
                list.addView(row);
            }
        });
    }

    private String toneName(String uri) {
        for (AudioTrack t : prefs.getTracks()) {
            if (t.uri.toString().equals(uri)) return t.name;
        }
        return "Custom ringtone (set outside CallerTune)";
    }

    private void sendMessage(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", CallHelper.clean(number), null)));
        } catch (ActivityNotFoundException e) {
            toast("This phone has no messaging app.");
        }
    }

    private void edit() {
        Uri contact = Contacts.getLookupUri(person.id, person.lookupKey);
        Intent edit = new Intent(Intent.ACTION_EDIT).setDataAndType(contact, Contacts.CONTENT_ITEM_TYPE)
                .putExtra("finishActivityOnSaveCompleted", true);
        try {
            startActivity(edit);
        } catch (ActivityNotFoundException e) {
            toast("This phone has no contacts app that can edit this contact.");
        }
    }

    private void toggleFavorite() {
        if (person == null) return;
        if (!PermissionManager.canWrite(this)) {
            PermissionManager.requestWrite(this);
            return;
        }
        boolean want = !person.starred;
        long id = person.id;
        String key = person.lookupKey;
        runAsync(() -> {
            try {
                ContentValues values = new ContentValues();
                values.put(Contacts.STARRED, want ? 1 : 0);
                getContentResolver().update(ContentUris.withAppendedId(Contacts.CONTENT_URI, id), values, null, null);
            } catch (SecurityException e) {
                android.util.Log.w("CallerTune", "Favorite not saved", e);
                return null;
            }
            // Only report success once the contact itself shows the change.
            People.Person again = People.find(this, key, id);
            return again != null && again.starred == want ? again : null;
        }, again -> {
            if (again == null) {
                toast("Android did not save the favorite change.");
                return;
            }
            person = again;
            show();
            toast(want ? "Added to favorites." : "Removed from favorites.");
        });
    }
}