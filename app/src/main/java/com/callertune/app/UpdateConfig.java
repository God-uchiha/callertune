package com.callertune.app;

/**
 * The one place that says where CallerTune looks for new versions.
 * Put the https address of your update.json here, or type it into the Update screen
 * on the phone. To publish a release you only change that hosted file, never this code.
 */
public final class UpdateConfig {
    /** Example: "https://raw.githubusercontent.com/yourname/callertune/main/update.json" */
    public static final String MANIFEST_URL = "";

    /** How often the app checks by itself when it is opened. */
    public static final long AUTO_CHECK_HOURS = 12;

    private UpdateConfig() {
    }
}