package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.util.AttributeSet;
import android.widget.Button;

/** Opens the Privacy and security screen. */
public class SecurityButton extends Button {
    public SecurityButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOnClickListener(v -> getContext().startActivity(new Intent(getContext(), SecurityActivity.class)));
    }
}