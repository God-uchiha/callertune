package com.callertune.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.provider.ContactsContract;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The Contacts tab: every contact with search by name or number, favourites and a call button. */
public class PhoneContactsActivity extends BaseActivity {
    /** Kept while the app runs, so switching tabs does not lose the search. */
    private static String lastQuery = "";

    private final List<People.Person> all = new ArrayList<>();
    private final List<Object> rows = new ArrayList<>();
    private final Map<String, String> toneNames = new HashMap<>();
    private PhoneStore store;
    private EditText search;

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() {
            return rows.size();
        }

        public Object getItem(int position) {
            return rows.get(position);
        }

        public long getItemId(int position) {
            return position;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position) instanceof String ? 0 : 1;
        }

        public View getView(int position, View view, ViewGroup parent) {
            Object row = rows.get(position);
            if (row instanceof String) {
                if (view == null) {
                    view = getLayoutInflater().inflate(R.layout.item_section, parent, false);
                    Design.apply(view);
                }
                ((TextView) view).setText(((String) row).toUpperCase(Locale.getDefault()));
                return view;
            }
            if (view == null) {
                view = getLayoutInflater().inflate(R.layout.item_phone_contact, parent, false);
                Design.apply(view);
            }
            bind(view, (People.Person) row);
            return view;
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_phone_contacts);
        store = new PhoneStore(this);
        search = findViewById(R.id.search);
        search.setText(lastQuery);
        ListView list = findViewById(R.id.list);
        list.setEmptyView(findViewById(R.id.empty));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Object row = rows.get(position);
            if (row instanceof People.Person) open(PhoneContactActivity.intent(this, (People.Person) row));
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
                lastQuery = s.toString();
                filter();
            }

            public void afterTextChanged(Editable s) {
            }
        });
        findViewById(R.id.addContact).setOnClickListener(v -> addContact());
        if (!PermissionManager.canRead(this) && state == null) PermissionManager.requestRead(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!PermissionManager.canRead(this)) {
            all.clear();
            filter();
            setText(R.id.empty, "Contacts permission is required to show your contacts.\nTap here to allow it.");
            findViewById(R.id.empty).setOnClickListener(v -> PermissionManager.requestRead(this));
            return;
        }
        findViewById(R.id.empty).setOnClickListener(null);
        load();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (CallHelper.onResult(this, code, permissions, results)) return;
        if (PermissionManager.canRead(this)) load();
    }

    private void load() {
        toneNames.clear();
        for (AudioTrack t : prefs.getTracks()) toneNames.put(t.uri.toString(), t.name);
        runAsync(() -> People.load(this), loaded -> {
            all.clear();
            all.addAll(loaded);
            setText(R.id.empty, all.isEmpty() ? "No contacts on this phone yet.\nTap + to add one." : "");
            filter();
        });
    }

    private void filter() {
        String query = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        String digits = Numbers.digits(query);
        List<People.Person> favorites = new ArrayList<>();
        List<People.Person> others = new ArrayList<>();
        for (People.Person p : all) {
            if (!query.isEmpty() && !matches(p, query, digits)) continue;
            (p.starred ? favorites : others).add(p);
        }
        rows.clear();
        if (!query.isEmpty()) {
            rows.addAll(favorites);
            rows.addAll(others);
        } else {
            if (!favorites.isEmpty()) {
                rows.add("Favorites");
                rows.addAll(favorites);
                if (!others.isEmpty()) rows.add("All contacts");
            }
            rows.addAll(others);
        }
        if (!query.isEmpty() && rows.isEmpty()) setText(R.id.empty, "No contact matches that name or number.");
        else if (!all.isEmpty()) setText(R.id.empty, "");
        adapter.notifyDataSetChanged();
    }

    private static boolean matches(People.Person p, String query, String digits) {
        return p.matches(query, digits);
    }

    private void bind(View view, People.Person p) {
        Design design = Design.of(this);
        ContactRow.avatar(view.findViewById(R.id.photo), view.findViewById(R.id.initial), p);
        setField(view, R.id.name, p.name);
        People.Num shown = p.pick(store) != null ? p.pick(store) : p.nums.isEmpty() ? null : p.nums.get(0);
        String line = shown == null ? "No phone number"
                : shown.label + " · " + shown.number + (p.nums.size() > 1 ? "  +" + (p.nums.size() - 1) : "");
        setField(view, R.id.number, line);

        com.callertune.app.SoundMark mark = view.findViewById(R.id.mark);
        mark.setVisibility(p.ringtone == null ? View.GONE : View.VISIBLE);
        if (p.ringtone != null) {
            String tone = toneNames.get(p.ringtone);
            mark.setSeed(tone != null ? tone : p.name);
        }
        ImageView star = view.findViewById(R.id.star);
        star.setVisibility(p.starred ? View.VISIBLE : View.GONE);
        star.setImageTintList(ColorStateList.valueOf(design.accent));

        ImageView call = view.findViewById(R.id.call);
        call.setImageTintList(ColorStateList.valueOf(design.accent));
        call.setContentDescription("Call " + p.name);
        call.setVisibility(p.nums.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        call.setOnClickListener(v -> callPerson(p));
    }

    private static void setField(View view, int id, String text) {
        ((TextView) view.findViewById(id)).setText(text);
    }

    private void callPerson(People.Person p) {
        People.Num number = p.pick(store);
        if (number != null) {
            CallHelper.call(this, number.number);
            return;
        }
        String[] choices = new String[p.nums.size()];
        for (int i = 0; i < choices.length; i++) choices[i] = p.nums.get(i).label + "   " + p.nums.get(i).number;
        new AlertDialog.Builder(this).setTitle("Call " + p.name)
                .setItems(choices, (d, which) -> CallHelper.call(this, p.nums.get(which).number))
                .setNegativeButton("Cancel", null).show();
    }

    private void addContact() {
        Intent add = new Intent(ContactsContract.Intents.Insert.ACTION)
                .setType(ContactsContract.RawContacts.CONTENT_TYPE);
        try {
            startActivity(add);
        } catch (ActivityNotFoundException e) {
            toast("This phone has no contacts app that can add a contact.");
        }
    }
}