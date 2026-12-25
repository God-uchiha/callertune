package com.callertune.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.telecom.Call;

/** The call notification: Answer and Decline while ringing, End during a call. */
public final class CallNotifier {
    public static final String ACTION_ANSWER = "com.callertune.app.CALL_ANSWER";
    public static final String ACTION_DECLINE = "com.callertune.app.CALL_DECLINE";
    public static final String ACTION_END = "com.callertune.app.CALL_END";

    private static final String CHANNEL = "calls";
    private static final int ID = 4101;

    private CallNotifier() {
    }

    /** Shows, updates or removes the notification to match the calls in progress. */
    public static void refresh(Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        Call call = CallsHub.top();
        if (call == null) {
            manager.cancel(ID);
            return;
        }
        boolean ringing = call.getState() == Call.STATE_RINGING;
        String number = CallsHub.number(call);
        CallerInfo known = CallerInfo.cached(number);
        String title = known != null ? known.title() : number.isEmpty() ? "Unknown caller" : number;

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            // The ringtone comes from Android's call system, so the notification itself stays silent.
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Calls", NotificationManager.IMPORTANCE_HIGH);
            channel.setSound(null, null);
            channel.enableVibration(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            manager.createNotificationChannel(channel);
            builder = new Notification.Builder(context, CHANNEL);
        } else {
            builder = new Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH);
        }
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open = PendingIntent.getActivity(context, 0,
                new Intent(context, InCallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags);
        builder.setSmallIcon(R.drawable.ic_call)
                .setContentTitle(title)
                .setContentText(ringing ? "Incoming call" : "Call in progress")
                .setCategory(Notification.CATEGORY_CALL)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open);

        if (ringing) {
            builder.setFullScreenIntent(open, true);
            builder.addAction(action(context, "Decline", R.drawable.ic_call_end,
                    receiver(context, ACTION_DECLINE, 2, flags)));
            // Answering opens the call screen, which then answers. Starting a screen straight from a
            // notification button is not allowed on newer Android.
            PendingIntent answer = PendingIntent.getActivity(context, 1,
                    new Intent(context, InCallActivity.class).setAction(ACTION_ANSWER)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags);
            builder.addAction(action(context, "Answer", R.drawable.ic_call, answer));
        } else {
            builder.addAction(action(context, "End call", R.drawable.ic_call_end,
                    receiver(context, ACTION_END, 3, flags)));
            long connected = call.getDetails() == null ? 0 : call.getDetails().getConnectTimeMillis();
            if (connected > 0) builder.setUsesChronometer(true).setWhen(connected);
        }
        try {
            manager.notify(ID, builder.build());
        } catch (SecurityException e) {
            android.util.Log.w("CallerTune", "Call notification is not allowed", e);
        }
    }

    private static PendingIntent receiver(Context context, String action, int code, int flags) {
        return PendingIntent.getBroadcast(context, code,
                new Intent(context, CallActionReceiver.class).setAction(action), flags);
    }

    private static Notification.Action action(Context context, String label, int icon, PendingIntent intent) {
        return new Notification.Action.Builder(Icon.createWithResource(context, icon), label, intent).build();
    }
}