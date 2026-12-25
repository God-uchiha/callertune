package com.callertune.app;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The call screen: who is calling, the state and timer, Answer, Decline and End, plus mute,
 * speaker or Bluetooth, hold, the in-call keypad, and swapping or merging two calls.
 */
public class InCallActivity extends BaseActivity {
    private static final int GREEN = 0xFF2E9E5B;
    private static final int RED = 0xFFE5534B;
    private static final String[] DTMF = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable listener = this::render;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            render();
            handler.postDelayed(this, 1000);
        }
    };
    private final Runnable finisher = () -> {
        CallsHub.clearEnded();
        finish();
    };

    private static final int MUTE = 0;
    private static final int KEYPAD = 1;
    private static final int SPEAKER = 2;
    private static final int ADD = 3;
    private static final int HOLD = 4;
    private static final int MERGE = 5;

    private final View[] cell = new View[6];
    private final ImageView[] ico = new ImageView[6];
    private final TextView[] lbl = new TextView[6];
    private final StringBuilder dtmfDigits = new StringBuilder();
    private Design design;
    private float dp;
    private PowerManager.WakeLock proximity;
    private boolean askedAccount;
    private boolean dtmfOpen;
    private boolean tonePlaying;
    private String boundCaller = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Show over the lock screen and wake the phone for an incoming call.
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        }
        setContentView(R.layout.activity_incall);
        design = Design.of(this);
        dp = getResources().getDisplayMetrics().density;
        round(findViewById(R.id.answer), GREEN);
        round(findViewById(R.id.decline), RED);
        round(findViewById(R.id.end), RED);
        int[] owned = {R.id.endAnswer, R.id.otherBox, R.id.dtmfDisplay, R.id.controls};
        for (int id : owned) findViewById(id).setTag(R.id.design_done, true);
        stylePill(findViewById(R.id.endAnswer));

        findViewById(R.id.answer).setOnClickListener(v -> {
            Call call = CallsHub.top();
            if (call != null && call.getState() == Call.STATE_RINGING) CallsHub.answer(call);
        });
        findViewById(R.id.decline).setOnClickListener(v -> {
            Call call = CallsHub.top();
            if (call != null && call.getState() == Call.STATE_RINGING) CallsHub.decline(call);
        });
        findViewById(R.id.end).setOnClickListener(v -> {
            Call call = CallsHub.top();
            if (call != null) CallsHub.end(call);
        });
        findViewById(R.id.endAnswer).setOnClickListener(v -> endAndAnswer());
        findViewById(R.id.otherBox).setOnClickListener(v -> swap());
        buildControls();
        buildDtmf();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    /** The notification's Answer button opens this screen with an answer request. */
    private void handleIntent(Intent intent) {
        if (intent == null || !CallNotifier.ACTION_ANSWER.equals(intent.getAction())) return;
        setIntent(new Intent());
        Call call = CallsHub.top();
        if (call != null && call.getState() == Call.STATE_RINGING) CallsHub.answer(call);
    }

    @Override
    protected void onStart() {
        super.onStart();
        CallsHub.listen(listener);
        handler.post(tick);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(tick);
        CallsHub.unlisten(listener);
        stopTone();
        releaseProximity();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(finisher);
        releaseProximity();
        super.onDestroy();
    }

    private void round(View view, int color) {
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(color);
        view.setBackground(disc);
        view.setTag(R.id.design_done, true);
        ((ImageView) view).setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
    }

    // ---- drawing the screen ----

    private void render() {
        Call call = CallsHub.top();
        if (call == null) {
            showEnded();
            return;
        }
        handler.removeCallbacks(finisher);
        int state = call.getState();
        boolean conference = CallsHub.isConference(call);
        String number = conference ? "" : CallsHub.number(call);
        CallerInfo info = conference ? null : CallerInfo.cached(number);
        if (!conference && info == null) CallerInfo.find(this, number, found -> render());
        String name = info != null ? info.name : "";
        String shown = call.getDetails() == null ? null : call.getDetails().getCallerDisplayName();
        if (name.isEmpty() && shown != null) name = shown;
        if (conference) {
            name = "Conference call";
            number = call.getChildren().size() + " people";
        }
        bindCaller(name, number, info == null ? null : info.photoUri);

        boolean ringing = state == Call.STATE_RINGING;
        Call other = CallsHub.other(call);
        findViewById(R.id.ringRow).setVisibility(ringing ? View.VISIBLE : View.GONE);
        findViewById(R.id.endRow).setVisibility(ringing ? View.GONE : View.VISIBLE);
        findViewById(R.id.endAnswer).setVisibility(ringing && other != null ? View.VISIBLE : View.GONE);

        String status;
        switch (state) {
            case Call.STATE_RINGING:
                status = other != null ? "Incoming call, waiting" : "Incoming call";
                break;
            case Call.STATE_ACTIVE:
                status = clock(call);
                break;
            case Call.STATE_HOLDING:
                status = "On hold · " + clock(call);
                break;
            case Call.STATE_SELECT_PHONE_ACCOUNT:
                status = "Choose a SIM";
                break;
            case Call.STATE_DISCONNECTING:
                status = "Ending…";
                break;
            default:
                status = "Calling…";
        }
        if (android.telephony.PhoneNumberUtils.isEmergencyNumber(number)) {
            status = "Emergency call · " + status;
        }
        ((TextView) findViewById(R.id.status)).setText(status);
        ((TextView) findViewById(R.id.sim)).setText(simLabel(call));

        showOther(other);
        showControls(call, other, state, ringing);

        if (state == Call.STATE_SELECT_PHONE_ACCOUNT) {
            if (!askedAccount) {
                askedAccount = true;
                askAccount(call);
            }
        } else {
            askedAccount = false;
        }
        updateProximity(state);
    }

    private void showOther(Call other) {
        TextView box = findViewById(R.id.otherBox);
        if (other == null) {
            box.setVisibility(View.GONE);
            return;
        }
        String number = CallsHub.number(other);
        CallerInfo info = CallerInfo.cached(number);
        if (info == null && !CallsHub.isConference(other)) CallerInfo.find(this, number, found -> render());
        String who = CallsHub.isConference(other) ? "Conference call"
                : info != null ? info.title() : number.isEmpty() ? "Unknown caller" : number;
        int s = other.getState();
        String what = s == Call.STATE_HOLDING ? "On hold, tap to switch" : s == Call.STATE_RINGING ? "Waiting" : "In call";
        box.setText(who + " · " + what);
        box.setTextColor(design.ink);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(design.surface);
        bg.setCornerRadius(16 * dp);
        box.setBackground(bg);
        box.setVisibility(View.VISIBLE);
    }

    private void showControls(Call call, Call other, int state, boolean ringing) {
        boolean active = state == Call.STATE_ACTIVE;
        findViewById(R.id.controls).setVisibility(ringing ? View.GONE : View.VISIBLE);
        if (!active && dtmfOpen) {
            dtmfOpen = false;
            dtmfDigits.setLength(0);
            stopTone();
        }
        findViewById(R.id.infoBox).setVisibility(dtmfOpen ? View.GONE : View.VISIBLE);
        findViewById(R.id.dtmfBox).setVisibility(dtmfOpen ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.dtmfDisplay)).setText(dtmfDigits.toString());
        if (ringing) return;

        CallAudioState audio = CallsHub.audio();
        boolean muted = audio != null && audio.isMuted();
        boolean canMute = CallsHub.can(call, Call.Details.CAPABILITY_MUTE) || call.getDetails() == null;
        setCell(MUTE, muted ? "Unmute" : "Mute", muted, canMute);
        setCell(KEYPAD, dtmfOpen ? "Hide keypad" : "Keypad", dtmfOpen, active);

        int route = audio == null ? CallAudioState.ROUTE_EARPIECE : audio.getRoute();
        boolean bluetooth = audio != null && (audio.getSupportedRouteMask() & CallAudioState.ROUTE_BLUETOOTH) != 0;
        String speakerLabel = route == CallAudioState.ROUTE_BLUETOOTH ? "Bluetooth"
                : route == CallAudioState.ROUTE_WIRED_HEADSET ? "Headset"
                : bluetooth ? "Audio" : "Speaker";
        setCell(SPEAKER, speakerLabel,
                route == CallAudioState.ROUTE_SPEAKER || route == CallAudioState.ROUTE_BLUETOOTH, true);

        boolean holding = state == Call.STATE_HOLDING;
        boolean canHold = (CallsHub.can(call, Call.Details.CAPABILITY_HOLD)
                || CallsHub.can(call, Call.Details.CAPABILITY_SUPPORT_HOLD)) && (active || holding);
        setCell(HOLD, holding ? "Resume" : "Hold", holding, canHold);
        setCell(ADD, "Add call", false, active || holding);

        boolean swapOnly = canSwap(call, other) && !canMerge(call, other);
        ico[MERGE].setImageResource(swapOnly ? R.drawable.ic_in_swap : R.drawable.ic_in_merge);
        setCell(MERGE, swapOnly ? "Swap" : "Merge", false, canSwap(call, other) || canMerge(call, other));
    }

    private boolean canSwap(Call call, Call other) {
        return CallsHub.can(call, Call.Details.CAPABILITY_SWAP_CONFERENCE)
                || (other != null && other.getState() == Call.STATE_HOLDING && call.getState() == Call.STATE_ACTIVE);
    }

    private boolean canMerge(Call call, Call other) {
        return CallsHub.can(call, Call.Details.CAPABILITY_MERGE_CONFERENCE)
                || !call.getConferenceableCalls().isEmpty()
                || (other != null && !other.getConferenceableCalls().isEmpty());
    }

    private int px(int value) {
        return Math.round(value * dp);
    }

    /** The classic grid of round call buttons: three across, two rows. Always the same six places. */
    private void buildControls() {
        LinearLayout box = findViewById(R.id.controls);
        int[] icons = {R.drawable.ic_in_mic, R.drawable.ic_in_dialpad, R.drawable.ic_in_speaker,
                R.drawable.ic_in_add, R.drawable.ic_in_pause, R.drawable.ic_in_merge};
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setTag(R.id.design_done, true);
            for (int col = 0; col < 3; col++) {
                final int i = row * 3 + col;
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                item.setPadding(0, px(6), 0, px(6));
                item.setClickable(true);
                item.setFocusable(true);
                item.setTag(R.id.design_done, true);

                ImageView icon = new ImageView(this);
                icon.setImageResource(icons[i]);
                icon.setPadding(px(17), px(17), px(17), px(17));
                icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                icon.setTag(R.id.design_done, true);
                item.addView(icon, new LinearLayout.LayoutParams(px(62), px(62)));

                TextView label = new TextView(this);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                label.setTextColor(design.muted);
                label.setGravity(Gravity.CENTER);
                label.setSingleLine(true);
                label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                label.setTag(R.id.design_done, true);
                LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                labelParams.topMargin = px(6);
                item.addView(label, labelParams);

                item.setOnClickListener(v -> onCell(i));
                line.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                cell[i] = item;
                ico[i] = icon;
                lbl[i] = label;
            }
            box.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        for (int i = 0; i < 6; i++) setCell(i, new String[]{"Mute", "Keypad", "Speaker", "Add call", "Hold", "Merge"}[i], false, false);
    }

    /** One round button: filled with the accent colour while it is switched on, faded when it cannot be used. */
    private void setCell(int i, String label, boolean on, boolean enabled) {
        lbl[i].setText(label);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(on ? design.accent : design.surface);
        ico[i].setBackground(disc);
        ico[i].setImageTintList(ColorStateList.valueOf(on ? design.onAccent : design.ink));
        cell[i].setContentDescription(label);
        cell[i].setEnabled(enabled);
        cell[i].setAlpha(enabled ? 1f : 0.35f);
    }

    private void onCell(int i) {
        Call call = CallsHub.top();
        if (call == null) return;
        switch (i) {
            case MUTE: {
                CallAudioState audio = CallsHub.audio();
                CallsHub.setMuted(audio == null || !audio.isMuted());
                break;
            }
            case KEYPAD:
                dtmfOpen = !dtmfOpen;
                if (!dtmfOpen) dtmfDigits.setLength(0);
                render();
                break;
            case SPEAKER:
                speaker();
                break;
            case ADD:
                // The keypad starts the second call; Android puts this one on hold by itself.
                startActivity(new Intent(this, KeypadActivity.class));
                break;
            case HOLD:
                toggleHold();
                break;
            case MERGE: {
                Call other = CallsHub.other(call);
                if (canMerge(call, other)) merge();
                else swap();
                break;
            }
            default:
                break;
        }
    }

    private void stylePill(TextView pill) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(design.surface);
        shape.setCornerRadius(26 * dp);
        pill.setBackground(new RippleDrawable(
                ColorStateList.valueOf((design.accent & 0x00FFFFFF) | 0x44000000), shape, null));
        pill.setTextColor(design.ink);
    }

    private void bindCaller(String name, String number, String photoUri) {
        // The screen refreshes every second; only redraw the caller when it actually changed.
        String key = name + "|" + number + "|" + photoUri;
        if (key.equals(boundCaller)) return;
        boundCaller = key;
        String title = !name.isEmpty() ? name : number.isEmpty() ? "Unknown caller" : number;
        ((TextView) findViewById(R.id.name)).setText(title);
        ((TextView) findViewById(R.id.number)).setText(!name.isEmpty() ? number : "");
        Contact who = new Contact();
        who.name = name;
        who.photoUri = photoUri;
        ContactRow.avatar(findViewById(R.id.photo), findViewById(R.id.initial), who);
    }

    private void showEnded() {
        releaseProximity();
        stopTone();
        dtmfOpen = false;
        dtmfDigits.setLength(0);
        CallsHub.Ended ended = CallsHub.ended();
        if (ended == null) {
            finish();
            return;
        }
        CallerInfo info = CallerInfo.cached(ended.number);
        String name = info != null ? info.name : "";
        if (name.isEmpty()) name = ended.displayName;
        bindCaller(name, ended.number, info == null ? null : info.photoUri);
        String text = ended.text + (ended.seconds > 0 ? " · " + clockOf(ended.seconds) : "");
        ((TextView) findViewById(R.id.status)).setText(text);
        ((TextView) findViewById(R.id.sim)).setText("");
        findViewById(R.id.infoBox).setVisibility(View.VISIBLE);
        findViewById(R.id.dtmfBox).setVisibility(View.GONE);
        findViewById(R.id.otherBox).setVisibility(View.GONE);
        findViewById(R.id.controls).setVisibility(View.GONE);
        findViewById(R.id.endAnswer).setVisibility(View.GONE);
        findViewById(R.id.ringRow).setVisibility(View.GONE);
        findViewById(R.id.endRow).setVisibility(View.GONE);
        handler.removeCallbacks(finisher);
        handler.postDelayed(finisher, 1800);
    }

    private static String clock(Call call) {
        long connected = call.getDetails() == null ? 0 : call.getDetails().getConnectTimeMillis();
        long seconds = connected > 0 ? Math.max(0, (System.currentTimeMillis() - connected) / 1000) : 0;
        return clockOf(seconds);
    }

    private static String clockOf(long seconds) {
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.US, "%d:%02d", m, s);
    }

    // ---- what the buttons do ----

    /** One tap switches speaker on or off; with Bluetooth around, it opens a list of choices. */
    private void speaker() {
        CallAudioState audio = CallsHub.audio();
        if (audio == null) {
            toast("The phone has not shared its audio options yet. Try again in a moment.");
            return;
        }
        int mask = audio.getSupportedRouteMask();
        if ((mask & CallAudioState.ROUTE_BLUETOOTH) != 0 || (mask & CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
            chooseRoute(mask);
            return;
        }
        CallsHub.setRoute(audio.getRoute() == CallAudioState.ROUTE_SPEAKER
                ? CallAudioState.ROUTE_WIRED_OR_EARPIECE : CallAudioState.ROUTE_SPEAKER);
    }

    private void chooseRoute(int mask) {
        List<String> names = new ArrayList<>();
        List<Integer> routes = new ArrayList<>();
        if ((mask & CallAudioState.ROUTE_EARPIECE) != 0) {
            names.add("Phone");
            routes.add(CallAudioState.ROUTE_EARPIECE);
        }
        if ((mask & CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
            names.add("Wired headset");
            routes.add(CallAudioState.ROUTE_WIRED_HEADSET);
        }
        if ((mask & CallAudioState.ROUTE_BLUETOOTH) != 0) {
            names.add("Bluetooth");
            routes.add(CallAudioState.ROUTE_BLUETOOTH);
        }
        if ((mask & CallAudioState.ROUTE_SPEAKER) != 0) {
            names.add("Speaker");
            routes.add(CallAudioState.ROUTE_SPEAKER);
        }
        new AlertDialog.Builder(this).setTitle("Play call audio on")
                .setItems(names.toArray(new String[0]), (d, which) -> CallsHub.setRoute(routes.get(which)))
                .setNegativeButton("Cancel", null).show();
    }

    private void toggleHold() {
        Call call = CallsHub.top();
        if (call == null) return;
        if (call.getState() == Call.STATE_ACTIVE) call.hold();
        else if (call.getState() == Call.STATE_HOLDING) call.unhold();
    }

    private void swap() {
        Call call = CallsHub.top();
        if (call == null) return;
        Call other = CallsHub.other(call);
        if (CallsHub.can(call, Call.Details.CAPABILITY_SWAP_CONFERENCE)) {
            call.swapConference();
        } else if (other != null && other.getState() == Call.STATE_HOLDING) {
            // Android puts the call that is in progress on hold by itself.
            other.unhold();
        } else if (call.getState() == Call.STATE_HOLDING) {
            call.unhold();
        }
    }

    private void merge() {
        Call call = CallsHub.top();
        if (call == null) return;
        Call other = CallsHub.other(call);
        if (CallsHub.can(call, Call.Details.CAPABILITY_MERGE_CONFERENCE)) {
            call.mergeConference();
        } else if (!call.getConferenceableCalls().isEmpty()) {
            call.conference(call.getConferenceableCalls().get(0));
        } else if (other != null && !other.getConferenceableCalls().isEmpty()) {
            other.conference(other.getConferenceableCalls().get(0));
        }
    }

    private void endAndAnswer() {
        Call call = CallsHub.top();
        if (call == null || call.getState() != Call.STATE_RINGING) return;
        Call other = CallsHub.other(call);
        if (other != null) CallsHub.end(other);
        CallsHub.answer(call);
    }

    // ---- the keypad used during a call (touch tones) ----

    private void buildDtmf() {
        LinearLayout grid = findViewById(R.id.dtmfGrid);
        for (int row = 0; row < 4; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setTag(R.id.design_done, true);
            for (int col = 0; col < 3; col++) {
                String digit = DTMF[row * 3 + col];
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Math.round(52 * dp), 1f);
                int m = Math.round(4 * dp);
                params.setMargins(m, m, m, m);
                line.addView(dtmfKey(digit), params);
            }
            grid.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private View dtmfKey(String digit) {
        TextView key = new TextView(this);
        key.setText(digit);
        key.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        key.setTextColor(design.ink);
        key.setGravity(Gravity.CENTER);
        key.setClickable(true);
        key.setTag(R.id.design_done, true);
        key.setContentDescription("*".equals(digit) ? "Star" : "#".equals(digit) ? "Pound" : digit);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(design.surface);
        shape.setCornerRadius(Math.min(design.radiusDp, 28) * dp);
        key.setBackground(new RippleDrawable(
                ColorStateList.valueOf((design.accent & 0x00FFFFFF) | 0x44000000), shape, null));
        char tone = digit.charAt(0);
        // The tone plays for as long as the key is held down, like on a normal phone.
        key.setOnTouchListener((v, event) -> {
            Call call = CallsHub.top();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    if (call != null && call.getState() == Call.STATE_ACTIVE) {
                        call.playDtmfTone(tone);
                        tonePlaying = true;
                        if (dtmfDigits.length() < 32) dtmfDigits.append(tone);
                        ((TextView) findViewById(R.id.dtmfDisplay)).setText(dtmfDigits.toString());
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    stopTone();
                    return true;
                default:
                    return true;
            }
        });
        return key;
    }

    private void stopTone() {
        if (!tonePlaying) return;
        tonePlaying = false;
        Call call = CallsHub.top();
        if (call != null) call.stopDtmfTone();
    }

    // ---- SIM label and chooser ----

    /** The SIM name, shown only when the phone has more than one calling account. */
    private String simLabel(Call call) {
        TelecomManager telecom = (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
        if (telecom == null || call.getDetails() == null) return "";
        try {
            List<PhoneAccountHandle> accounts = telecom.getCallCapablePhoneAccounts();
            PhoneAccountHandle handle = call.getDetails().getAccountHandle();
            if (accounts == null || accounts.size() < 2 || handle == null) return "";
            PhoneAccount account = telecom.getPhoneAccount(handle);
            return account == null || account.getLabel() == null ? "" : "via " + account.getLabel();
        } catch (SecurityException e) {
            android.util.Log.w("CallerTune", "Could not read the calling account", e);
            return "";
        }
    }

    private void askAccount(Call call) {
        TelecomManager telecom = (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
        List<PhoneAccountHandle> accounts = null;
        try {
            accounts = telecom == null ? null : telecom.getCallCapablePhoneAccounts();
        } catch (SecurityException e) {
            android.util.Log.w("CallerTune", "Could not list calling accounts", e);
        }
        if (accounts == null || accounts.isEmpty()) {
            toast("Could not choose a SIM, so the call was cancelled.");
            CallsHub.end(call);
            return;
        }
        final List<PhoneAccountHandle> options = accounts;
        String[] labels = new String[options.size()];
        for (int i = 0; i < labels.length; i++) {
            PhoneAccount account = telecom.getPhoneAccount(options.get(i));
            labels[i] = account != null && account.getLabel() != null
                    ? account.getLabel().toString() : "SIM " + (i + 1);
        }
        new AlertDialog.Builder(this).setTitle("Call with which SIM?").setCancelable(false)
                .setItems(labels, (d, which) -> call.phoneAccountSelected(options.get(which), false))
                .setNegativeButton("Cancel", (d, w) -> CallsHub.end(call)).show();
    }

    // ---- screen off near the ear ----

    /**
     * Keeps the screen off and untouchable while the phone is held to the ear. Not used on speaker,
     * Bluetooth or a headset, and not while the keypad is open.
     */
    private void updateProximity(int state) {
        CallAudioState audio = CallsHub.audio();
        boolean atEar = audio == null || audio.getRoute() == CallAudioState.ROUTE_EARPIECE;
        boolean wanted = atEar && !dtmfOpen
                && (state == Call.STATE_ACTIVE || state == Call.STATE_DIALING || state == Call.STATE_CONNECTING);
        if (!wanted) {
            releaseProximity();
            return;
        }
        if (proximity != null && proximity.isHeld()) return;
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (power == null || !power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return;
        proximity = power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "callertune:proximity");
        proximity.setReferenceCounted(false);
        proximity.acquire(4 * 60 * 60 * 1000L);
    }

    private void releaseProximity() {
        if (proximity != null && proximity.isHeld()) proximity.release();
        proximity = null;
    }
}