package com.callertune.app;

import android.Manifest;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.security.NetworkSecurityPolicy;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.security.KeyStore;

/**
 * Privacy and security: facts read from the phone at this moment. The rules in docs/SECURITY.md and
 * docs/DATA_SECURITY.md are shown here as things the phone itself confirms, not as promises.
 */
public class SecurityActivity extends BaseActivity {
    private static final int GOOD = 0xFF2E9E5B;
    private static final int CHECK = 0xFFE5534B;

    private Design design;
    private float dp;
    private LinearLayout rows;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_security);
        design = Design.of(this);
        dp = getResources().getDisplayMetrics().density;
        rows = findViewById(R.id.rows);
        findViewById(R.id.openPerms).setOnClickListener(v -> PermissionManager.openAppSettings(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        rows.removeAllViews();

        section("Where your data goes");
        boolean backup = (getApplicationInfo().flags & ApplicationInfo.FLAG_ALLOW_BACKUP) != 0;
        row(backup ? "Check" : "OK", backup ? CHECK : GOOD, "Android backups",
                backup ? "Android may copy this app's data to a cloud backup."
                        : "Off. CallerTune's data is not copied to Android backups or to a new phone.");

        NetworkSecurityPolicy policy = NetworkSecurityPolicy.getInstance();
        boolean plain = policy.isCleartextTrafficPermitted();
        boolean local = policy.isCleartextTrafficPermitted("127.0.0.1");
        row(plain ? "Check" : "OK", plain ? CHECK : GOOD, "Unencrypted internet traffic",
                plain ? "Plain http is allowed to the internet."
                        : "Blocked. Everything online uses https"
                        + (local ? ", except the AI program that runs on this phone itself (127.0.0.1)." : "."));

        String url = new UpdateStore(this).manifestUrl();
        if (url.isEmpty()) {
            row("Info", design.muted, "Update address", "No update address is set, so CallerTune never contacts an update server.");
        } else if (url.startsWith("https://")) {
            String host = Uri.parse(url).getHost();
            row("OK", GOOD, "Update address", "Updates are read over https from " + (host == null ? "your address" : host)
                    + ". A new version installs only if its checksum and signature match, and only after you confirm.");
        } else {
            row("Check", CHECK, "Update address", "The saved address does not start with https and will be refused.");
        }

        section("Saved on this phone");
        int saved = prefs.getAssignments().size();
        row("Info", design.muted, "Ringtone choices", saved + " contact ringtone" + (saved == 1 ? " is" : "s are")
                + " remembered by CallerTune. Contacts themselves are read from Android and are not copied anywhere.");
        boolean voice = hasSecret("callertune_voice");
        boolean sip = hasSecret("callertune_sip");
        row("Info", design.muted, "Saved passwords and keys", (voice ? "A voice-service key is saved, encrypted. " : "No voice-service key is saved. ")
                + (sip ? "A SIP password is saved, encrypted." : "No SIP password is saved.")
                + " They are kept with Android's secure store and are sent only to the service you chose.");
        row("Info", design.muted, "Erase everything", "Settings has Erase all CallerTune data. It removes the lists above, the keys, "
                + "the downloaded AI model and audio access, then checks that nothing is left.");

        section("What CallerTune is allowed to do");
        permission(Manifest.permission.READ_CONTACTS, "Read contacts", "shows your contacts and their photos.", "Contact screens ask again.");
        permission(Manifest.permission.WRITE_CONTACTS, "Change contacts", "saves a ringtone inside a contact.", "Ringtones cannot be saved to contacts.");
        permission(Manifest.permission.CALL_PHONE, "Place calls", "the Call button dials straight away.", "Numbers open in the phone's dialer instead.");
        permission(Manifest.permission.READ_PHONE_STATE, "Phone state", "detects calls and chooses the SIM.", "Calling falls back to the dialer.");
        permission(Manifest.permission.READ_CALL_LOG, "Call history", "fills Recents. It is read when you open it and never saved or sent.", "Recents explains why it is empty.");
        permission(Manifest.permission.RECORD_AUDIO, "Microphone", "speech input for the assistant only. Calls are never recorded.", "You can still type to the assistant.");
        if (Build.VERSION.SDK_INT >= 33) {
            permission(Manifest.permission.POST_NOTIFICATIONS, "Notifications", "call and update notices.", "No notices are shown.");
        }
        boolean phoneApp = DefaultPhoneApp.isDefault(this);
        row(phoneApp ? "On" : "Off", phoneApp ? design.accent : design.muted, "Phone app",
                phoneApp ? "CallerTune is your phone app. Emergency calls still go through Android."
                        : "Android's own dialer handles calls. You can change this in Settings.");

        section("This copy of the app");
        boolean debug = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        row("Info", design.muted, "Build type", debug ? "A debug build. Use a signed release build for other people."
                : "A release build.");
    }

    private void permission(String permission, String name, String usedFor, String ifDenied) {
        boolean on = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
        row(on ? "On" : "Off", on ? design.accent : design.muted, name,
                on ? "Allowed. It " + usedFor : "Not allowed. " + ifDenied);
    }

    private boolean hasSecret(String alias) {
        try {
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            return store.containsAlias(alias);
        } catch (java.security.GeneralSecurityException | java.io.IOException e) {
            android.util.Log.w("CallerTune", "Could not read Android's secure store", e);
            return false;
        }
    }

    // ---- drawing ----

    private int px(int v) {
        return Math.round(v * dp);
    }

    private void section(String text) {
        TextView t = new TextView(this);
        t.setText(text.toUpperCase());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setLetterSpacing(0.08f);
        t.setTextColor(design.muted);
        t.setTag(R.id.design_done, true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = px(24);
        rows.addView(t, p);
    }

    private void row(String badge, int color, String title, String detail) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(px(16), px(14), px(16), px(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(design.surface);
        bg.setCornerRadius(16 * dp);
        card.setBackground(bg);
        card.setTag(R.id.design_done, true);

        TextView b = new TextView(this);
        b.setText(badge);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(color);
        b.setTypeface(b.getTypeface(), android.graphics.Typeface.BOLD);
        b.setTag(R.id.design_done, true);
        card.addView(b, new LinearLayout.LayoutParams(px(52), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setTag(R.id.design_done, true);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTextColor(design.ink);
        t.setTag(R.id.design_done, true);
        text.addView(t);
        TextView d = new TextView(this);
        d.setText(detail);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        d.setTextColor(design.muted);
        d.setLineSpacing(0, 1.1f);
        d.setGravity(Gravity.START);
        d.setTag(R.id.design_done, true);
        text.addView(d);
        card.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = px(10);
        rows.addView(card, p);
    }
}