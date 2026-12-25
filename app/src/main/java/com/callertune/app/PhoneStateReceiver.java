package com.callertune.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;

/** Notices when an incoming call ends, so the next ringtone can be chosen. It hears no audio. */
public class PhoneStateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) return;
        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        RingLog log = new RingLog(context);
        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            // The number only arrives if the phone also allowed call log access.
            log.ringing(intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER));
        } else if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
            String number = log.takeEnded();
            if (number == null || !RotateCheckBox.enabled(context)) return;
            PendingResult pending = goAsync();
            Context app = context.getApplicationContext();
            new Thread(() -> {
                try {
                    Rotator.afterCall(app, number);
                } catch (RuntimeException e) {
                    android.util.Log.e("CallerTune", "Ringtone rotation failed", e);
                } finally {
                    pending.finish();
                }
            }).start();
        }
    }
}