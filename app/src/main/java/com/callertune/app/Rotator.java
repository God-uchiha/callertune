package com.callertune.app;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.PhoneLookup;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Picks the next track of a contact's collection and writes it to the contact. */
public class Rotator {
    private static final Random RANDOM = new Random();

    /** The track to use next, or null when no track can be read. */
    public static CollectionStore.Item next(Context context, CollectionStore.Collection c) {
        List<Integer> usable = new ArrayList<>();
        for (int i = 0; i < c.items.size(); i++) {
            if (AudioPickerManager.isReadable(context, Uri.parse(c.items.get(i).uri))) usable.add(i);
        }
        if (usable.isEmpty()) return null;
        if (usable.size() == 1) return c.items.get(usable.get(0));
        int now = c.indexOfCurrent();
        if (c.shuffle) {
            List<Integer> others = new ArrayList<>(usable);
            others.remove(Integer.valueOf(now));
            return c.items.get(others.get(RANDOM.nextInt(others.size())));
        }
        for (int step = 1; step <= c.items.size(); step++) {
            int index = (now + step) % c.items.size();
            if (usable.contains(index)) return c.items.get(index);
        }
        return null;
    }

    /** The track now set if it can still be read, otherwise the first readable one. */
    public static CollectionStore.Item forNow(Context context, CollectionStore.Collection c) {
        int now = c.indexOfCurrent();
        if (now >= 0 && AudioPickerManager.isReadable(context, Uri.parse(c.items.get(now).uri))) {
            return c.items.get(now);
        }
        for (CollectionStore.Item item : c.items) {
            if (AudioPickerManager.isReadable(context, Uri.parse(item.uri))) return item;
        }
        return null;
    }

    /** Writes the track to the contact and reads it back. Returns null on success, else a message. */
    public static String apply(Context context, CollectionStore store, CollectionStore.Collection c,
                               CollectionStore.Item item) {
        if (item == null) return "None of the audio files in this collection can be read. Add them again.";
        Contact contact = new ContactManager(context).find(c.key, c.contactId);
        if (contact == null) return "This contact no longer exists.";
        String error = new ContactRingtoneManager(context).assign(contact,
                new AudioTrack(Uri.parse(item.uri), item.name, item.duration));
        if (error == null) {
            c.current = item.uri;
            c.lastError = "";
        } else {
            c.lastError = error;
        }
        store.save(c);
        return error;
    }

    /** Called when a call has ended. Chooses the track for that caller's next call. */
    public static void afterCall(Context context, String number) {
        if (!PermissionManager.canRead(context) || !PermissionManager.canWrite(context)) {
            Log.w("CallerTune", "Cannot change ringtones without the contacts permissions");
            return;
        }
        CollectionStore store = new CollectionStore(context);
        if (number != null && !number.isEmpty()) {
            String key = keyFor(context, store, number);
            if (key != null) rotate(context, store, key);
            return;
        }
        // The caller is unknown to us, so only shuffle collections can change safely.
        for (String key : store.keys()) {
            CollectionStore.Collection c = store.get(key);
            if (c != null && c.shuffle) rotate(context, store, key);
        }
    }

    private static void rotate(Context context, CollectionStore store, String key) {
        CollectionStore.Collection c = store.get(key);
        if (c == null || c.items.isEmpty()) return;
        String error = apply(context, store, c, next(context, c));
        if (error != null) Log.w("CallerTune", "Ringtone change failed: " + error);
    }

    private static String keyFor(Context context, CollectionStore store, String number) {
        Uri lookup = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor cursor = context.getContentResolver().query(lookup,
                new String[]{PhoneLookup.LOOKUP_KEY}, null, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                String key = cursor.getString(0);
                if (key != null && store.get(key) != null) return key;
            }
        } catch (RuntimeException e) {
            Log.w("CallerTune", "Caller lookup failed", e);
        }
        return null;
    }
}