package com.callertune.app;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.CheckBox;

/** Whether a new ringtone collection starts in random order or in the order listed. */
public class ShuffleDefaultCheckBox extends CheckBox {
    private static final String FILE = "ringtone_prefs";
    private static final String KEY = "shuffleNew";

    public static boolean enabled(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, true);
    }

    public ShuffleDefaultCheckBox(Context context, AttributeSet attributes) {
        super(context, attributes);
        setChecked(enabled(context));
        setOnCheckedChangeListener((box, on) ->
                context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply());
    }
}