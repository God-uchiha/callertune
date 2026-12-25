package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;

/** The phone-app choices CallerTune remembers, such as each person's preferred number. */
public final class PhoneStore {
    private final SharedPreferences p;

    public PhoneStore(Context context) {
        p = context.getApplicationContext().getSharedPreferences("phone", Context.MODE_PRIVATE);
    }

    /** The digits of the number chosen for this contact, or null. */
    public String preferred(String lookupKey) {
        return p.getString("pref_" + lookupKey, null);
    }

    public void setPreferred(String lookupKey, String digits) {
        p.edit().putString("pref_" + lookupKey, digits).apply();
    }
}