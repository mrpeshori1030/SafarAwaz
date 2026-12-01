```java
package com.safarawaz.app;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.PowerManager;
import android.os.Vibrator;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements TextToSpeech.OnInitListener {

    private static final int REQ_CODE_SPEECH_INPUT = 100;
    private static final int PERMISSION_REQUEST_RECORD_AUDIO = 200;

    private SharedPreferences prefs;
    private static final String PREFS_NAME = "SafarAwazPrefs";
    private static final String KEY_NAME = "userName";

    private TextView tvGreeting, tvStatus, tvAlert;
    private Button btnChangeName, btnVoiceCommand;
    private LinearLayout cardContainer;

    private TextToSpeech tts;
    private Vibrator vibrator;
    private ConnectivityManager connectivityManager;

    private boolean modeActive = false;
    private String userName = "";

    private PowerManager.WakeLock wakeLock;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Keep screen on while activity is visible (partial wake lock also implemented)
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // Setup UI programmatically
        setupUI();

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);

        userName = prefs.getString(KEY_NAME, null);
        if (userName == null) {
            askForNameDialog();
        } else {
            updateGreeting();
        }

        tts = new TextToSpeech(this, this);

        // Partial WakeLock
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafarAwaz:WakeLockTag");
                wakeLock.acquire(10 * 60 * 1000L /*10 minutes max*/);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Button Listeners
        btnChangeName.setOnClickListener(v -> askForNameDialog());

        btnVoiceCommand.setOnClickListener(v -> startVoiceRecognition());
    }

    private void setupUI() {
        // Root layout
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 48);
        root.setBackgroundColor(Color.WHITE);

        // Card container (with gradient background and rounded corners)
        cardContainer = new LinearLayout(this);
        cardContainer.setOrientation(LinearLayout.VERTICAL);
        cardContainer.setPadding(32, 32, 32, 32);
        GradientDrawable cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#FF6A00"), Color.parseColor("#FFD500")});
        cardBg.setCornerRadius(32f);
        cardContainer.setBackground(cardBg);
        root.addView(cardContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // Greeting TextView
        tvGreeting = new TextView(this);
        tvGreeting.setTextColor(Color.WHITE);
        tvGreeting.setTextSize(26f);
        tvGreeting.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvGreeting.setPadding(0, 0, 0, 20);
        cardContainer.addView(tvGreeting);

        // Status TextView
        tvStatus = new TextView(this);
        tvStatus.setTextColor(Color.WHITE);
        tvStatus.setTextSize(18f);
        tvStatus.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC);
        tvStatus.setPadding(0, 0, 0, 20);
        cardContainer.addView(tvStatus);

        // Alert TextView (bright badge style)
        tvAlert = new TextView(this);
        tvAlert.setTextColor(Color.WHITE);
        tvAlert.setTextSize(16f);
        tvAlert.setTypeface(Typeface.DEFAULT_BOLD);
        tvAlert.setPadding(16, 8, 16, 8);
        tvAlert.setBackgroundColor(Color.parseColor("#D50000")); // Red badge
        tvAlert.setVisibility(View.GONE);
        cardContainer.addView(tvAlert);

        // Change Name Button (bright gradient & rounded)
        btnChangeName = new Button(this);
        btnChangeName.setText("نام تبدیل کریں"); // "Change Name" in Urdu
        GradientDrawable btnBg1 = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#00C6FF"), Color.parseColor("#0072FF")});
        btnBg1.setCornerRadius(48f);
        btnChangeName.setBackground(btnBg1);
        btnChangeName.setTextColor(Color.WHITE);
        btnChangeName.setTextSize(18f);
        btnChangeName.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        root.addView(btnChangeName, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // Voice Command Button
        btnVoiceCommand = new Button(this);
        btnVoiceCommand.setText("آواز سے کمانڈ دیں"); // "Give Command by Voice" in Urdu
        GradientDrawable btnBg2 = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#FF416C"), Color.parseColor("#FF4B2B")});
        btnBg2.setCornerRadius(48f);
        btnVoiceCommand.setBackground(btnBg2);
        btnVoiceCommand.setTextColor(Color.WHITE);
        btnVoiceCommand.setTextSize(18f);
        btnVoiceCommand.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams btnVoiceLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        btnVoiceLp.topMargin = 32;
        root.addView(btnVoiceCommand, btnVoiceLp);

        setContentView(root);
    }

    private void askForNameDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("براہ کرم اپنا نام درج کریں"); // "Please enter your name"

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint("آپ کا نام");
        input.setTypeface(Typeface.SANS_SERIF);
        input.setPadding(24, 24, 24, 24);
        builder.setView(input);

        builder.setCancelable(false);

        builder.setPositiveButton("محفوظ کریں", (dialog, which) -> {
            String enteredName = input.getText().toString().trim();
            if (enteredName.isEmpty()) {
                Toast.makeText(MainActivity.this, "نام خالی نہیں ہو سکتا", Toast.LENGTH_SHORT).show(); // "Name can't be empty"
                askForNameDialog();
            } else {
                userName = enteredName;
                prefs.edit().putString(KEY_NAME, userName).apply();
                updateGreeting();
            }
        });

        builder.show();
    }

    private void updateGreeting() {
        tvGreeting.setText("السلام علیکم، " + userName);
        updateStatus();
    }

    private void updateStatus() {
        String modeText = modeActive ? "موڈ فعال ہے۔" : "موڈ غیر فعال ہے۔"; // "Mode Active" / "Mode Inactive"
        tvStatus.setText(modeText);
        tvAlert.setVisibility(View.GONE);
    }

    private void showAlert(String message) {
        tvAlert.setText(message);
        tvAlert.setVisibility(View.VISIBLE);
    }

    private void startVoiceRecognition() {
        try {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, PERMISSION_REQUEST_RECORD_AUDIO);
                return;
            }

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, new Locale("ur", "PK"));
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "براہ کرم کمانڈ بولیں..."); // "Please say a command"
            startActivityForResult(intent, REQ_CODE_SPEECH_INPUT);
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "آواز کی پہچان میں مسئلہ ہوا", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isOnline() {
        try {
            NetworkInfo netInfo = connectivityManager.getActiveNetworkInfo();
            return netInfo != null && netInfo.isConnected();
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void activateMode() {
        modeActive = true;
        updateStatus();

        String message = "جی ہاں " + userName + "، میں ایکٹو ہو گئی ہوں، چلیں سفر شروع کریں۔";

        if (isOnline()) {
            safeVibrate(100);
            safeSpeak(message);
            showAlert(message);
        } else {
            safeVibrate(300);
            showAlert("آن لائن نہیں، " + userName + "، صرف کمپن دکھایا گیا ہے۔"); // "Offline, only vibration shown"
        }
    }

    private void deactivateMode() {
        modeActive = false;
        updateStatus();

        String message = userName + "، ایپ آف ہو گئی ہے۔";

        if (isOnline()) {
            safeVibrate(100);
            safeSpeak(message);
            showAlert(message);
        } else {
            safeVibrate(400);
            showAlert("آن لائن نہیں، ایپ آف ہے۔");
        }
    }

    // Vibrate safely
    private void safeVibrate(int durationMs) {
        try {
            if (vibrator != null) vibrator.vibrate(durationMs);
        } catch (Exception ignored) {
        }
    }

    // Speak text safely
    private void safeSpeak(String text) {
        try {
            if (tts != null && !text.isEmpty() && isOnline()) {
                tts.setLanguage(new Locale("ur", "PK"));
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "SafarAwazTTS");
            }
        } catch (Exception ignored) {
        }
    }

    private void handleCommand(String command) {
        if (command == null) return;
        command = command.trim().toLowerCase(new Locale("ur", "PK"));

        if (command.isEmpty()) return;

        // Activate commands
        if (command.contains("active") || command.contains("start") || command.contains("shuru") || command.contains("on") || command.contains("شروع")) {
            activateMode();
            return;
        }

        // Deactivate commands
        if (command.contains("off") || command.contains("band") || command.contains("roko") || command.contains("stop") || command.contains("بند") || command.contains("رکو")) {
            deactivateMode();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CODE_SPEECH_INPUT && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && results.size() > 0) {
                handleCommand(results.get(0));
            }
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            try {
                tts.setLanguage(new Locale("ur", "PK"));
                tts.setSpeechRate(1.0f);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean online = isOnline();

        switch (keyCode) {
            case KeyEvent.KEYCODE_VOLUME_UP:
                if (online) {
                    activateMode();
                } else {
                    safeVibrate(300);
                    showAlert("آپ آف لائن ہیں، صرف کمپن دکھایا گیا ہے۔");
                }
                return true;

            case KeyEvent.KEYCODE_VOLUME_DOWN:
                if (!online) {
                    modeActive = true;
                    updateStatus();
                    // strong vibration no voice
                    safeVibrate(800);
                    showAlert("آپ آف لائن ہیں، ایکٹو موڈ کمپن کے ساتھ فعال ہو گیا ہے۔");
                } else {
                    deactivateMode();
                }
                return true;

            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
        } catch (Exception ignored) {
        }

        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
                wakeLock = null;
            }
        } catch (Exception ignored) {
        }

        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == PERMISSION_REQUEST_RECORD_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceRecognition();
            } else {
                Toast.makeText(this, "رہنمائی کے لیے مائیکروفون کی اجازت ضروری ہے۔", Toast.LENGTH_LONG).show();
            }
        } else {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
    }
}
```
This `MainActivity.java` includes:

- Programmatic UI with bright gradients, rounded corners, and clear Urdu text.
- SharedPreferences for saving/changing user name.
- Urdu voice recognition and TTS commands with proper messages.
- Online/offline distinction with vibration and voice accordingly.
- Volume keys trigger activate/deactivate logic with proper offline/online behavior.
- Safe try/catch blocks and WakeLock partial acquire/release.
- Clean and complete without placeholders or missing methods, fully functional as requested.
