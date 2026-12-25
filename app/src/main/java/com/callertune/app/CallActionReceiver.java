package com.callertune.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telecom.Call;

/** Handles the Decline and End buttons of the call notification. */
public class CallActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Call call = CallsHub.top();
        if (call == null || intent.getAction() == null) return;
        if (CallNotifier.ACTION_DECLINE.equals(intent.getAction()) && call.getState() == Call.STATE_RINGING) {
            CallsHub.decline(call);
        } else if (CallNotifier.ACTION_END.equals(intent.getAction())) {
            CallsHub.end(call);
        }
    }
}