package com.safarawaz.app;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements TextToSpeech.OnInitListener {

    private static final String PREFS_NAME = "SafarAwazPrefs";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_IS_ACTIVE = "is_active";
    private static final int REQ_SPEECH = 101;
    private static final int REQ_MIC_PERM = 202;

    private SharedPreferences prefs;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;

    private String userName = "";
    private boolean isActive = false;

    private TextView tvUserStatus, tvNetStatus, tvLiveAlert;
    private Button btnVoiceCmd, btnTestVoiceVib, btnChangeName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            acquireSafeWakeLock();
            initTextToSpeech();
            buildHighContrastUI();
            checkAudioPermission();

            userName = prefs.getString(KEY_USER_NAME, "").trim();
            isActive = prefs.getBoolean(KEY_IS_ACTIVE, false);

            if (userName.isEmpty()) {
                showNameDialog(false);
            } else {
                refreshUI();
                if (isInternetConnected()) {
                    speakOnline("Assalam-o-Alaikum " + userName + ", SafarAwaz tayar hai.");
                } else {
                    vibrateOnly(new long[]{0, 180});
                    setAlertText("Offline Mode: " + userName + ", internet band hai, sirf vibration chalegi.");
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "App start karte waqt masla aaya", Toast.LENGTH_SHORT).show();
        }
    }

    private void initTextToSpeech() {
        try {
            tts = new TextToSpeech(this, this);
        } catch (Exception e) {
            ttsReady = false;
        }
    }

    private void acquireSafeWakeLock() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafarAwaz:WakeLock");
                wakeLock.setReferenceCounted(false);
                wakeLock.acquire(10 * 60 * 1000L);
            }
        } catch (Exception ignored) {
        }
    }

    private void buildHighContrastUI() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#070D1D"));
        root.setPadding(36, 48, 36, 36);

        tvUserStatus = new TextView(this);
        tvUserStatus.setTextColor(Color.parseColor("#FFD166"));
        tvUserStatus.setTextSize(20f);
        tvUserStatus.setPadding(20, 20, 20, 12);

        tvNetStatus = new TextView(this);
        tvNetStatus.setTextColor(Color.parseColor("#06D6A0"));
        tvNetStatus.setTextSize(16f);
        tvNetStatus.setPadding(20, 0, 20, 24);

        tvLiveAlert = new TextView(this);
        tvLiveAlert.setTextColor(Color.WHITE);
        tvLiveAlert.setBackgroundColor(Color.parseColor("#132242"));
        tvLiveAlert.setTextSize(18f);
        tvLiveAlert.setPadding(28, 36, 28, 36);
        tvLiveAlert.setMinHeight(220);

        btnVoiceCmd = createActionButton("Bol Kar Command Dein", "#118AB2");
        btnTestVoiceVib = createActionButton("Test Voice & Vibrate", "#06D6A0");
        btnChangeName = createActionButton("Naam Badlein", "#EF476F");

        btnVoiceCmd.setOnClickListener(v -> startVoiceRecognition());

        btnTestVoiceVib.setOnClickListener(v -> {
            vibrateOnly(new long[]{0, 200, 100, 200});
            if (isInternetConnected()) {
                String msg = "Ji haan " + safeName() + ", voice aur vibration bilkul sahi kaam kar rahe hain.";
                setAlertText(msg);
                speakOnline(msg);
            } else {
                setAlertText("Offline Mode: Sirf vibration chali (internet band hai).");
            }
        });

        btnChangeName.setOnClickListener(v -> showNameDialog(true));

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        btnParams.setMargins(0, 24, 0, 0);

        root.addView(tvUserStatus);
        root.addView(tvNetStatus);
        root.addView(tvLiveAlert);
        root.addView(btnVoiceCmd, btnParams);
        root.addView(btnTestVoiceVib, btnParams);
        root.addView(btnChangeName, btnParams);

        setContentView(root);
    }

    private Button createActionButton(String text, String hexColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor("#070D1D"));
        btn.setBackgroundColor(Color.parseColor(hexColor));
        btn.setTextSize(17f);
        btn.setPadding(24, 34, 24, 34);
        return btn;
    }

    private void showNameDialog(boolean isEditing) {
        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle(isEditing ? "Apna Naam Badlein" : "Pehli Baar Setup: Apna Naam Likhein");
            builder.setCancelable(isEditing);

            final EditText input = new EditText(this);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            input.setHint("Maslan: Usman, Ali, Ayesha");
            if (!userName.isEmpty()) {
                input.setText(userName);
            }
            builder.setView(input);

            builder.setPositiveButton("Save", (dialog, which) -> {
                String entered = input.getText().toString().trim();
                if (entered.isEmpty()) {
                    entered = "Dost";
                }
                userName = entered;
                prefs.edit().putString(KEY_USER_NAME, userName).apply();
                refreshUI();
                vibrateOnly(new long[]{0, 180});
                String msg = "Ji haan " + userName + ", aapka naam save ho gaya hai.";
                setAlertText(msg);
                if (isInternetConnected()) {
                    speakOnline(msg);
                }
            });

            if (isEditing) {
                builder.setNegativeButton("Cancel", null);
            }
            builder.show();
        } catch (Exception ignored) {
        }
    }

    private void activateModeStrict() {
        isActive = true;
        prefs.edit().putBoolean(KEY_IS_ACTIVE, true).apply();
        refreshUI();
        vibrateOnly(new long[]{0, 260, 120, 260});

        String msg = "Ji haan " + safeName() + ", main active ho gayi hoon, chalein safar shuru karein.";
        setAlertText(msg);
        if (isInternetConnected()) {
            speakOnline(msg);
        }
    }

    private void deactivateModeStrict() {
        isActive = false;
        prefs.edit().putBoolean(KEY_IS_ACTIVE, false).apply();
        refreshUI();
        vibrateOnly(new long[]{0, 320});

        String msg = safeName() + ", app off ho gayi hai.";
        setAlertText(msg);
        if (isInternetConnected()) {
            speakOnline(msg);
        }
    }

    private void startVoiceRecognition() {
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK");
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, safeName() + ", command bolein (Active ya Off)");
            startActivityForResult(intent, REQ_SPEECH);
        } catch (Exception e) {
            vibrateOnly(new long[]{0, 150});
            setAlertText("Voice recognition is device par available nahi hai.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                String spoken = matches.get(0).toLowerCase(Locale.ROOT).trim();
                setAlertText("Suni gayi command: " + spoken);

                if (spoken.contains("active") || spoken.contains("start") || spoken.contains("shuru") || spoken.contains("on")) {
                    activateModeStrict();
                } else if (spoken.contains("off") || spoken.contains("band") || spoken.contains("roko") || spoken.contains("stop")) {
                    deactivateModeStrict();
                } else {
                    vibrateOnly(new long[]{0, 180});
                    if (isInternetConnected()) {
                        speakOnline(safeName() + ", command samajh aayi: " + spoken);
                    }
                }
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean online = isInternetConnected();

        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            if (online) {
                activateModeStrict();
            } else {
                vibrateOnly(new long[]{0, 220, 100, 220});
                setAlertText("Offline Mode: Volume + par sirf vibration chali.");
            }
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (!online) {
                isActive = true;
                prefs.edit().putBoolean(KEY_IS_ACTIVE, true).apply();
                refreshUI();
                vibrateOnly(new long[]{0, 350, 150, 350});
                setAlertText("Offline Active: " + safeName() + ", internet OFF hai — sirf vibration chal rahi hai.");
            } else {
                deactivateModeStrict();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void speakOnline(String text) {
        if (!isInternetConnected()) {
            return;
        }
        try {
            if (ttsReady && tts != null && text != null && !text.isEmpty()) {
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "SAFAR_AWAZ_UTTERANCE");
            }
        } catch (Exception ignored) {
        }
    }

    private void vibrateOnly(long[] pattern) {
        try {
            if (vibrator == null || !vibrator.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
            } else {
                vibrator.vibrate(pattern, -1);
            }
        } catch (Exception ignored) {
        }
    }

    private boolean isInternetConnected() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    private String safeName() {
        return (userName == null || userName.isEmpty()) ? "Dost" : userName;
    }

    private void setAlertText(String text) {
        if (tvLiveAlert != null) {
            tvLiveAlert.setText(text);
        }
    }

    private void refreshUI() {
        String stateLabel = isActive ? "ACTIVE" : "STANDBY";
        if (tvUserStatus != null) {
            tvUserStatus.setText("USER: " + safeName() + "  |  MODE: " + stateLabel);
        }
        if (tvNetStatus != null) {
            tvNetStatus.setText(isInternetConnected()
                    ? "INTERNET: ONLINE (Voice + Vibration)"
                    : "INTERNET: OFFLINE (Vibration Only)");
        }
    }

    private void checkAudioPermission() {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC_PERM);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            int res = tts.setLanguage(new Locale("ur", "PK"));
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(new Locale("ur"));
            }
            ttsReady = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        acquireSafeWakeLock();
        refreshUI();
    }

    @Override
    protected void onDestroy() {
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }
}
