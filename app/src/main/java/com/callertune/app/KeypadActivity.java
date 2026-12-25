package com.callertune.app;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Keypad tab: type a number, see matching contacts, paste, and call on the chosen SIM. */
public class KeypadActivity extends BaseActivity {
    private static final String[][] KEYS = {{"1", ""}, {"2", "ABC"}, {"3", "DEF"}, {"4", "GHI"},
            {"5", "JKL"}, {"6", "MNO"}, {"7", "PQRS"}, {"8", "TUV"}, {"9", "WXYZ"},
            {"*", ""}, {"0", "+"}, {"#", ""}};
    private static final int MAX_LENGTH = 32;
    private static final int MAX_MATCHES = 4;

    private final StringBuilder number = new StringBuilder();
    private final List<People.Person> people = new ArrayList<>();
    private PhoneStore store;
    private TextView display;
    private LinearLayout matches;
    private View delete;

    private static final class Hit {
        People.Person person;
        People.Num num;
        int score;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_keypad);
        store = new PhoneStore(this);
        display = findViewById(R.id.display);
        matches = findViewById(R.id.matches);
        delete = findViewById(R.id.delete);
        if (state != null && state.getString("number") != null) number.append(state.getString("number"));
        else readDialLink(getIntent());

        Design design = Design.of(this);
        buildPad(design);
        ((ImageView) findViewById(R.id.paste)).setImageTintList(ColorStateList.valueOf(design.muted));
        ((ImageView) delete).setImageTintList(ColorStateList.valueOf(design.muted));
        findViewById(R.id.paste).setOnClickListener(v -> paste());
        delete.setOnClickListener(v -> {
            if (number.length() > 0) number.deleteCharAt(number.length() - 1);
            update();
        });
        delete.setOnLongClickListener(v -> {
            number.setLength(0);
            update();
            return true;
        });

