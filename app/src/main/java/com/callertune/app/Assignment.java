package com.callertune.app;

public class Assignment {
    public final String lookupKey;
    public final long contactId;
    public final String contactName;
    public final String audioUri;
    public final String audioName;
    public final String originalRingtone;
    public final long time;

    public Assignment(String lookupKey, long contactId, String contactName, String audioUri,
                      String audioName, String originalRingtone, long time) {
        this.lookupKey = lookupKey;
        this.contactId = contactId;
        this.contactName = contactName;
        this.audioUri = audioUri;
        this.audioName = audioName;
        this.originalRingtone = originalRingtone;
        this.time = time;
    }
}