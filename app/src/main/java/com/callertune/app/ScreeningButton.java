package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.util.AttributeSet;
import android.widget.Button;

/** The Home button for Call Screening. */
public class ScreeningButton extends Button {
    public ScreeningButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOnClickListener(v -> getContext().startActivity(new Intent(getContext(), ScreeningActivity.class)));
    }
}