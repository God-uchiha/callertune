package com.callertune.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;

/**
 * Reads the hosted update.json. Runs off the main thread and answers on it.
 * It is gentle on the server: it asks "has this changed?" with the saved ETag (a 304 answer costs
 * almost nothing), lets caches serve the file, and waits longer after a server problem.
 */
public final class UpdateChecker {
    public interface Callback {
        /** Exactly one of info and error is not null. */
        void done(UpdateInfo info, String error);
    }

    private static final class Reply {
        String body;
        String etag = "";
        boolean notModified;
    }

    /** The server said it is busy (429 or 503), maybe with how long to wait. */
    private static final class Busy extends IOException {
        final long retryMillis;

        Busy(String message, long retryMillis) {
            super(message);
            this.retryMillis = retryMillis;
        }
    }

    private UpdateChecker() {
    }

    public static void check(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        UpdateStore store = new UpdateStore(app);
        String url = store.manifestUrl();
        Handler main = new Handler(Looper.getMainLooper());
        if (url.isEmpty()) {
            main.post(() -> callback.done(null, "No update address is set. Enter the https address "
                    + "of your update.json below."));
            return;
        }
        new Thread(() -> {
            UpdateInfo info = null;
            String error = null;
            try {
                UpdateInfo cached = store.cached();
                // Only ask "has it changed?" when there is a saved copy to fall back on.
                Reply reply = fetch(url, cached == null ? "" : store.etag());
                if (reply.notModified && cached != null) {
                    info = cached;
                } else {
                    info = UpdateInfo.parse(reply.body);
                    store.setCached(info.raw);
                    store.setEtag(reply.etag);
                }
                store.setChecked(System.currentTimeMillis());
                store.noteSuccess();
            } catch (UnknownHostException | SocketTimeoutException e) {
                // Being offline is normal and is not the server's fault, so there is no waiting period.
                error = "No internet connection. Try again when you are online.";
            } catch (Busy e) {
                store.noteFailure(e.retryMillis);
                error = "The update server is busy. Try again a little later.";
            } catch (IOException e) {
                store.noteFailure(0);
                error = "Could not read the update file: " + e.getMessage();
            } catch (JSONException e) {
                store.noteFailure(0);
                error = "The update file is not valid. It needs at least a versionCode number.";
            } catch (RuntimeException e) {
                // Any other surprise must not end the app from a background thread.
                store.noteFailure(0);
                Diagnostics.problem("Update check", e);
                error = "The update check failed unexpectedly. Try again later.";
            }
            UpdateInfo result = info;
            String problem = error;
            if (problem != null) store.log("Check failed: " + problem);
            main.post(() -> callback.done(result, problem));
        }).start();
    }

    private static Reply fetch(String address, String etag) throws IOException {
        if (!address.startsWith("https://")) throw new IOException("the address must start with https://");
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        if (!etag.isEmpty()) c.setRequestProperty("If-None-Match", etag);
        try {
            int code = c.getResponseCode();
            Reply reply = new Reply();
            if (code == 304) {
                reply.notModified = true;
                return reply;
            }
            if (code == 429 || code == 503) throw new Busy("the server answered " + code, retryAfter(c));
            if (code != 200) throw new IOException("the server answered " + code);
            String tag = c.getHeaderField("ETag");
            reply.etag = tag == null ? "" : tag;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    out.write(buffer, 0, n);
                    if (out.size() > 65536) throw new IOException("the file is far too large");
                }
                reply.body = out.toString(StandardCharsets.UTF_8.name());
            }
            return reply;
        } finally {
            c.disconnect();
        }
    }

    /** The Retry-After header in milliseconds, or 0 when it is missing or not a number of seconds. */
    private static long retryAfter(HttpURLConnection c) {
        String header = c.getHeaderField("Retry-After");
        if (header == null) return 0;
        try {
            return Math.max(0, Long.parseLong(header.trim())) * 1000L;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}