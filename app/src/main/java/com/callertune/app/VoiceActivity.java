package com.callertune.app;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A voice assistant for someone standing at this phone. It listens, thinks with the local
 * model and speaks. Nothing is recorded or saved; the transcript goes when the screen closes.
 */
public class VoiceActivity extends BaseActivity {
    private static final int MIC = 41;
    private static final String COMMANDS = "pkg update && pkg upgrade\n"
            + "pkg install llama-cpp\n"
            + "llama-server -hf Qwen/Qwen2.5-0.5B-Instruct-GGUF:Q4_K_M -c 2048 -t 4 --host 127.0.0.1 --port 8080";
    private static final String GREETING = "Hello, I am an AI assistant. Please tell me your name and message.";
    private static final String RULES = "You are a polite AI voice assistant taking a message for the phone owner. "
            + "Answer in one or two short sentences. Ask for the person's name and reason if missing. "
            + "Never invent facts or make promises for the owner. Never ask for or share passwords, OTPs "
            + "or payment details. Facts you may share: ";

    private SharedPreferences settings;
    private SpeechRecognizer ears;
    private TextToSpeech phoneVoice;
    private boolean phoneVoiceReady;
    private MediaPlayer player;
    private JSONArray talk = new JSONArray();
    private final StringBuilder shown = new StringBuilder();
    private boolean thinking;
    /** Goes up when the screen is left or cleared, so late answers are dropped. */
    private int session;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_voice);
        settings = getSharedPreferences("voice", MODE_PRIVATE);
        phoneVoice = new TextToSpeech(getApplicationContext(),
                status -> phoneVoiceReady = status == TextToSpeech.SUCCESS);
        setText(R.id.voiceCommands, COMMANDS);

        CheckBox hindi = findViewById(R.id.hindi);
        hindi.setChecked(settings.getBoolean("hindi", false));
        hindi.setOnCheckedChangeListener((b, on) -> settings.edit().putBoolean("hindi", on).apply());
        CheckBox online = findViewById(R.id.online);
        online.setChecked(settings.getBoolean("online", false));
        online.setOnCheckedChangeListener((b, on) -> settings.edit().putBoolean("online", on).apply());

        findViewById(R.id.greet).setOnClickListener(v -> {
            clear();
            add("Assistant", GREETING);
            say(GREETING);
        });
        findViewById(R.id.talk).setOnClickListener(v -> listen());
        findViewById(R.id.clear).setOnClickListener(v -> clear());
        findViewById(R.id.saveKey).setOnClickListener(v -> saveKey());
        findViewById(R.id.chooseVoice).setOnClickListener(v -> chooseVoice());
        findViewById(R.id.deleteKey).setOnClickListener(v -> {
            KeyVault.delete(this);
            online.setChecked(false);
            showKeyState();
        });
        findViewById(R.id.copyVoice).setOnClickListener(v -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("Setup", COMMANDS));
            toast("Copied. Paste into Termux one line at a time.");
        });
        showKeyState();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onPause() {
        stopAll();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        phoneVoice.shutdown();
        super.onDestroy();
    }

    private void stopAll() {
        session++;
        thinking = false;
        if (ears != null) {
            ears.destroy();
            ears = null;
        }
        stopSpeaking();
        setText(R.id.voiceState, "Ready");
    }

    private void stopSpeaking() {
        phoneVoice.stop();
        if (player != null) {
            player.release();
            player = null;
        }
    }

    private void clear() {
        stopAll();
        talk = new JSONArray();
        shown.setLength(0);
        setText(R.id.transcript, "");
    }

    private void add(String who, String text) {
        shown.append(who).append(": ").append(text).append("\n\n");
        setText(R.id.transcript, shown);
    }

    private Locale locale() {
        return new Locale(settings.getBoolean("hindi", false) ? "hi" : "en", "IN");
    }

    private void listen() {
        if (thinking) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
            return;
        }
        stopAll();
        boolean onDevice = Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this);
        if (!onDevice && !SpeechRecognizer.isRecognitionAvailable(this)) {
            setText(R.id.voiceState, "This phone has no speech recognition service.");
            return;
        }
        ears = onDevice ? SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
                : SpeechRecognizer.createSpeechRecognizer(this);
        ears.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                setText(R.id.voiceState, onDevice ? "Listening on this phone…"
                        : "Listening with your phone's speech service (it may use the internet)…");
            }

            @Override
            public void onResults(Bundle results) {
                ArrayList<String> heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (heard == null || heard.isEmpty()) setText(R.id.voiceState, "I did not catch that.");
                else think(heard.get(0));
            }

            @Override
            public void onError(int error) {
                if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    setText(R.id.voiceState, "I did not catch that. Tap and speak again.");
                } else if (error == 12 || error == 13) {
                    setText(R.id.voiceState, "This language is not available offline. Download it in your "
                            + "phone's speech settings.");
                } else {
                    setText(R.id.voiceState, "Speech recognition failed (error " + error + ").");
                }
            }

            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float level) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onPartialResults(Bundle partial) { }
            @Override public void onEvent(int type, Bundle params) { }
        });
        ears.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale().toLanguageTag())
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true));
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code != MIC || results.length == 0) return;
        if (results[0] == PackageManager.PERMISSION_GRANTED) listen();
        else PermissionManager.explainDenied(this, "The assistant needs the microphone to hear the person.");
    }

    private void think(String heard) {
        add("Person", heard);
        setText(R.id.voiceState, "Thinking…");
        thinking = true;
        int mine = session;
        String facts = new AssistantStore(this).facts();
        String language = settings.getBoolean("hindi", false) ? " Reply in Hindi." : " Reply in English.";
        JSONArray messages = new JSONArray();
        try {
            talk.put(new JSONObject().put("role", "user").put("content", heard));
            messages.put(new JSONObject().put("role", "system")
                    .put("content", RULES + (facts.isEmpty() ? "none." : facts) + language));
            // Only the last few turns, so the small model stays quick.
            for (int i = Math.max(0, talk.length() - 6); i < talk.length(); i++) messages.put(talk.get(i));
        } catch (JSONException e) {
            thinking = false;
            setText(R.id.voiceState, "Could not prepare the question.");
            return;
        }
        new Thread(() -> {
            String answer = null;
            String problem = null;
            try {
                answer = LocalAi.chat(messages).trim();
            } catch (IOException e) {
                problem = "Could not reach the local AI. Start it in Termux.";
            } catch (JSONException e) {
                problem = "The model gave an unusable answer.";
            }
            String reply = answer;
            String error = problem;
            runOnUiThread(() -> {
                if (mine != session || isDestroyed()) return;
                thinking = false;
                if (error != null || reply.isEmpty()) {
                    setText(R.id.voiceState, error != null ? error : "The model said nothing. Try again.");
                    return;
                }
                try {
                    talk.put(new JSONObject().put("role", "assistant").put("content", reply));
                } catch (JSONException e) {
                    android.util.Log.w("CallerTune", "Reply not kept", e);
                }
                add("Assistant", reply);
                say(reply);
            });
        }).start();
    }

    /** Online voice when switched on and set up; otherwise, or if it fails, the phone's voice. */
    private void say(String text) {
        stopSpeaking();
        String key = KeyVault.load(this);
        String voiceId = settings.getString("voiceId", null);
        if (!settings.getBoolean("online", false) || key == null || voiceId == null) {
            sayOffline(text, "Speaking with the phone's voice");
            return;
        }
        setText(R.id.voiceState, "Getting the online voice…");
        int mine = session;
        new Thread(() -> {
            File file = new File(getCacheDir(), "reply.mp3");
            String problem = null;
            try {
                byte[] audio = ElevenLabs.speak(key, voiceId, text);
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(audio);
                }
            } catch (IOException | JSONException e) {
                problem = e.getMessage();
            }
            String error = problem;
            runOnUiThread(() -> {
                if (mine != session || isDestroyed()) return;
                if (error != null) {
                    sayOffline(text, "Online voice failed: " + error + " Using the phone's voice");
                    return;
                }
                player = new MediaPlayer();
                try {
                    player.setDataSource(file.getPath());
                    player.prepare();
                    player.setOnCompletionListener(p -> setText(R.id.voiceState, "Ready"));
                    player.start();
                    setText(R.id.voiceState, "Speaking with ElevenLabs");
                } catch (IOException e) {
                    sayOffline(text, "Could not play the online voice. Using the phone's voice");
                }
            });
        }).start();
    }

    private void sayOffline(String text, String status) {
        if (!phoneVoiceReady) {
            setText(R.id.voiceState, "The phone's voice is not ready. Try again.");
            return;
        }
        Locale wanted = locale();
        phoneVoice.setLanguage(wanted);
        if (phoneVoice.getVoices() != null) {
            for (Voice v : phoneVoice.getVoices()) {
                if (!v.isNetworkConnectionRequired() && v.getLocale().getLanguage().equals(wanted.getLanguage())
                        && v.getLocale().getCountry().equals(wanted.getCountry())) {
                    phoneVoice.setVoice(v);
                    break;
                }
            }
        }
        phoneVoice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reply");
        setText(R.id.voiceState, status);
    }

    private void showKeyState() {
        String voice = settings.getString("voiceName", "none chosen");
        setText(R.id.keyState, KeyVault.load(this) == null ? "No key saved."
                : "Key saved. Voice: " + voice);
    }

    private void saveKey() {
        EditText field = findViewById(R.id.apiKey);
        String key = field.getText().toString().trim();
        if (key.isEmpty()) {
            toast("Paste your key first.");
            return;
        }
        try {
            KeyVault.save(this, key);
            field.setText("");
            showKeyState();
        } catch (GeneralSecurityException | IOException e) {
            toast("Could not save the key on this phone.");
        }
    }

    private void chooseVoice() {
        String key = KeyVault.load(this);
        if (key == null) {
            toast("Save your key first.");
            return;
        }
        setText(R.id.keyState, "Loading your voices…");
        runAsync(() -> {
            try {
                return (Object) ElevenLabs.voices(key);
            } catch (IOException e) {
                return e.getMessage();
            }
        }, result -> {
            showKeyState();
            if (result instanceof String) {
                toast((String) result);
                return;
            }
            @SuppressWarnings("unchecked")
            List<ElevenLabs.Voice> voices = (List<ElevenLabs.Voice>) result;
            String[] names = new String[voices.size()];
            for (int i = 0; i < names.length; i++) names[i] = voices.get(i).label;
            new AlertDialog.Builder(this).setTitle("Choose a voice (premade ones work on free)")
                    .setItems(names, (d, which) -> {
                        settings.edit().putString("voiceId", voices.get(which).id)
                                .putString("voiceName", names[which]).apply();
                        showKeyState();
                    }).show();
        });
    }
}