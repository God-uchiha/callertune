package com.callertune.app;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.util.AttributeSet;
import android.widget.Button;

/** On the contact screen: opens that contact's ringtone collection. */
public class CollectionButton extends Button {
    public CollectionButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOnClickListener(v -> {
            Context c = getContext();
            while (c instanceof ContextWrapper && !(c instanceof Activity)) c = ((ContextWrapper) c).getBaseContext();
            if (!(c instanceof Activity)) return;
            Intent from = ((Activity) c).getIntent();
            c.startActivity(new Intent(c, CollectionActivity.class)
                    .putExtra("key", from.getStringExtra("key")).putExtra("id", from.getLongExtra("id", -1)));
        });
    }
}