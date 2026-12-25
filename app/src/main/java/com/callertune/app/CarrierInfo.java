package com.callertune.app;

import java.util.Locale;

/** What each operator's own caller tune service offers. Checked December 2026. */
public enum CarrierInfo {
    JIO("Jio", "com.jio.myjio", "MyJio", 0,
            "1. Open MyJio and find JioTunes.\n2. Pick a song and listen to it there.\n3. Tap Set as JioTune.",
            "Different tunes for different callers: not confirmed for Jio."),
    AIRTEL("Airtel", "com.myairtelapp", "Airtel", 5,
            "1. Open the Airtel app and sign in.\n2. Open HelloTune and pick a song.\n3. Tap Set as HelloTune.",
            "Airtel says you can set special tunes for up to 5 contacts. Do it in the Airtel app. "
                    + "Its free tune lasts 30 days, then needs reactivating."),
    VI("Vi", "com.mventus.selfcare.activity", "Vi", 0,
            "1. Open the Vi app and find Callertunes.\n2. Pick a song.\n3. Set it and check the price.",
            "Different tunes for different callers: not confirmed for Vi."),
    BSNL("BSNL", "com.onmobile.rbt.bsnl", "My BSNL Tunes", Integer.MAX_VALUE,
            "1. Install My BSNL Tunes.\n2. Pick a song.\n3. Subscribe and set it. The subscription renews monthly.",
            "My BSNL Tunes lists different tunes for different contacts (South and East Zones)."),
    OTHER("Other or unknown", null, null, 0,
            "Ask your mobile operator whether it offers caller tunes.",
            "CallerTune does not know what this operator supports.");

    public final String label;
    public final String appPackage;
    public final String appName;
    /** How many contacts can have their own tune. 0 means not confirmed. */
    public final int contactLimit;
    public final String steps;
    public final String perCaller;

    CarrierInfo(String label, String appPackage, String appName, int contactLimit, String steps, String perCaller) {
        this.label = label;
        this.appPackage = appPackage;
        this.appName = appName;
        this.contactLimit = contactLimit;
        this.steps = steps;
        this.perCaller = perCaller;
    }

    /** Guesses from the SIM's operator name. */
    public static CarrierInfo fromSim(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.US).trim();
        if (n.contains("jio")) return JIO;
        if (n.contains("airtel")) return AIRTEL;
        if (n.equals("vi") || n.startsWith("vi ") || n.contains("vodafone") || n.contains("idea")) return VI;
        if (n.contains("bsnl") || n.contains("cellone")) return BSNL;
        return OTHER;
    }
}