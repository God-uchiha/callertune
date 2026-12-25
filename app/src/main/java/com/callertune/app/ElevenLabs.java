package com.callertune.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The optional online voice. Only the text to be spoken is sent. Call off the main thread. */
public class ElevenLabs {
    private static final String SERVER = "https://api.elevenlabs.io";

    public static class Voice {
        public final String id;
        public final String label;

        Voice(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    private static HttpURLConnection connect(String path, String key) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(SERVER + path).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(20000);
        c.setRequestProperty("xi-api-key", key);
        return c;
    }

    private static byte[] read(HttpURLConnection c) throws IOException {
        int code = c.getResponseCode();
        if (code == 401) throw new IOException("ElevenLabs refused the key, or the key lacks this permission.");
        if (code == 402) throw new IOException("This voice needs a paid plan. Choose a premade voice.");
        if (code == 429) throw new IOException("ElevenLabs limit reached. Try again later.");
        if (code != 200) throw new IOException("ElevenLabs answered with error " + code + ".");
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    public static List<Voice> voices(String key) throws IOException, JSONException {
        HttpURLConnection c = connect("/v2/voices?page_size=50", key);
        try {
            JSONArray all = new JSONObject(new String(read(c), StandardCharsets.UTF_8)).getJSONArray("voices");
            List<Voice> result = new ArrayList<>();
            for (int i = 0; i < all.length(); i++) {
                JSONObject v = all.getJSONObject(i);
                result.add(new Voice(v.getString("voice_id"),
                        v.optString("name", "Voice") + " (" + v.optString("category", "other") + ")"));
            }
            return result;
        } finally {
            c.disconnect();
        }
    }

    /** Returns MP3 bytes. */
    public static byte[] speak(String key, String voiceId, String text) throws IOException, JSONException {
        HttpURLConnection c = connect("/v1/text-to-speech/" + voiceId + "?output_format=mp3_22050_32", key);
        try {
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setDoOutput(true);
            JSONObject body = new JSONObject().put("text", text).put("model_id", "eleven_flash_v2_5");
            try (OutputStream out = c.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            return read(c);
        } finally {
            c.disconnect();
        }
    }
}