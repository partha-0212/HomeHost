package com.homehost.nerdsonly;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores a locally created passcode verifier. No reset or recovery path exists. */
public final class PasscodeStore {
    private static final String FILE = "nerds_only_access_gate";
    private static final String KEY_SALT = "passcode_salt";
    private static final String KEY_HASH = "passcode_hash";

    private final SharedPreferences preferences;

    public PasscodeStore(Context context) {
        if (context == null) throw new IllegalArgumentException("Context is required.");
        preferences = context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean isConfigured() {
        return verifier().isConfigured();
    }

    /** Saves a newly confirmed passcode as a salted verifier, never as plaintext. */
    public boolean setPasscode(char[] passcode) {
        PinVerifier.Credential credential = PinVerifier.createCredential(passcode);
        if (credential == null) return false;
        return preferences.edit()
                .putString(KEY_SALT, credential.saltHex())
                .putString(KEY_HASH, credential.hashHex())
                .commit();
    }

    public boolean verify(CharSequence candidate) {
        return verifier().verify(candidate);
    }

    private PinVerifier verifier() {
        return new PinVerifier(
                preferences.getString(KEY_SALT, ""),
                preferences.getString(KEY_HASH, ""));
    }
}
