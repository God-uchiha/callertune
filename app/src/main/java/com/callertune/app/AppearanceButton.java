package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.util.AttributeSet;
import android.widget.Button;

/** Opens the Appearance Studio from Settings. */
public class AppearanceButton extends Button {
    public AppearanceButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOnClickListener(v -> getContext().startActivity(new Intent(getContext(), StudioActivity.class)));
    }
}