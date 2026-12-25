package com.callertune.app;

import android.content.Context;
import android.net.Uri;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/** The .ctune file two phones exchange: an invitation, a reply or a stop request. */
public class SharePackage {
    private static final String MAGIC = "CALLERTUNE1";
    private static final int MAX_AUDIO = 15 * 1024 * 1024;

    public static final String REQUEST = "request";
    public static final String REPLY = "reply";
    public static final String STOP = "stop";

    public String type;
    public String id;
    public String from;
    public String audioName;
    public String status;
    /** Only for invitations. */
    public File audio;

    public static File folder(Context context) {
        File folder = new File(context.getFilesDir(), "share");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            android.util.Log.w("CallerTune", "Could not create " + folder);
        }
        return folder;
    }

    public static File file(Context context, String type, String id) {
        return new File(folder(context), "CallerTune_" + type + "_" + id.substring(0, 8) + ".ctune");
    }

    private static String safe(String name) {
        String clean = name.replaceAll("[^\\p{L}\\p{M}\\p{N} ._()-]", "_");
        return clean.length() > 60 ? clean.substring(clean.length() - 60) : clean;
    }

    /** Pass a null track for replies and stop requests. Call off the main thread. */
    public static File write(Context context, String type, String id, String from, AudioTrack track,
                             String status) throws IOException {
        JSONObject header = new JSONObject();
        try {
            header.put("type", type).put("id", id).put("from", from).put("status", status);
            if (track != null) header.put("audio", track.name);
        } catch (JSONException e) {
            throw new IOException(e);
        }
        File target = file(context, type, id);
        boolean done = false;
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(target))) {
            out.writeUTF(MAGIC);
            out.writeUTF(header.toString());
            if (track != null) {
                try (InputStream in = context.getContentResolver().openInputStream(track.uri)) {
                    if (in == null) throw new IOException("The audio file is missing.");
                    copy(in, out);
                }
            }
            done = true;
        } finally {
            if (!done && target.exists() && !target.delete()) {
                android.util.Log.w("CallerTune", "Left over file: " + target);
            }
        }
        return target;
    }

    /** Reads a file from someone else, so everything in it is checked. Call off the main thread. */
    public static SharePackage read(Context context, Uri source) throws IOException {
        try (InputStream raw = context.getContentResolver().openInputStream(source)) {
            if (raw == null) throw new IOException("Could not open that file.");
            DataInputStream in = new DataInputStream(raw);
            if (!MAGIC.equals(in.readUTF())) throw new IOException("This is not a CallerTune file.");
            JSONObject header = new JSONObject(in.readUTF());
            SharePackage p = new SharePackage();
            p.type = header.getString("type");
            p.id = UUID.fromString(header.getString("id")).toString();
            p.from = header.optString("from", "Someone").trim();
            if (p.from.length() > 40) p.from = p.from.substring(0, 40);
            p.status = header.optString("status");
            if (p.type.equals(REQUEST)) {
                p.audioName = safe(header.getString("audio"));
                p.audio = new File(folder(context), p.id.substring(0, 8) + " " + p.audioName);
                try (OutputStream out = new FileOutputStream(p.audio)) {
                    copy(in, out);
                }
            } else if (!p.type.equals(REPLY) && !p.type.equals(STOP)) {
                throw new IOException("This file needs a newer CallerTune.");
            }
            return p;
        } catch (java.io.EOFException | java.io.UTFDataFormatException | JSONException
                 | IllegalArgumentException | SecurityException e) {
            throw new IOException("This is not a CallerTune file, or it is damaged.", e);
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[16384];
        long total = 0;
        int count;
        while ((count = in.read(buffer)) != -1) {
            total += count;
            if (total > MAX_AUDIO) throw new IOException("Audio over 15 MB is too large to share.");
            out.write(buffer, 0, count);
        }
    }
}