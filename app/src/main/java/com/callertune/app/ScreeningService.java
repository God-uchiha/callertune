package com.callertune.app;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract.PhoneLookup;
import android.telecom.Call;
import android.telecom.CallScreeningService;
import android.util.Log;

/**
 * Decides whether an incoming call rings. It never answers a call or hears any audio.
 * Android binds it only after the person makes CallerTune the call screening app.
 */
public class ScreeningService extends CallScreeningService {
    @Override
    public void onScreenCall(Call.Details details) {
        CallResponse.Builder response = new CallResponse.Builder();
        if (Build.VERSION.SDK_INT < 29 || details.getCallDirection() != Call.Details.DIRECTION_INCOMING) {
            respondToCall(details, response.build());
            return;
        }
        screen(details, response);
    }

    @TargetApi(29)
    private void screen(Call.Details details, CallResponse.Builder response) {
        ScreenStore store = new ScreenStore(this);
        Uri handle = details.getHandle();
        String number = handle == null ? "" : handle.getSchemeSpecificPart();
        if (number == null) number = "";
        new RingLog(this).heard(number);

        boolean blocked = store.isBlocked(number);
        if (!blocked && isContact(number)) {
            respondToCall(details, response.build());
            return;
        }
        int action = blocked ? ScreenStore.REJECT : store.unknownAction();
        if (action == ScreenStore.REJECT) {
            response.setDisallowCall(true).setRejectCall(true).setSkipNotification(blocked);
        } else if (action == ScreenStore.SILENCE) {
            response.setSilenceCall(true);
        }
        respondToCall(details, response.build());

        String what = blocked ? "Blocked" : action == ScreenStore.REJECT ? "Rejected"
                : action == ScreenStore.SILENCE ? "Silenced" : "Rang";
        store.record(number, what);
        if (!blocked) tell(number.isEmpty() ? "Hidden number" : number, what);
    }

    /** If in doubt the call is treated as a contact, so it is not blocked by mistake. */
    private boolean isContact(String number) {
        // Without this permission Android only sends numbers that are not in contacts.
        if (number.isEmpty() || !PermissionManager.canRead(this)) return false;
        Uri lookup = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor c = getContentResolver().query(lookup, new String[]{PhoneLookup._ID}, null, null, null)) {
            return c == null || c.getCount() > 0;
        } catch (RuntimeException e) {
            Log.w("CallerTune", "Contact lookup failed", e);
            return true;
        }
    }

    @TargetApi(29)
    private void tell(String number, String what) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("screening", "Screened calls",
                NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, ScreeningActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.notify(number.hashCode(), new Notification.Builder(this, "screening")
                .setSmallIcon(android.R.drawable.stat_notify_missed_call)
                .setContentTitle("Unknown caller: " + what.toLowerCase(java.util.Locale.US))
                .setContentText(number)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}