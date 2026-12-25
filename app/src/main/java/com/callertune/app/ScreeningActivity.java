package com.callertune.app;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.json.JSONObject;

public class ScreeningActivity extends BaseActivity {
    private static final int ASK_ROLE = 101;
    private static final int ASK_NOTIFY = 102;

    private ScreenStore store;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_screening);
        store = new ScreenStore(this);
        findViewById(R.id.turnOn).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 29) askRole();
        });
        findViewById(R.id.allowContacts).setOnClickListener(v -> PermissionManager.requestRead(this));
        findViewById(R.id.allowNotify).setOnClickListener(v ->
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, ASK_NOTIFY));
        findViewById(R.id.ring).setOnClickListener(v -> choose(ScreenStore.RING));
        findViewById(R.id.silence).setOnClickListener(v -> choose(ScreenStore.SILENCE));
        findViewById(R.id.rejectUnknown).setOnClickListener(v -> choose(ScreenStore.REJECT));
        findViewById(R.id.block).setOnClickListener(v -> {
            EditText input = findViewById(R.id.blockNumber);
            String number = input.getText().toString().trim();
            if (Numbers.digits(number).length() < 3) {
                toast("Enter a phone number.");
                return;
            }
            store.block(number);
            input.setText("");
            show();
        });
        findViewById(R.id.clearHistory).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Delete call history?")
                .setPositiveButton("Delete", (d, w) -> {
                    store.clearHistory();
                    show();
                })
                .setNegativeButton("Cancel", null).show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    @TargetApi(29)
    private void askRole() {
        RoleManager roles = getSystemService(RoleManager.class);
        if (!roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            toast("This phone does not offer call screening to apps.");
            return;
        }
        try {
            startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), ASK_ROLE);
        } catch (ActivityNotFoundException e) {
            toast("Choose CallerTune under default apps in phone settings.");
        }
    }

    @TargetApi(29)
    private boolean holdsRole() {
        return getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        show();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        show();
    }

    private void choose(int action) {
        store.setUnknownAction(action);
        show();
    }

    private void show() {
        boolean supported = Build.VERSION.SDK_INT >= 29;
        boolean on = supported && holdsRole();
        setText(R.id.screenStatus, !supported ? "Needs Android 10 or newer."
                : on ? "On. CallerTune is your call screening app."
                : "Off. Nothing below affects calls until you turn it on.");
        findViewById(R.id.turnOn).setVisibility(supported && !on ? View.VISIBLE : View.GONE);
        findViewById(R.id.allowContacts)
                .setVisibility(PermissionManager.canRead(this) ? View.GONE : View.VISIBLE);
        boolean askNotify = Build.VERSION.SDK_INT >= 33
                && !PermissionManager.has(this, Manifest.permission.POST_NOTIFICATIONS);
        findViewById(R.id.allowNotify).setVisibility(askNotify ? View.VISIBLE : View.GONE);
        int action = store.unknownAction();
        setText(R.id.choice, "Now: " + (action == ScreenStore.RING ? "ring and tell me"
                : action == ScreenStore.SILENCE ? "silence" : "reject"));

        LinearLayout blocked = findViewById(R.id.blockedList);
        blocked.removeAllViews();
        for (String number : store.blocked()) {
            blocked.addView(row(number + "   (tap to unblock)", v -> {
                store.unblock(number);
                show();
            }));
        }

        LinearLayout history = findViewById(R.id.history);
        history.removeAllViews();
        for (JSONObject entry : store.history()) {
            String number = entry.optString("number");
            String when = DateUtils.getRelativeTimeSpanString(entry.optLong("time")).toString();
            history.addView(row((number.isEmpty() ? "Hidden number" : number) + "\n"
                    + entry.optString("what") + ", " + when, v -> act(number)));
        }
        findViewById(R.id.clearHistory)
                .setVisibility(history.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private Button row(String text, View.OnClickListener click) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setTextColor(getColor(R.color.white));
        button.setText(text);
        button.setOnClickListener(click);
        return button;
    }

    private void act(String number) {
        if (number.isEmpty()) return;
        new AlertDialog.Builder(this).setTitle(number)
                .setPositiveButton("Call back", (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
                    } catch (ActivityNotFoundException e) {
                        toast("No phone app is available.");
                    }
                })
                .setNeutralButton("Block", (d, w) -> {
                    store.block(number);
                    show();
                })
                .setNegativeButton("Close", null).show();
    }
}