        ImageView call = findViewById(R.id.callBtn);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(design.accent);
        call.setBackground(disc);
        call.setImageTintList(ColorStateList.valueOf(design.onAccent));
        call.setTag(R.id.design_done, true);
        call.setOnClickListener(v -> CallHelper.call(this, number.toString()));
        update();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("number", number.toString());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readDialLink(intent);
        update();
    }

    /**
     * A phone number tapped in another app arrives here as a tel: link. It only fills in the
     * display; the person still has to press Call.
     */
    private void readDialLink(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_DIAL.equals(action) && !Intent.ACTION_VIEW.equals(action)) return;
        Uri data = intent.getData();
        if (data == null || !"tel".equals(data.getScheme())) return;
        String cleaned = CallHelper.clean(data.getSchemeSpecificPart());
        if (cleaned.length() > MAX_LENGTH) cleaned = cleaned.substring(0, MAX_LENGTH);
        number.setLength(0);
        number.append(cleaned);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        if (PermissionManager.canRead(this)) {
            runAsync(() -> People.load(this), loaded -> {
                people.clear();
                people.addAll(loaded);
                showMatches();
            });
        } else {
            people.clear();
            showMatches();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (CallHelper.onResult(this, code, permissions, results)) return;
        if (code == PermissionManager.REQUEST_READ) reload();
    }

    // ---- keys ----

    private void buildPad(Design design) {
        LinearLayout pad = findViewById(R.id.pad);
        float dp = getResources().getDisplayMetrics().density;
        int gap = Math.round(4 * dp);
        for (int row = 0; row < 4; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setTag(R.id.design_done, true);
            for (int col = 0; col < 3; col++) {
                String[] k = KEYS[row * 3 + col];
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Math.round(56 * dp), 1f);
                params.setMargins(gap, gap, gap, gap);
                line.addView(key(k[0], k[1], design, dp), params);
            }
            pad.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private View key(String digit, String letters, Design design, float dp) {
        LinearLayout key = new LinearLayout(this);
        key.setOrientation(LinearLayout.VERTICAL);
        key.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(design.surface);
        shape.setCornerRadius(Math.min(design.radiusDp, 28) * dp);
        key.setBackground(new RippleDrawable(ColorStateList.valueOf((design.accent & 0x00FFFFFF) | 0x44000000),
                shape, null));
        key.setClickable(true);
        key.setFocusable(true);
        key.setTag(R.id.design_done, true);
        key.setContentDescription("*".equals(digit) ? "Star" : "#".equals(digit) ? "Pound"
                : digit + (letters.isEmpty() || "0".equals(digit) ? "" : ", " + letters));

        TextView big = new TextView(this);
        big.setText(digit);
        big.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        big.setTextColor(design.ink);
        big.setGravity(Gravity.CENTER);
        big.setTag(R.id.design_done, true);
        big.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        key.addView(big);

        if (!letters.isEmpty()) {
            TextView small = new TextView(this);
            small.setText(letters);
            small.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            small.setTextColor(design.muted);
            small.setGravity(Gravity.CENTER);
            small.setTag(R.id.design_done, true);
            small.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            key.addView(small);
        }

        key.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            type(digit);
        });
        if ("0".equals(digit)) {
            key.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                type("+");
                return true;
            });
        }
        return key;
    }

    private void type(String text) {
        if (number.length() >= MAX_LENGTH) {
            toast("That is the longest number the keypad takes.");
            return;
        }
        number.append(text);
        update();
    }

    private void paste() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = clipboard == null ? null : clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0 || clip.getItemAt(0).coerceToText(this) == null) {
            toast("There is nothing to paste.");
            return;
        }
        String cleaned = CallHelper.clean(clip.getItemAt(0).coerceToText(this).toString());
        if (cleaned.isEmpty()) {
            toast("The copied text has no phone number in it.");
            return;
        }
        if (cleaned.length() > MAX_LENGTH) {
            cleaned = cleaned.substring(0, MAX_LENGTH);
            toast("The number was cut to " + MAX_LENGTH + " characters.");
        }
        number.setLength(0);
        number.append(cleaned);
        update();
    }

    private void update() {
        display.setText(number.toString());
        display.setTextSize(TypedValue.COMPLEX_UNIT_SP, number.length() > 14 ? 24 : 34);
        delete.setVisibility(number.length() > 0 ? View.VISIBLE : View.INVISIBLE);
        showMatches();
    }

    // ---- matching contacts while typing ----

    private static int t9(char c) {
        if (c >= 'a' && c <= 'c') return 2;
        if (c >= 'd' && c <= 'f') return 3;
        if (c >= 'g' && c <= 'i') return 4;
        if (c >= 'j' && c <= 'l') return 5;
        if (c >= 'm' && c <= 'o') return 6;
        if (c >= 'p' && c <= 's') return 7;
        if (c >= 't' && c <= 'v') return 8;
        if (c >= 'w' && c <= 'z') return 9;
        return 0;
    }

    private static boolean nameMatches(String name, String digits) {
        StringBuilder keys = new StringBuilder();
        for (char c : name.toLowerCase(Locale.US).toCharArray()) {
            int d = t9(c);
            if (d > 0) keys.append(d);
        }
        return keys.indexOf(digits) >= 0;
    }

    private List<Hit> find(String digits) {
        List<Hit> hits = new ArrayList<>();
        for (People.Person p : people) {
            if (p.nums.isEmpty()) continue;
            Hit hit = null;
            for (People.Num n : p.nums) {
                int score = n.digits.equals(digits) ? 0 : n.digits.startsWith(digits) ? 1
                        : n.digits.endsWith(digits) ? 2 : n.digits.contains(digits) ? 3 : -1;
                if (score >= 0 && (hit == null || score < hit.score)) {
                    hit = new Hit();
                    hit.person = p;
                    hit.num = n;
                    hit.score = score;
                }
            }
            if (hit == null && nameMatches(p.name, digits)) {
                hit = new Hit();
                hit.person = p;
                hit.num = p.pick(store) != null ? p.pick(store) : p.nums.get(0);
                hit.score = 4;
            }
            if (hit != null) hits.add(hit);
        }
        hits.sort((a, b) -> Integer.compare(a.score, b.score));
        return hits;
    }

    private void showMatches() {
        matches.removeAllViews();
        Design design = Design.of(this);
        if (!PermissionManager.canRead(this)) {
            note("Allow Contacts to see matching names while you type. Tap here to allow it.", design)
                    .setOnClickListener(v -> PermissionManager.requestRead(this));
            return;
        }
        String typed = number.toString();
        if (typed.isEmpty() || typed.indexOf('*') >= 0 || typed.indexOf('#') >= 0) return;
        String digits = Numbers.digits(typed);
        if (digits.isEmpty()) return;

        List<Hit> hits = find(digits);
        for (int i = 0; i < hits.size() && i < MAX_MATCHES; i++) matches.addView(matchRow(hits.get(i), design));
        if (hits.size() > MAX_MATCHES) {
            note("+" + (hits.size() - MAX_MATCHES) + " more matches. Keep typing to narrow them down.", design);
        } else if (hits.isEmpty() && digits.length() >= 3) {
            TextView add = note("No saved contact matches. Tap to add " + typed + " to your contacts.", design);
            add.setTextColor(design.accent);
            add.setOnClickListener(v -> addContact(typed));
        }
    }

    private TextView note(String text, Design design) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setTextColor(design.muted);
        view.setGravity(Gravity.CENTER);
        int pad = Math.round(10 * getResources().getDisplayMetrics().density);
        view.setPadding(0, pad, 0, pad);
        view.setTag(R.id.design_done, true);
        matches.addView(view);
        return view;
    }

    private View matchRow(Hit hit, Design design) {
        View row = getLayoutInflater().inflate(R.layout.item_phone_contact, matches, false);
        Design.apply(row);
        ContactRow.avatar(row.findViewById(R.id.photo), row.findViewById(R.id.initial), hit.person);
        ((TextView) row.findViewById(R.id.name)).setText(hit.person.name);
        ((TextView) row.findViewById(R.id.number)).setText(hit.num.label + " · " + hit.num.number);
        row.findViewById(R.id.mark).setVisibility(View.GONE);
        row.findViewById(R.id.star).setVisibility(View.GONE);
        ImageView call = row.findViewById(R.id.call);
        call.setImageTintList(ColorStateList.valueOf(design.accent));
        call.setContentDescription("Call " + hit.person.name);
        call.setOnClickListener(v -> CallHelper.call(this, hit.num.number));
        // Tapping the row puts that number in the display, so it can be checked before calling.
        row.setOnClickListener(v -> {
            number.setLength(0);
            String full = CallHelper.clean(hit.num.number);
            number.append(full.length() > MAX_LENGTH ? full.substring(0, MAX_LENGTH) : full);
            update();
        });
        return row;
    }

    private void addContact(String typed) {
        Intent add = new Intent(ContactsContract.Intents.Insert.ACTION)
                .setType(ContactsContract.RawContacts.CONTENT_TYPE)
                .putExtra(ContactsContract.Intents.Insert.PHONE, typed);
        try {
            startActivity(add);
        } catch (ActivityNotFoundException e) {
            toast("This phone has no contacts app that can add a contact.");
        }
    }
}