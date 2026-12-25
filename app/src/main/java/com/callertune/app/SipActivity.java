package com.callertune.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;

import org.linphone.core.Account;
import org.linphone.core.AccountParams;
import org.linphone.core.AuthInfo;
import org.linphone.core.Call;
import org.linphone.core.Core;
import org.linphone.core.CoreListenerStub;
import org.linphone.core.Factory;
import org.linphone.core.RegistrationState;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * Stage 1 of app-to-app (SIP) calling: sign in, show the state and answer or refuse a call.
 * The connection lives only while this screen is open.
 */
public class SipActivity extends BaseActivity {
    private static final int MIC = 51;

    private SipStore store;
    private Core core;
    private Call incoming;
    private boolean answerAfterPermission;

    private final CoreListenerStub listener = new CoreListenerStub() {
        @Override
        public void onAccountRegistrationStateChanged(Core c, Account account, RegistrationState state,
                                                      String message) {
            if (state == RegistrationState.Ok) {
                setText(R.id.sipState, "Connected. People can call you at the address below.");
            } else if (state == RegistrationState.Progress) {
                setText(R.id.sipState, "Connecting…");
            } else if (state == RegistrationState.Failed) {
                setText(R.id.sipState, "Could not connect: " + message
                        + ". Check the name, password and internet.");
            } else if (state == RegistrationState.Cleared || state == RegistrationState.None) {
                setText(R.id.sipState, "Not connected.");
            }
        }

        @Override
        public void onCallStateChanged(Core c, Call call, Call.State state, String message) {
            if (state == Call.State.IncomingReceived) {
                incoming = call;
                showCall("Incoming call from " + call.getRemoteAddress().asStringUriOnly(), true, false);
            } else if (state == Call.State.Connected || state == Call.State.StreamsRunning) {
                incoming = call;
                showCall("In a call with " + call.getRemoteAddress().asStringUriOnly(), false, true);
            } else if (state == Call.State.End || state == Call.State.Error || state == Call.State.Released) {
                if (incoming == call) incoming = null;
                findViewById(R.id.callCard).setVisibility(View.GONE);
            }
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_sip);
        store = new SipStore(this);
        ((EditText) findViewById(R.id.sipUser)).setText(store.user());
        ((EditText) findViewById(R.id.sipDomain)).setText(store.domain());

        findViewById(R.id.sipConnect).setOnClickListener(v -> connect());
        findViewById(R.id.sipForget).setOnClickListener(v -> forget());
        findViewById(R.id.answer).setOnClickListener(v -> answer());
        findViewById(R.id.decline).setOnClickListener(v -> hangUp());
        findViewById(R.id.hangup).setOnClickListener(v -> hangUp());

        try {
            core = Factory.instance().createCore(null, null, getApplicationContext());
            core.addListener(listener);
            core.start();
        } catch (RuntimeException | LinkageError e) {
            android.util.Log.e("CallerTune", "SIP engine failed to start", e);
            core = null;
            setText(R.id.sipState, "The calling engine could not start on this phone: " + e.getMessage());
            return;
        }
        if (store.hasAccount()) register(store.user(), store.domain(), store.password());
        showAddress();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onDestroy() {
        if (core != null) {
            core.removeListener(listener);
            core.stop();
            core = null;
        }
        super.onDestroy();
    }

    private void showAddress() {
        setText(R.id.sipAddress, store.user().isEmpty() ? ""
                : "Your address: sip:" + store.user() + "@" + store.domain());
    }

    private void connect() {
        if (core == null) return;
        String user = ((EditText) findViewById(R.id.sipUser)).getText().toString().trim();
        String domain = ((EditText) findViewById(R.id.sipDomain)).getText().toString().trim();
        String pass = ((EditText) findViewById(R.id.sipPass)).getText().toString();
        if (user.isEmpty() || domain.isEmpty() || pass.isEmpty()) {
            toast("Fill in the name, server and password.");
            return;
        }
        try {
            store.save(user, domain, pass);
        } catch (GeneralSecurityException | IOException e) {
            toast("Could not save the account safely on this phone.");
            return;
        }
        ((EditText) findViewById(R.id.sipPass)).setText("");
        register(user, domain, pass);
        showAddress();
    }

    private void register(String user, String domain, String pass) {
        if (pass == null) {
            setText(R.id.sipState, "The saved password can't be read. Enter it again.");
            return;
        }
        try {
            core.clearAccounts();
            core.clearAllAuthInfo();
            AuthInfo auth = Factory.instance().createAuthInfo(user, null, pass, null, null, domain);
            AccountParams params = core.createAccountParams();
            params.setIdentityAddress(Factory.instance().createAddress("sip:" + user + "@" + domain));
            params.setServerAddress(Factory.instance().createAddress("sip:" + domain + ";transport=tls"));
            params.setRegisterEnabled(true);
            Account account = core.createAccount(params);
            core.addAuthInfo(auth);
            core.addAccount(account);
            core.setDefaultAccount(account);
            setText(R.id.sipState, "Connecting…");
        } catch (RuntimeException e) {
            android.util.Log.e("CallerTune", "SIP sign-in failed", e);
            setText(R.id.sipState, "Could not set up the account: " + e.getMessage());
        }
    }

    private void forget() {
        if (core != null) {
            core.clearAccounts();
            core.clearAllAuthInfo();
        }
        store.delete();
        ((EditText) findViewById(R.id.sipUser)).setText("");
        ((EditText) findViewById(R.id.sipPass)).setText("");
        ((EditText) findViewById(R.id.sipDomain)).setText(store.domain());
        setText(R.id.sipState, "Account removed from this phone.");
        showAddress();
    }

    private void showCall(String text, boolean ringing, boolean active) {
        findViewById(R.id.callCard).setVisibility(View.VISIBLE);
        setText(R.id.callFrom, text);
        findViewById(R.id.answer).setVisibility(ringing ? View.VISIBLE : View.GONE);
        findViewById(R.id.decline).setVisibility(ringing ? View.VISIBLE : View.GONE);
        findViewById(R.id.hangup).setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private void answer() {
        if (incoming == null) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            answerAfterPermission = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
            return;
        }
        if (incoming.accept() != 0) toast("Could not answer the call.");
    }

    private void hangUp() {
        if (incoming != null && incoming.terminate() != 0) toast("Could not end the call.");
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code != MIC) return;
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (granted && answerAfterPermission) answer();
        else if (!granted) PermissionManager.explainDenied(this, "Answering a call needs the microphone.");
        answerAfterPermission = false;
    }
}