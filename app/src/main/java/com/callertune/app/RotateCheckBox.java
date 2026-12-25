package com.callertune.app;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.CheckBox;

/** The master switch for changing a contact's ringtone after each call. */
public class RotateCheckBox extends CheckBox {
    private static final String FILE = "ringtone_prefs";
    private static final String KEY = "rotate";

    public static boolean enabled(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, true);
    }

    public RotateCheckBox(Context context, AttributeSet attributes) {
        super(context, attributes);
        setChecked(enabled(context));
        setOnCheckedChangeListener((box, on) ->
                context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply());
    }
}