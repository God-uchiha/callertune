package com.callertune.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.spec.GCMParameterSpec;

/** Keeps the SIP account. The password is encrypted with a key held by Android Keystore. */
public class SipStore {
    private static final String ALIAS = "callertune_sip";
    private final SharedPreferences prefs;

    public SipStore(Context context) {
        prefs = context.getSharedPreferences("sip", Context.MODE_PRIVATE);
    }

    private static Key key() throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        Key key = store.getKey(ALIAS, null);
        if (key != null) return key;
        KeyGenerator maker = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        maker.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return maker.generateKey();
    }

    public void save(String user, String domain, String password) throws GeneralSecurityException, IOException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] sealed = cipher.doFinal(password.getBytes(StandardCharsets.UTF_8));
        prefs.edit().putString("user", user).putString("domain", domain)
                .putString("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                .putString("pass", Base64.encodeToString(sealed, Base64.NO_WRAP)).apply();
    }

    public String user() {
        return prefs.getString("user", "");
    }

    public String domain() {
        return prefs.getString("domain", "sip.linphone.org");
    }

    /** Null when no password is saved or it can no longer be read. */
    public String password() {
        String iv = prefs.getString("iv", null);
        String sealed = prefs.getString("pass", null);
        if (iv == null || sealed == null) return null;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(sealed, Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
            android.util.Log.w("CallerTune", "Saved SIP password can't be read", e);
            return null;
        }
    }

    public boolean hasAccount() {
        return !user().isEmpty() && password() != null;
    }

    public void delete() {
        prefs.edit().clear().apply();
    }
}