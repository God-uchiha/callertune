package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.util.AttributeSet;
import android.widget.Button;

/** Opens the SIP calling screen. */
public class SipButton extends Button {
    public SipButton(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOnClickListener(v -> getContext().startActivity(new Intent(getContext(), SipActivity.class)));
    }
}