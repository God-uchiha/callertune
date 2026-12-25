package com.callertune.app;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The Recents tab: the phone's call history, with a return-call button on every row. */
public class RecentsActivity extends BaseActivity {
    private static final int RED = 0xFFE5534B;

    private final List<CallLogReader.Entry> all = new ArrayList<>();
    private final List<CallLogReader.Entry> shown = new ArrayList<>();
    private boolean missedOnly;
    private boolean blocked;
    private boolean loaded;
    private TextView filterAll;
    private TextView filterMissed;
    private TextView empty;
    private Button allow;
    private Button phoneLog;

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() {
            return shown.size();
        }

        public Object getItem(int position) {
            return shown.get(position);
        }

        public long getItemId(int position) {
            return position;
        }

        public View getView(int position, View view, ViewGroup parent) {
            if (view == null) {
                view = getLayoutInflater().inflate(R.layout.item_recent, parent, false);
                Design.apply(view);
            }
            bind(view, shown.get(position));
            return view;
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_recents);
        filterAll = findViewById(R.id.filterAll);
        filterMissed = findViewById(R.id.filterMissed);
        empty = findViewById(R.id.empty);
        allow = findViewById(R.id.allow);
        phoneLog = findViewById(R.id.phoneLog);
        ListView list = findViewById(R.id.list);
        list.setEmptyView(findViewById(R.id.emptyBox));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> options(shown.get(position)));
        filterAll.setOnClickListener(v -> setMissedOnly(false));
        filterMissed.setOnClickListener(v -> setMissedOnly(true));
        allow.setOnClickListener(v -> {
            if (blocked) PermissionManager.openAppSettings(this);
            else CallLogReader.request(this);
        });
        phoneLog.setOnClickListener(v -> openPhoneLog());
        styleFilters();
        if (state != null) missedOnly = state.getBoolean("missed");
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("missed", missedOnly);
    }

    @Override
    protected void onResume() {
        super.onResume();
        styleFilters();
        if (CallLogReader.canRead(this)) {
            blocked = false;
            load();
        } else {
            all.clear();
            loaded = false;
            refresh();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (CallHelper.onResult(this, code, permissions, results)) return;
        if (code == PermissionManager.REQUEST_READ) return;
        if (code == CallLogReader.REQUEST) {
            if (CallLogReader.canRead(this)) {
                load();
            } else {
                // After "don't ask again" Android no longer shows the question, so send them to settings.
                blocked = !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG);
                toast("Recents cannot show your calls without permission to read the call history.");
                refresh();
            }
        }
    }

    private void load() {
        runAsync(() -> CallLogReader.recent(this, 300), entries -> {
            all.clear();
            all.addAll(entries);
            loaded = true;
            refresh();
        });
    }

    private void setMissedOnly(boolean value) {
        missedOnly = value;
        styleFilters();
        refresh();
    }

    private void refresh() {
        boolean can = CallLogReader.canRead(this);
        shown.clear();
        for (CallLogReader.Entry e : all) {
            if (!missedOnly || e.type == CallLog.Calls.MISSED_TYPE) shown.add(e);
        }
        findViewById(R.id.filters).setVisibility(can ? View.VISIBLE : View.GONE);
        allow.setVisibility(can ? View.GONE : View.VISIBLE);
        phoneLog.setVisibility(can ? View.GONE : View.VISIBLE);
        if (!can) {
            allow.setText(blocked ? "Open app settings" : "Allow call history");
            empty.setText("To show your recent calls, CallerTune needs permission to read the call history. "
                    + "It is shown only on this screen. CallerTune does not save it or send it anywhere."
                    + (blocked ? "\n\nAndroid will not ask again, so turn it on in the app settings: "
                    + "Permissions, then Call logs." : ""));
        } else if (!loaded) {
            empty.setText("Loading calls…");
        } else {
            empty.setText(missedOnly ? "No missed calls." : "No calls yet.");
        }
        adapter.notifyDataSetChanged();
    }

    private void styleFilters() {
        Design design = Design.of(this);
        paint(filterAll, !missedOnly, design);
        paint(filterMissed, missedOnly, design);
    }

    private void paint(TextView chip, boolean selected, Design design) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(40 * getResources().getDisplayMetrics().density);
        shape.setColor(selected ? design.accent : design.surface);
        chip.setBackground(shape);
        chip.setTextColor(selected ? design.onAccent : design.ink);
        chip.setTag(R.id.design_done, true);
        chip.setSelected(selected);
    }

    private void bind(View view, CallLogReader.Entry e) {
        Design design = Design.of(this);
        boolean missed = e.type == CallLog.Calls.MISSED_TYPE;
        ImageView dir = view.findViewById(R.id.dir);
        int icon = e.type == CallLog.Calls.OUTGOING_TYPE ? R.drawable.ic_call_made
                : missed ? R.drawable.ic_call_missed : R.drawable.ic_call_received;
        dir.setImageResource(icon);
        dir.setImageTintList(ColorStateList.valueOf(missed ? RED : design.muted));
        TextView name = view.findViewById(R.id.name);
        name.setText(e.title() + (e.count > 1 ? " (" + e.count + ")" : ""));
        name.setTextColor(missed ? RED : design.ink);
        ((TextView) view.findViewById(R.id.sub)).setText(CallLogReader.describe(this, e));
        ImageView call = view.findViewById(R.id.call);
        call.setImageTintList(ColorStateList.valueOf(design.accent));
        call.setContentDescription("Call back " + e.title());
        call.setVisibility(e.isPrivate() ? View.INVISIBLE : View.VISIBLE);
        call.setOnClickListener(v -> CallHelper.call(this, e.number));
    }

    private void options(CallLogReader.Entry e) {
        if (e.isPrivate()) {
            toast("This was a private number, so there is nothing to call back.");
            return;
        }
        String[] labels = {"Call back", "Message", "Open contact", "Copy number"};
        new AlertDialog.Builder(this).setTitle(e.title())
                .setItems(labels, (d, which) -> {
                    if (which == 0) CallHelper.call(this, e.number);
                    else if (which == 1) message(e.number);
                    else if (which == 2) openContact(e.number);
                    else copy(e.number);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void message(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", CallHelper.clean(number), null)));
        } catch (ActivityNotFoundException e) {
            toast("This phone has no messaging app.");
        }
    }

    private void copy(String number) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            toast("Could not copy the number.");
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Phone number", number));
        toast("Number copied.");
    }

    private void openContact(String number) {
        if (!PermissionManager.canRead(this)) {
            toast("Allow Contacts permission to open a contact.");
            PermissionManager.requestRead(this);
            return;
        }
        runAsync(() -> {
            Uri lookup = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
            try (android.database.Cursor c = getContentResolver().query(lookup,
                    new String[]{ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.LOOKUP_KEY},
                    null, null, null)) {
                if (c != null && c.moveToFirst() && c.getString(1) != null) {
                    Contact found = new Contact();
                    found.id = c.getLong(0);
                    found.lookupKey = c.getString(1);
                    return found;
                }
            } catch (SecurityException e) {
                android.util.Log.w("CallerTune", "Contact lookup was not allowed", e);
            }
            return null;
        }, found -> {
            if (found == null) {
                toast("This number is not saved in your contacts.");
                return;
            }
            open(PhoneContactActivity.intent(this, found));
        });
    }

    private void openPhoneLog() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW).setType(CallLog.Calls.CONTENT_TYPE));
        } catch (ActivityNotFoundException e) {
            toast("This phone's dialer does not let other apps open its call history.");
        }
    }
}