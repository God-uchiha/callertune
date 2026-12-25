package com.callertune.app;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telephony.PhoneNumberUtils;
import android.widget.Toast;

import java.util.List;

/**
 * Places a normal call through Android Telecom, on the person's own SIM and plan.
 * CallerTune does not provide calling; the operator does.
 */
public final class CallHelper {
    public static final int REQUEST = 61;
    private static String pending;

    private CallHelper() {
    }

    /** Keeps digits and the characters a dialer accepts. */
    public static String clean(String raw) {
        return raw == null ? "" : raw.replaceAll("[^0-9+*#]", "");
    }

    public static void call(Activity activity, String raw) {
        String number = clean(raw);
        if (number.isEmpty()) {
            Toast.makeText(activity, "Enter a number first.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (activity.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            pending = number;
            activity.requestPermissions(new String[]{Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_PHONE_STATE}, REQUEST);
            return;
        }
        place(activity, number);
    }

    /** Pass every permission result here. Returns true when it was about calling. */
    public static boolean onResult(Activity activity, int code, String[] permissions, int[] results) {
        if (code != REQUEST) return false;
        String number = pending;
        pending = null;
        if (number == null) return true;
        boolean allowed = false;
        for (int i = 0; i < permissions.length && i < results.length; i++) {
            if (Manifest.permission.CALL_PHONE.equals(permissions[i])
                    && results[i] == PackageManager.PERMISSION_GRANTED) allowed = true;
        }
        if (allowed) {
            place(activity, number);
        } else {
            Toast.makeText(activity, "Without phone permission CallerTune can only open the dialer with "
                    + "this number. Press its call button there.", Toast.LENGTH_LONG).show();
            dial(activity, number);
        }
        return true;
    }

    private static void place(Activity activity, String number) {
        boolean emergency = false;
        try {
            emergency = PhoneNumberUtils.isEmergencyNumber(number);
        } catch (RuntimeException e) {
            android.util.Log.w("CallerTune", "Could not check for an emergency number", e);
        }
        // Emergency numbers go straight to Android, with no checks or SIM question from us.
        if (!emergency) {
            if (Settings.Global.getInt(activity.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1) {
                Toast.makeText(activity, "Airplane mode is on. Turn it off to place a call.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            TelecomManager telecom = (TelecomManager) activity.getSystemService(Context.TELECOM_SERVICE);
            List<PhoneAccountHandle> accounts = null;
            if (telecom != null && activity.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                    == PackageManager.PERMISSION_GRANTED) {
                try {
                    accounts = telecom.getCallCapablePhoneAccounts();
                } catch (SecurityException e) {
                    android.util.Log.w("CallerTune", "Could not list calling accounts", e);
                }
            }
            if (accounts != null) {
                if (accounts.isEmpty()) {
                    Toast.makeText(activity, "This phone has no calling account. Is a SIM inserted?",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                if (accounts.size() > 1 && telecom.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL) == null) {
                    choose(activity, number, telecom, accounts);
                    return;
                }
            }
        }
        start(activity, number, null);
    }

    private static void choose(Activity activity, String number, TelecomManager telecom,
                               List<PhoneAccountHandle> accounts) {
        String[] labels = new String[accounts.size()];
        for (int i = 0; i < labels.length; i++) {
            PhoneAccount account = telecom.getPhoneAccount(accounts.get(i));
            labels[i] = account != null && account.getLabel() != null
                    ? account.getLabel().toString() : "SIM " + (i + 1);
        }
        new AlertDialog.Builder(activity).setTitle("Call with which SIM?")
                .setItems(labels, (d, which) -> start(activity, number, accounts.get(which)))
                .setNegativeButton("Cancel", null).show();
    }

    private static void start(Activity activity, String number, PhoneAccountHandle account) {
        Intent call = new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null));
        if (account != null) call.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, account);
        try {
            activity.startActivity(call);
        } catch (SecurityException e) {
            dial(activity, number);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, "This phone has no app that can place calls.", Toast.LENGTH_LONG).show();
        }
    }

    private static void dial(Activity activity, String number) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, "This phone has no dialer app.", Toast.LENGTH_LONG).show();
        }
    }
}