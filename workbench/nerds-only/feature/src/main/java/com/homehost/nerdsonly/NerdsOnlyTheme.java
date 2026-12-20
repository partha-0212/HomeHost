package com.homehost.nerdsonly;

/** The two theme identities offered after the access gate. */
public enum NerdsOnlyTheme {
    JARVIS("jarvis", "J.A.R.V.I.S."),
    MOCHI("mochi", "Mochi Mode");

    private final String key;
    private final String displayName;

    NerdsOnlyTheme(String key, String displayName) {
        this.key = key;
        this.displayName = displayName;
    }

    public String key() {
        return key;
    }

    public String displayName() {
        return displayName;
    }

    public static NerdsOnlyTheme fromKey(String key) {
        for (NerdsOnlyTheme theme : values()) {
            if (theme.key.equals(key)) return theme;
        }
        return null;
    }
}
