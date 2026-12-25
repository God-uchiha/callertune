package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.util.AttributeSet;
import android.widget.Button;

/** The Home button for My Caller Tunes. */
public class TunesButton extends Button {
    public TunesButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOnClickListener(v -> getContext().startActivity(new Intent(getContext(), TunesActivity.class)));
    }
}