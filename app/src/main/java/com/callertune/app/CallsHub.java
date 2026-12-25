package com.callertune.app;

import android.content.Context;
import android.net.Uri;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.DisconnectCause;
import android.telecom.InCallService;
import android.telecom.VideoProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The calls Android is handling right now, shared by the call service, the call screen and the
 * notification. Everything runs on the main thread, where Android delivers call events.
 */
public final class CallsHub {
    /** How the last call finished, kept briefly so the screen can say so before it closes. */
    public static final class Ended {
        public String number = "";
        public String displayName = "";
        public String text = "Call ended";
        public long seconds;
    }

    private static final List<Call> CALLS = new ArrayList<>();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static Context app;
    private static Ended ended;
    private static InCallService service;

    private static final Call.Callback CALLBACK = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            changed();
        }

        @Override
        public void onDetailsChanged(Call call, Call.Details details) {
            changed();
        }
    };

    private CallsHub() {
    }

    public static void add(Context context, Call call) {
        app = context.getApplicationContext();
        ended = null;
        CallerInfo.clear();
        if (!CALLS.contains(call)) CALLS.add(call);
        call.registerCallback(CALLBACK);
        changed();
    }

    public static void remove(Call call) {
        if (call.getParent() == null && CALLS.contains(call) && topLevelCount() == 1) ended = describeEnded(call);
        call.unregisterCallback(CALLBACK);
        CALLS.remove(call);
        changed();
    }

    /** The call the screen should show: ringing first, then calling, active, on hold. */
    public static Call top() {
        Call best = null;
        int bestRank = -1;
        for (Call c : CALLS) {
            if (c.getParent() != null) continue; // a person inside a conference is not a call of its own
            int rank = rank(c.getState());
            if (rank > bestRank) {
                best = c;
                bestRank = rank;
            }
        }
        return best;
    }

    /** The most important call apart from the one on screen: the one on hold, or the one in progress. */
    public static Call other(Call shown) {
        Call best = null;
        int bestRank = -1;
        for (Call c : CALLS) {
            if (c == shown || c.getParent() != null) continue;
            int rank = rank(c.getState());
            if (rank > bestRank) {
                best = c;
                bestRank = rank;
            }
        }
        return best;
    }

    public static int count() {
        return topLevelCount();
    }

    private static int topLevelCount() {
        int n = 0;
        for (Call c : CALLS) if (c.getParent() == null) n++;
        return n;
    }

    public static boolean isConference(Call call) {
        Call.Details details = call.getDetails();
        return details != null && details.hasProperty(Call.Details.PROPERTY_CONFERENCE);
    }

    /** True when Android says this call can do the thing (hold, merge, swap, mute). */
    public static boolean can(Call call, int capability) {
        Call.Details details = call.getDetails();
        return details != null && (details.getCallCapabilities() & capability) != 0;
    }

    // ---- the phone's audio: mute and where the sound goes ----

    public static void attach(InCallService s) {
        service = s;
    }

    public static void detach(InCallService s) {
        if (service != s) return;
        service = null;
        // Android ended the call service, so any call still listed is gone. Do not show it again.
        for (Call c : CALLS) c.unregisterCallback(CALLBACK);
        CALLS.clear();
        changed();
    }

    /** Null when Android has not told us about the audio yet. */
    public static CallAudioState audio() {
        return service == null ? null : service.getCallAudioState();
    }

    public static void setMuted(boolean muted) {
        if (service != null) service.setMuted(muted);
    }

    public static void setRoute(int route) {
        if (service != null) service.setAudioRoute(route);
    }

    /** Tell the screen and notification that something changed, such as the audio route. */
    public static void refresh() {
        changed();
    }

    public static Ended ended() {
        return ended;
    }

    public static void clearEnded() {
        ended = null;
    }

    public static void listen(Runnable listener) {
        if (!LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void unlisten(Runnable listener) {
        LISTENERS.remove(listener);
    }

    /** The other person's number, or an empty text for a private or non-phone number. */
    public static String number(Call call) {
        Call.Details details = call.getDetails();
        Uri handle = details == null ? null : details.getHandle();
        if (handle == null || !"tel".equals(handle.getScheme())) return "";
        String number = handle.getSchemeSpecificPart();
        return number == null ? "" : number;
    }

    public static void answer(Call call) {
        call.answer(VideoProfile.STATE_AUDIO_ONLY);
    }

    public static void decline(Call call) {
        call.reject(false, null);
    }

    public static void end(Call call) {
        call.disconnect();
    }

    private static int rank(int state) {
        switch (state) {
            case Call.STATE_RINGING:
                return 6;
            case Call.STATE_SELECT_PHONE_ACCOUNT:
                return 5;
            case Call.STATE_DIALING:
            case Call.STATE_CONNECTING:
                return 4;
            case Call.STATE_ACTIVE:
                return 3;
            case Call.STATE_HOLDING:
                return 2;
            default:
                return 1;
        }
    }

    private static Ended describeEnded(Call call) {
        Ended e = new Ended();
        Call.Details details = call.getDetails();
        e.number = number(call);
        if (details == null) return e;
        if (details.getCallerDisplayName() != null) e.displayName = details.getCallerDisplayName();
        DisconnectCause cause = details.getDisconnectCause();
        int code = cause == null ? DisconnectCause.UNKNOWN : cause.getCode();
        switch (code) {
            case DisconnectCause.MISSED:
                e.text = "Missed call";
                break;
            case DisconnectCause.REJECTED:
                e.text = "Declined";
                break;
            case DisconnectCause.BUSY:
                e.text = "Busy";
                break;
            case DisconnectCause.CANCELED:
                e.text = "Cancelled";
                break;
            case DisconnectCause.ERROR:
            case DisconnectCause.RESTRICTED:
                e.text = "Call failed";
                break;
            default:
                e.text = "Call ended";
        }
        long connected = details.getConnectTimeMillis();
        if (connected > 0) e.seconds = Math.max(0, (System.currentTimeMillis() - connected) / 1000);
        return e;
    }

    private static void changed() {
        for (Runnable listener : LISTENERS) listener.run();
        if (app != null) CallNotifier.refresh(app);
    }
}