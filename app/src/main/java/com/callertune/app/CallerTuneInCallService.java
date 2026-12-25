package com.callertune.app;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;

/**
 * Android's call system tells this service about every call once CallerTune is the phone app.
 * It does not hear or record call audio. Android keeps playing the ringtone, so contact ringtones still apply.
 */
public class CallerTuneInCallService extends InCallService {
    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        CallsHub.attach(this);
        CallsHub.add(this, call);
        boolean ringing = call.getState() == Call.STATE_RINGING;
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        // A ringing call reaches the person through the notification's full-screen alert. Without
        // notification permission that alert cannot show, so the call screen opens itself.
        if (!ringing || manager == null || !manager.areNotificationsEnabled()) {
            startActivity(new Intent(this, InCallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        CallerInfo.find(this, CallsHub.number(call), info -> CallNotifier.refresh(this));
    }

    @Override
    public void onCallAudioStateChanged(CallAudioState audioState) {
        super.onCallAudioStateChanged(audioState);
        CallsHub.refresh();
    }

    @Override
    public void onDestroy() {
        CallsHub.detach(this);
        super.onDestroy();
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        CallsHub.remove(call);
    }
}