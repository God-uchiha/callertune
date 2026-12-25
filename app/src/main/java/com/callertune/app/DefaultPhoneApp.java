package com.callertune.app;

import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.telecom.TelecomManager;

/** Asks Android to make CallerTune the phone app, and checks afterwards whether it really happened. */
public final class DefaultPhoneApp {
    public static final int REQUEST = 81;

    private DefaultPhoneApp() {
    }

    public static boolean isDefault(Context context) {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = context.getSystemService(RoleManager.class);
            return roles != null && roles.isRoleHeld(RoleManager.ROLE_DIALER);
        }
        TelecomManager telecom = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
        return telecom != null && context.getPackageName().equals(telecom.getDefaultDialerPackage());
    }

    /** False when this phone does not offer the phone app choice at all. */
    public static boolean available(Context context) {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = context.getSystemService(RoleManager.class);
            return roles != null && roles.isRoleAvailable(RoleManager.ROLE_DIALER);
        }
        return true;
    }

    /** Android's own confirmation window. Nothing changes unless the person taps Yes there. */
    public static Intent requestIntent(Context context) {
        if (Build.VERSION.SDK_INT >= 29) {
            return context.getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_DIALER);
        }
        return new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.getPackageName());
    }
}