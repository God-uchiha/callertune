package com.callertune.app;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.Contacts;
import android.util.LongSparseArray;

import java.util.ArrayList;
import java.util.List;

/** Reads real contacts with every number, its label (Mobile, Home, Work) and favourite state. */
public final class People {
    private People() {
    }

    public static class Num {
        public String number;
        public String label;
        public String digits;
        /** True when Android marks it as the contact's default number. */
        public boolean systemDefault;
    }

    public static class Person extends Contact {
        public boolean starred;
        public final List<Num> nums = new ArrayList<>();

        /** The number to call without asking, or null when the person must choose. */
        public Num pick(PhoneStore store) {
            if (nums.isEmpty()) return null;
            String chosen = store.preferred(lookupKey);
            if (chosen != null) {
                for (Num n : nums) {
                    if (n.digits.equals(chosen)) return n;
                }
            }
            for (Num n : nums) {
                if (n.systemDefault) return n;
            }
            return nums.size() == 1 ? nums.get(0) : null;
        }
    }

    /** Every contact. Call off the main thread. Needs READ_CONTACTS. */
    public static List<Person> load(Context context) {
        return query(context, null);
    }

    /** One contact again, even if Android changed its ID. Null if it was deleted. */
    public static Person find(Context context, String lookupKey, long lastId) {
        if (lookupKey == null) return null;
        Uri current = Contacts.lookupContact(context.getContentResolver(),
                Contacts.getLookupUri(lastId, lookupKey));
        if (current == null) return null;
        List<Person> one = query(context, ContentUris.parseId(current));
        return one.isEmpty() ? null : one.get(0);
    }

    private static List<Person> query(Context context, Long only) {
        Context app = context.getApplicationContext();
        List<Person> list = new ArrayList<>();
        LongSparseArray<Person> byId = new LongSparseArray<>();
        try (Cursor c = app.getContentResolver().query(Contacts.CONTENT_URI,
                new String[]{Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY,
                        Contacts.PHOTO_THUMBNAIL_URI, Contacts.CUSTOM_RINGTONE, Contacts.STARRED},
                only == null ? null : Contacts._ID + "=?",
                only == null ? null : new String[]{String.valueOf(only)},
                only == null ? Contacts.DISPLAY_NAME_PRIMARY + " COLLATE LOCALIZED ASC" : null)) {
            if (c == null) throw new IllegalStateException("The contacts provider did not respond.");
            while (c.moveToNext()) {
                Person p = new Person();
                p.id = c.getLong(0);
                p.lookupKey = c.getString(1);
                p.name = c.getString(2) == null ? "Unnamed contact" : c.getString(2);
                p.photoUri = c.getString(3);
                p.ringtone = c.getString(4);
                p.starred = c.getInt(5) == 1;
                list.add(p);
                byId.put(p.id, p);
            }
        }
        try (Cursor c = app.getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.CONTACT_ID, Phone.NUMBER, Phone.TYPE, Phone.LABEL, Phone.IS_SUPER_PRIMARY},
                only == null ? null : Phone.CONTACT_ID + "=?",
                only == null ? null : new String[]{String.valueOf(only)}, null)) {
            while (c != null && c.moveToNext()) {
                Person p = byId.get(c.getLong(0));
                String number = c.getString(1);
                if (p == null || number == null) continue;
                String digits = Numbers.digits(number);
                boolean seen = false;
                for (Num n : p.nums) {
                    if (n.digits.equals(digits)) seen = true;
                }
                if (seen) continue;
                Num n = new Num();
                n.number = number;
                n.digits = digits;
                n.label = Phone.getTypeLabel(app.getResources(), c.getInt(2), c.getString(3)).toString();
                n.systemDefault = c.getInt(4) != 0;
                p.nums.add(n);
                p.numbers.add(number);
            }
        }
        for (Person p : list) p.prepareSearch();
        return list;
    }
}