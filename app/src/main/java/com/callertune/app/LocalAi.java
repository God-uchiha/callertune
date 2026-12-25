package com.callertune.app;

import android.content.Context;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.Collections;

/** Runs a small Qwen model inside the app. Nothing leaves the phone. */
public class LocalAi {
    static final String FILE = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm";
    static final String URL = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/" + FILE;

    private static Context app;
    private static Engine engine;

    static void use(Context context) {
        app = context.getApplicationContext();
    }

    static File model(Context context) {
        return new File(context.getExternalFilesDir(null), FILE);
    }

    /** True once the download has finished completely. */
    static boolean installed(Context context) {
        return model(context).length() > 300_000_000L
                && context.getSharedPreferences("model", Context.MODE_PRIVATE).getLong("download", -1) == -1;
    }

    public static boolean ready() {
        return app != null && installed(app);
    }

    /** A JSON answer to one message. Slow, so call off the main thread. */
    public static String ask(String system, String user) throws IOException, JSONException {
        return run(system, user, 300);
    }

    /** A short answer to a conversation. Slow, so call off the main thread. */
    public static String chat(JSONArray messages) throws IOException, JSONException {
        StringBuilder system = new StringBuilder(messages.getJSONObject(0).getString("content"));
        if (messages.length() > 2) system.append("\nThe conversation so far:");
        for (int i = 1; i < messages.length() - 1; i++) {
            JSONObject m = messages.getJSONObject(i);
            system.append('\n').append("user".equals(m.getString("role")) ? "Person: " : "You: ")
                    .append(m.getString("content"));
        }
        return run(system.toString(), messages.getJSONObject(messages.length() - 1).getString("content"), 120);
    }

    private static synchronized String run(String system, String user, int limit) throws IOException {
        if (!ready()) throw new IOException("Download the AI model first.");
        try {
            if (engine == null) {
                Engine loading = new Engine(new EngineConfig(model(app).getPath(), new Backend.CPU(),
                        null, null, 1024, null, app.getCacheDir().getPath()));
                loading.initialize();
                engine = loading;
            }
            // "/no_think" asks Qwen3 to answer directly.
            ConversationConfig config = new ConversationConfig(Contents.Companion.of(system + "\n/no_think"),
                    Collections.emptyList(), Collections.emptyList(), null, true, null,
                    Collections.emptyMap(), null, false, limit);
            try (Conversation conversation = engine.createConversation(config)) {
                String answer = conversation.sendMessage(user).toString();
                return answer.replaceAll("(?s)<think>.*?(</think>|$)", "").trim();
            }
        } catch (Exception | LinkageError e) {
            android.util.Log.e("CallerTune", "Local AI failed", e);
            throw new IOException("The AI model failed: " + e.getMessage());
        }
    }

    /** Frees the model's memory before its file is deleted. */
    static synchronized void unload() {
        if (engine != null) {
            engine.close();
            engine = null;
        }
    }
}