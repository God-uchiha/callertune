package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.util.AttributeSet;
import android.widget.Button;

/** Opens the Update screen. */
public class UpdateButton extends Button {
    public UpdateButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOnClickListener(v -> getContext().startActivity(new Intent(getContext(), UpdateActivity.class)));
    }
}