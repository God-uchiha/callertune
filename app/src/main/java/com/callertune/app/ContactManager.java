package com.callertune.app;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.Contacts;
import android.util.LongSparseArray;

import java.util.ArrayList;
import java.util.List;

/** Reads real contacts. Call off the main thread. Needs READ_CONTACTS. */
public class ContactManager {
    private static final String[] PROJECTION = {
            Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY,
            Contacts.PHOTO_THUMBNAIL_URI, Contacts.CUSTOM_RINGTONE};

    private final Context context;

    public ContactManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<Contact> loadAll() {
        List<Contact> list = new ArrayList<>();
        LongSparseArray<Contact> byId = new LongSparseArray<>();
        try (Cursor c = context.getContentResolver().query(Contacts.CONTENT_URI, PROJECTION,
                null, null, Contacts.DISPLAY_NAME_PRIMARY + " COLLATE LOCALIZED ASC")) {
            if (c == null) throw new IllegalStateException("The contacts provider did not respond.");
            while (c.moveToNext()) {
                Contact contact = read(c);
                list.add(contact);
                byId.put(contact.id, contact);
            }
        }
        try (Cursor c = context.getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.CONTACT_ID, Phone.NUMBER}, null, null, null)) {
            while (c != null && c.moveToNext()) {
                addNumber(byId.get(c.getLong(0)), c.getString(1));
            }
        }
        for (Contact contact : list) contact.prepareSearch();
        return list;
    }

    /** Finds a contact again even if Android has changed its ID. Returns null if it was deleted. */
    public Contact find(String lookupKey, long lastId) {
        if (lookupKey == null) return null;
        Uri current = Contacts.lookupContact(context.getContentResolver(),
                Contacts.getLookupUri(lastId, lookupKey));
        if (current == null) return null;
        Contact contact;
        try (Cursor c = context.getContentResolver().query(current, PROJECTION, null, null, null)) {
            if (c == null || !c.moveToFirst()) return null;
            contact = read(c);
        }
        try (Cursor c = context.getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.NUMBER}, Phone.CONTACT_ID + "=?",
                new String[]{String.valueOf(contact.id)}, null)) {
            while (c != null && c.moveToNext()) {
                addNumber(contact, c.getString(0));
            }
        }
        return contact;
    }

    private static Contact read(Cursor c) {
        Contact contact = new Contact();
        contact.id = c.getLong(0);
        contact.lookupKey = c.getString(1);
        contact.name = c.getString(2) == null ? "Unnamed contact" : c.getString(2);
        contact.photoUri = c.getString(3);
        contact.ringtone = c.getString(4);
        return contact;
    }

    private static void addNumber(Contact contact, String number) {
        if (contact == null || number == null) return;
        String key = number.replaceAll("[^0-9+]", "");
        for (String existing : contact.numbers) {
            if (existing.replaceAll("[^0-9+]", "").equals(key)) return;
        }
        contact.numbers.add(number);
    }
}