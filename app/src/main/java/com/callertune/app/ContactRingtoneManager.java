package com.callertune.app;

import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.ContactsContract.Contacts;
import android.text.TextUtils;

/** Writes Contacts.CUSTOM_RINGTONE and reads it back before reporting success. */
public class ContactRingtoneManager {
    private final Context context;
    private final ContactManager contacts;
    private final PreferencesManager prefs;

    public ContactRingtoneManager(Context context) {
        this.context = context.getApplicationContext();
        contacts = new ContactManager(context);
        prefs = new PreferencesManager(context);
    }

    /** Returns null on verified success, otherwise a message for the user. */
    public String assign(Contact target, AudioTrack track) {
        try {
            Contact now = contacts.find(target.lookupKey, target.id);
            if (now == null) return "This contact no longer exists.";
            if (!AudioPickerManager.isReadable(context, track.uri)) {
                return "The audio file is missing. Import it again.";
            }
            Assignment old = prefs.getAssignment(now.lookupKey);
            // Keep the ringtone the contact had before CallerTune first touched it.
            String original = old != null ? old.originalRingtone : now.ringtone;
            String error = write(now, track.uri.toString());
            if (error != null) return error;
            prefs.saveAssignment(new Assignment(now.lookupKey, now.id, now.name,
                    track.uri.toString(), track.name, original, System.currentTimeMillis()));
            return null;
        } catch (SecurityException e) {
            return "Contacts permission is missing.";
        } catch (RuntimeException e) {
            return "Could not save the ringtone: " + e.getMessage();
        }
    }

    /** Puts back the ringtone used before CallerTune, or the phone default. */
    public String restore(Contact target) {
        try {
            Contact now = contacts.find(target.lookupKey, target.id);
            if (now == null) {
                prefs.removeAssignment(target.lookupKey);
                return "This contact no longer exists.";
            }
            Assignment old = prefs.getAssignment(now.lookupKey);
            String error = write(now, old == null ? null : old.originalRingtone);
            if (error != null) return error;
            prefs.removeAssignment(target.lookupKey);
            prefs.removeAssignment(now.lookupKey);
            return null;
        } catch (SecurityException e) {
            return "Contacts permission is missing.";
        } catch (RuntimeException e) {
            return "Could not restore the ringtone: " + e.getMessage();
        }
    }

    /** Clears the contact's own ringtone, so Android plays the phone default. */
    public String useDefault(Contact target) {
        try {
            Contact now = contacts.find(target.lookupKey, target.id);
            if (now == null) return "This contact no longer exists.";
            String error = write(now, null);
            if (error != null) return error;
            prefs.removeAssignment(target.lookupKey);
            prefs.removeAssignment(now.lookupKey);
            return null;
        } catch (SecurityException e) {
            return "Contacts permission is missing.";
        } catch (RuntimeException e) {
            return "Could not restore the default: " + e.getMessage();
        }
    }

    private String write(Contact contact, String value) {
        Uri uri = ContentUris.withAppendedId(Contacts.CONTENT_URI, contact.id);
        ContentValues values = new ContentValues();
        if (value == null) values.putNull(Contacts.CUSTOM_RINGTONE);
        else values.put(Contacts.CUSTOM_RINGTONE, value);
        if (context.getContentResolver().update(uri, values, null, null) < 1) {
            return "This contact's account did not accept a ringtone. Try saving a copy of the "
                    + "contact to the phone or your Google account.";
        }
        Contact saved = contacts.find(contact.lookupKey, contact.id);
        if (saved == null || !TextUtils.equals(saved.ringtone, value)) {
            return "Android did not keep the change. This contact or phone may not support "
                    + "per-contact ringtones.";
        }
        return null;
    }
}