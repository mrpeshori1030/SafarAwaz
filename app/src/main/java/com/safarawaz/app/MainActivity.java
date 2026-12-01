package com.safarawaz.app;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity implements TextToSpeech.OnInitListener {

    private static final String PREFS_NAME = "SafarAwazPrefs";
    private static final String KEY_USER_NAME = "user_name";
    private static final String DEFAULT_NAME = "Dost";

    // High-contrast Pink HD Palette
    private static final int COLOR_BG_TOP = Color.parseColor("#3B0722");
    private static final int COLOR_BG_MID = Color.parseColor("#7A0E46");
    private static final int COLOR_BG_BOTTOM = Color.parseColor("#AD1457");
    private static final int COLOR_CARD_PINK = Color.parseColor("#540B31");
    private static final int COLOR_CARD_BRIGHT_PINK = Color.parseColor("#880E4F");
    private static final int COLOR_ACCENT_HOT_PINK = Color.parseColor("#FF2E93");
    private static final int COLOR_ACCENT_NEON_PINK = Color.parseColor("#FF6EC7");
    private static final int COLOR_SOFT_BLUSH = Color.parseColor("#FFD9EC");
    private static final int COLOR_WHITE = Color.parseColor("#FFFFFF");
    private static final int COLOR_BADGE_ONLINE = Color.parseColor("#00E676");
    private static final int COLOR_BADGE_OFFLINE = Color.parseColor("#FFAB00");
    private static final int COLOR_BADGE_ACTIVE = Color.parseColor("#FF4081");
    private static final int COLOR_BADGE_IDLE = Color.parseColor("#6A1B4D");
    private static final int COLOR_BTN_STOP = Color.parseColor("#D81B60");
    private static final int COLOR_DARK_TEXT = Color.parseColor("#2A0418");

    private SharedPreferences sharedPreferences;
    private TextToSpeech textToSpeech;
    private boolean isTtsReady = false;

    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private AlertDialog activeDialog;

    private boolean isAppActive = false;
    private String userName = DEFAULT_NAME;

    // UI Views
    private TextView tvUserName;
    private TextView tvNetworkBadge;
    private TextView tvModeBadge;
    private TextView tvWakeLockBadge;
    private TextView tvAlertMessage;
    private TextView tvLastCommand;
    private LinearLayout cardStatusBanner;
    private Button btnVoiceCommand;
    private Button btnActivate;
    private Button btnDeactivate;
    private Button btnChangeName;

    private ActivityResultLauncher<Intent> speechLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            if (getSupportActionBar() != null) {
                getSupportActionBar().hide();
            }
            Window window = getWindow();
            if (window != null) {
                window.setStatusBarColor(COLOR_BG_TOP);
                window.setNavigationBarColor(COLOR_BG_BOTTOM);
            }
        } catch (Exception ignored) {
        }

        try {
            sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            String savedName = sharedPreferences.getString(KEY_USER_NAME, "");
            if (savedName != null && !savedName.trim().isEmpty()) {
                userName = savedName.trim();
            }
        } catch (Exception ignored) {
            userName = DEFAULT_NAME;
        }

        initSystemServices();
        initSpeechLauncher();
        buildPinkHdUi();
        initTextToSpeech();
        registerNetworkMonitor();
        refreshUiState();

        try {
            String stored = sharedPreferences != null ? sharedPreferences.getString(KEY_USER_NAME, "") : "";
            if (stored == null || stored.trim().isEmpty()) {
                showNameInputDialog(false);
            }
        } catch (Exception ignored) {
        }
    }

    private void initSystemServices() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) {
                    vibrator = vm.getDefaultVibrator();
                }
            } else {
                vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            }
        } catch (Exception ignored) {
            vibrator = null;
        }

        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafarAwaz::TravelWakeLock");
                wakeLock.setReferenceCounted(false);
            }
        } catch (Exception ignored) {
            wakeLock = null;
        }

        try {
            connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        } catch (Exception ignored) {
            connectivityManager = null;
        }
    }

    private void initTextToSpeech() {
        try {
            textToSpeech = new TextToSpeech(getApplicationContext(), this);
        } catch (Exception e) {
            isTtsReady = false;
            textToSpeech = null;
        }
    }

    @Override
    public void onInit(int status) {
        try {
            if (status == TextToSpeech.SUCCESS && textToSpeech != null) {
                Locale urduLocale = new Locale("ur", "PK");
                int result = textToSpeech.setLanguage(urduLocale);
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    textToSpeech.setLanguage(Locale.getDefault());
                }
                textToSpeech.setSpeechRate(0.95f);
                textToSpeech.setPitch(1.05f);
                isTtsReady = true;
            } else {
                isTtsReady = false;
            }
        } catch (Exception e) {
            isTtsReady = false;
        }
    }

    private void initSpeechLauncher() {
        try {
            speechLauncher = registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        try {
                            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                                ArrayList<String> matches = result.getData()
                                        .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                                if (matches != null && !matches.isEmpty()) {
                                    processVoiceResults(matches);
                                } else {
                                    updateAlertText("Koi aawaz samajh nahi aayi. Dobara koshish karein.");
                                }
                            }
                        } catch (Exception e) {
                            updateAlertText("Voice result process karne mein masla aaya.");
                        }
                    }
            );
        } catch (Exception ignored) {
        }
    }

    private void buildPinkHdUi() {
        try {
            ScrollView scrollView = new ScrollView(this);
            scrollView.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
            scrollView.setFillViewport(true);

            GradientDrawable rootBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{COLOR_BG_TOP, COLOR_BG_MID, COLOR_BG_BOTTOM}
            );
            scrollView.setBackground(rootBg);

            LinearLayout rootLayout = new LinearLayout(this);
            rootLayout.setOrientation(LinearLayout.VERTICAL);
            rootLayout.setPadding(dp(18), dp(22), dp(18), dp(28));
            rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            ));

            // 1. Header Card (App Title + User Greeting + Change Name)
            LinearLayout headerCard = createStyledCard(
                    new int[]{Color.parseColor("#6A0D3D"), Color.parseColor("#AD1457")},
                    COLOR_ACCENT_NEON_PINK,
                    24,
                    18
            );

            LinearLayout titleRow = new LinearLayout(this);
            titleRow.setOrientation(LinearLayout.HORIZONTAL);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout titleStack = new LinearLayout(this);
            titleStack.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams titleStackParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            titleStack.setLayoutParams(titleStackParams);

            TextView tvAppTitle = new TextView(this);
            tvAppTitle.setText("SAFAR AWAZ");
            tvAppTitle.setTextColor(COLOR_WHITE);
            tvAppTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
            tvAppTitle.setTypeface(Typeface.DEFAULT_BOLD);
            tvAppTitle.setLetterSpacing(0.08f);

            TextView tvSubtitle = new TextView(this);
            tvSubtitle.setText("Urdu Voice Travel Companion");
            tvSubtitle.setTextColor(COLOR_SOFT_BLUSH);
            tvSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvSubtitle.setTypeface(Typeface.DEFAULT_BOLD);

            titleStack.addView(tvAppTitle);
            titleStack.addView(tvSubtitle);

            TextView tvLogoBadge = new TextView(this);
            tvLogoBadge.setText("HD PINK");
            tvLogoBadge.setTextColor(COLOR_DARK_TEXT);
            tvLogoBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvLogoBadge.setTypeface(Typeface.DEFAULT_BOLD);
            tvLogoBadge.setPadding(dp(12), dp(6), dp(12), dp(6));
            tvLogoBadge.setBackground(createSolidPill(COLOR_ACCENT_NEON_PINK, 18));

            titleRow.addView(titleStack);
            titleRow.addView(tvLogoBadge);
            headerCard.addView(titleRow);

            View divider = new View(this);
            LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
            );
            divParams.setMargins(0, dp(14), 0, dp(14));
            divider.setLayoutParams(divParams);
            divider.setBackgroundColor(Color.parseColor("#55FF80AB"));
            headerCard.addView(divider);

            LinearLayout userRow = new LinearLayout(this);
            userRow.setOrientation(LinearLayout.HORIZONTAL);
            userRow.setGravity(Gravity.CENTER_VERTICAL);

            tvUserName = new TextView(this);
            tvUserName.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ));
            tvUserName.setTextColor(COLOR_WHITE);
            tvUserName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            tvUserName.setTypeface(Typeface.DEFAULT_BOLD);

            btnChangeName = createStyledButton(
                    "Naam Badlein",
                    new int[]{COLOR_ACCENT_HOT_PINK, Color.parseColor("#FF5CA8")},
                    COLOR_WHITE,
                    13,
                    14
            );
            btnChangeName.setPadding(dp(14), dp(8), dp(14), dp(8));
            btnChangeName.setOnClickListener(v -> showNameInputDialog(true));

            userRow.addView(tvUserName);
            userRow.addView(btnChangeName);
            headerCard.addView(userRow);

            rootLayout.addView(headerCard);
            addVerticalSpacer(rootLayout, 14);

            // 2. Live Badges Row (Online/Offline + Active/Off + WakeLock)
            LinearLayout badgesRow = new LinearLayout(this);
            badgesRow.setOrientation(LinearLayout.HORIZONTAL);
            badgesRow.setGravity(Gravity.CENTER_VERTICAL);

            tvNetworkBadge = new TextView(this);
            LinearLayout.LayoutParams b1Params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            b1Params.setMarginEnd(dp(6));
            tvNetworkBadge.setLayoutParams(b1Params);
            tvNetworkBadge.setGravity(Gravity.CENTER);
            tvNetworkBadge.setPadding(dp(8), dp(10), dp(8), dp(10));
            tvNetworkBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvNetworkBadge.setTypeface(Typeface.DEFAULT_BOLD);

            tvModeBadge = new TextView(this);
            LinearLayout.LayoutParams b2Params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            b2Params.setMarginStart(dp(6));
            b2Params.setMarginEnd(dp(6));
            tvModeBadge.setLayoutParams(b2Params);
            tvModeBadge.setGravity(Gravity.CENTER);
            tvModeBadge.setPadding(dp(8), dp(10), dp(8), dp(10));
            tvModeBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvModeBadge.setTypeface(Typeface.DEFAULT_BOLD);

            tvWakeLockBadge = new TextView(this);
            LinearLayout.LayoutParams b3Params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            b3Params.setMarginStart(dp(6));
            tvWakeLockBadge.setLayoutParams(b3Params);
            tvWakeLockBadge.setGravity(Gravity.CENTER);
            tvWakeLockBadge.setPadding(dp(8), dp(10), dp(8), dp(10));
            tvWakeLockBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvWakeLockBadge.setTypeface(Typeface.DEFAULT_BOLD);

            badgesRow.addView(tvNetworkBadge);
            badgesRow.addView(tvModeBadge);
            badgesRow.addView(tvWakeLockBadge);
            rootLayout.addView(badgesRow);
            addVerticalSpacer(rootLayout, 14);

            // 3. High-Contrast Alert Banner Card
            cardStatusBanner = createStyledCard(
                    new int[]{COLOR_CARD_PINK, COLOR_CARD_BRIGHT_PINK},
                    COLOR_ACCENT_HOT_PINK,
                    22,
                    18
            );

            TextView tvAlertHeading = new TextView(this);
            tvAlertHeading.setText("SAFAR ALERT SCREEN");
            tvAlertHeading.setTextColor(COLOR_ACCENT_NEON_PINK);
            tvAlertHeading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvAlertHeading.setTypeface(Typeface.DEFAULT_BOLD);
            tvAlertHeading.setLetterSpacing(0.1f);

            tvAlertMessage = new TextView(this);
            tvAlertMessage.setText("SafarAwaz tayyar hai. Mic dabayein ya Volume key istemal karein.");
            tvAlertMessage.setTextColor(COLOR_WHITE);
            tvAlertMessage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            tvAlertMessage.setTypeface(Typeface.DEFAULT_BOLD);
            tvAlertMessage.setPadding(0, dp(8), 0, dp(8));

            tvLastCommand = new TextView(this);
            tvLastCommand.setText("Last Input: Koi command abhi nahi mili");
            tvLastCommand.setTextColor(COLOR_SOFT_BLUSH);
            tvLastCommand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);

            cardStatusBanner.addView(tvAlertHeading);
            cardStatusBanner.addView(tvAlertMessage);
            cardStatusBanner.addView(tvLastCommand);
            rootLayout.addView(cardStatusBanner);
            addVerticalSpacer(rootLayout, 16);

            // 4. Primary Urdu Voice Command Card
            LinearLayout voiceCard = createStyledCard(
                    new int[]{Color.parseColor("#880E4F"), Color.parseColor("#C2185B")},
                    Color.parseColor("#FF80AB"),
                    24,
                    18
            );

            TextView tvVoiceTitle = new TextView(this);
            tvVoiceTitle.setText("URDU VOICE CONTROL (ur-PK)");
            tvVoiceTitle.setTextColor(COLOR_SOFT_BLUSH);
            tvVoiceTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvVoiceTitle.setTypeface(Typeface.DEFAULT_BOLD);
            tvVoiceTitle.setLetterSpacing(0.08f);
            tvVoiceTitle.setGravity(Gravity.CENTER);

            TextView tvVoiceHint = new TextView(this);
            tvVoiceHint.setText("Boliye: \"Active / Start / Shuru / On\"  ya  \"Off / Band / Roko / Stop\"");
            tvVoiceHint.setTextColor(COLOR_WHITE);
            tvVoiceHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvVoiceHint.setGravity(Gravity.CENTER);
            tvVoiceHint.setPadding(0, dp(6), 0, dp(14));

            btnVoiceCommand = createStyledButton(
                    "BOLNE KE LIYE DABAYEIN (MIC)",
                    new int[]{Color.parseColor("#FF1493"), COLOR_ACCENT_NEON_PINK},
                    COLOR_WHITE,
                    16,
                    18
            );
            btnVoiceCommand.setPadding(dp(18), dp(18), dp(18), dp(18));
            btnVoiceCommand.setOnClickListener(v -> startUrduVoiceRecognition());

            voiceCard.addView(tvVoiceTitle);
            voiceCard.addView(tvVoiceHint);
            voiceCard.addView(btnVoiceCommand);
            rootLayout.addView(voiceCard);
            addVerticalSpacer(rootLayout, 14);

            // 5. Quick Touch Controls Row
            LinearLayout controlsRow = new LinearLayout(this);
            controlsRow.setOrientation(LinearLayout.HORIZONTAL);

            btnActivate = createStyledButton(
                    "START / ACTIVE",
                    new int[]{Color.parseColor("#E91E63"), Color.parseColor("#FF4081")},
                    COLOR_WHITE,
                    14,
                    16
            );
            LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            actParams.setMarginEnd(dp(8));
            btnActivate.setLayoutParams(actParams);
            btnActivate.setPadding(dp(12), dp(15), dp(12), dp(15));
            btnActivate.setOnClickListener(v -> handleManualActivation());

            btnDeactivate = createStyledButton(
                    "STOP / OFF",
                    new int[]{Color.parseColor("#560027"), COLOR_BTN_STOP},
                    COLOR_WHITE,
                    14,
                    16
            );
            LinearLayout.LayoutParams deactParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            deactParams.setMarginStart(dp(8));
            btnDeactivate.setLayoutParams(deactParams);
            btnDeactivate.setPadding(dp(12), dp(15), dp(12), dp(15));
            btnDeactivate.setOnClickListener(v -> handleManualDeactivation());

            controlsRow.addView(btnActivate);
            controlsRow.addView(btnDeactivate);
            rootLayout.addView(controlsRow);
            addVerticalSpacer(rootLayout, 16);

            // 6. Hardware Volume & Offline/Online Rules Info Card
            LinearLayout guideCard = createStyledCard(
                    new int[]{Color.parseColor("#470928"), Color.parseColor("#6A0F3B")},
                    Color.parseColor("#FF6090"),
                    20,
                    16
            );

            TextView tvGuideTitle = new TextView(this);
            tvGuideTitle.setText("VOLUME KEYS & SMART NETWORK RULES");
            tvGuideTitle.setTextColor(COLOR_ACCENT_NEON_PINK);
            tvGuideTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvGuideTitle.setTypeface(Typeface.DEFAULT_BOLD);
            tvGuideTitle.setLetterSpacing(0.08f);

            TextView tvGuideBody = new TextView(this);
            tvGuideBody.setText(
                    "• Volume UP (Online): Active + Voice + Vibration\n" +
                    "• Volume UP (Offline): Sirf Vibration + Offline Alert (No Voice)\n" +
                    "• Volume DOWN (Offline): Active + Strong Vibration (No Voice)\n" +
                    "• Volume DOWN (Online): App Off + Voice + Vibration\n" +
                    "• Internet OFF hone par Voice bilkul band rehti hai."
            );
            tvGuideBody.setTextColor(COLOR_SOFT_BLUSH);
            tvGuideBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvGuideBody.setLineSpacing(dp(4), 1.0f);
            tvGuideBody.setPadding(0, dp(8), 0, 0);

            guideCard.addView(tvGuideTitle);
            guideCard.addView(tvGuideBody);
            rootLayout.addView(guideCard);

            scrollView.addView(rootLayout);
            setContentView(scrollView);
        } catch (Exception e) {
            Toast.makeText(this, "UI load error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout createStyledCard(int[] gradientColors, int strokeColor, int cornerDp, int paddingDp) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(paddingDp), dp(paddingDp), dp(paddingDp), dp(paddingDp));
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, gradientColors);
        bg.setCornerRadius(dp(cornerDp));
        bg.setStroke(dp(2), strokeColor);
        card.setBackground(bg);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            card.setElevation(dp(8));
        }
        return card;
    }

    private Button createStyledButton(String text, int[] gradientColors, int textColor, int textSizeSp, int cornerDp) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(textColor);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, gradientColors);
        bg.setCornerRadius(dp(cornerDp));
        bg.setStroke(dp(1), Color.parseColor("#88FFFFFF"));
        button.setBackground(bg);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            button.setElevation(dp(6));
        }
        return button;
    }

    private GradientDrawable createSolidPill(int fillColor, int cornerDp) {
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(fillColor);
        pill.setCornerRadius(dp(cornerDp));
        pill.setStroke(dp(1), Color.parseColor("#66FFFFFF"));
        return pill;
    }

    private void addVerticalSpacer(LinearLayout parent, int heightDp) {
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)
        ));
        parent.addView(spacer);
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        ));
    }

    private void showNameInputDialog(boolean cancelable) {
        try {
            if (activeDialog != null && activeDialog.isShowing()) {
                activeDialog.dismiss();
            }

            LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(dp(20), dp(16), dp(20), dp(12));
            container.setBackground(createSolidPill(Color.parseColor("#4A0B2B"), 16));

            TextView prompt = new TextView(this);
            prompt.setText("Apna naam darj karein (SafarAwaz aap ko isi naam se pukaregi):");
            prompt.setTextColor(COLOR_SOFT_BLUSH);
            prompt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            prompt.setPadding(0, 0, 0, dp(12));

            EditText input = new EditText(this);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            input.setHint("Maslan: Ayesha, Ali, Sara");
            input.setHintTextColor(Color.parseColor("#AAFFD9EC"));
            input.setTextColor(COLOR_WHITE);
            input.setPadding(dp(14), dp(12), dp(14), dp(12));
            input.setBackground(createSolidPill(Color.parseColor("#731243"), 12));
            if (!DEFAULT_NAME.equals(userName)) {
                input.setText(userName);
                input.setSelection(userName.length());
            }

            container.addView(prompt);
            container.addView(input);

            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("SafarAwaz - User Name");
            builder.setView(container);
            builder.setCancelable(cancelable);

            builder.setPositiveButton("Save Karein", (dialog, which) -> {
                try {
                    String entered = input.getText() != null ? input.getText().toString().trim() : "";
                    if (entered.isEmpty()) {
                        entered = DEFAULT_NAME;
                    }
                    saveUserName(entered);
                    updateAlertText("Khush aamdeed " + userName + "! Aap ka naam save ho gaya hai.");
                } catch (Exception ignored) {
                }
            });

            if (cancelable) {
                builder.setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss());
            }

            activeDialog = builder.create();
            activeDialog.show();
        } catch (Exception e) {
            Toast.makeText(this, "Naam dialog error", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveUserName(String name) {
        try {
            userName = (name == null || name.trim().isEmpty()) ? DEFAULT_NAME : name.trim();
            if (sharedPreferences != null) {
                sharedPreferences.edit().putString(KEY_USER_NAME, userName).apply();
            }
            refreshUiState();
        } catch (Exception ignored) {
        }
    }

    private void startUrduVoiceRecognition() {
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK");
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ur-PK");
            intent.putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "SafarAwaz: Boliye (Active / Shuru ya Off / Band)");

            if (speechLauncher != null) {
                speechLauncher.launch(intent);
            }
        } catch (ActivityNotFoundException e) {
            updateAlertText("Is device par Voice Recognition maujood nahi hai.");
            triggerVibration(false);
        } catch (Exception e) {
            updateAlertText("Mic shuru karne mein error aaya.");
        }
    }

    private void processVoiceResults(ArrayList<String> matches) {
        try {
            String primaryText = matches.get(0) != null ? matches.get(0).trim() : "";
            if (tvLastCommand != null) {
                tvLastCommand.setText("Last Voice: \"" + primaryText + "\"");
            }

            boolean shouldActivate = false;
            boolean shouldDeactivate = false;

            String[] activateAscii = {"active", "activate", "start", "shuru", "on", "chalo", "chalu"};
            String[] activateUrdu = {"شروع", "آن", "ایکٹیو", "چالو", "اسٹارٹ"};

            String[] deactivateAscii = {"off", "band", "roko", "ruk", "stop", "close"};
            String[] deactivateUrdu = {"بند", "روکو", "آف", "اسٹاپ"};

            for (String candidate : matches) {
                if (candidate == null) {
                    continue;
                }
                String lower = candidate.toLowerCase(Locale.ROOT).trim();

                if (matchesAnyWord(lower, deactivateAscii) || containsAnySubstring(lower, deactivateUrdu)) {
                    shouldDeactivate = true;
                    break;
                }
                if (matchesAnyWord(lower, activateAscii) || containsAnySubstring(lower, activateUrdu)) {
                    shouldActivate = true;
                    break;
                }
            }

            if (shouldActivate) {
                activateSafarMode(false);
            } else if (shouldDeactivate) {
                deactivateSafarMode();
            } else {
                updateAlertText("Command samajh nahi aayi: \"" + primaryText + "\". Boliye Active ya Off.");
                triggerVibration(false);
            }
        } catch (Exception e) {
            updateAlertText("Voice command handle karne mein error aaya.");
        }
    }

    private boolean matchesAnyWord(String text, String[] words) {
        try {
            for (String word : words) {
                Pattern pattern = Pattern.compile("(^|\\s)" + Pattern.quote(word) + "($|\\s|[.,!?])");
                if (pattern.matcher(text).find()) {
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private boolean containsAnySubstring(String text, String[] terms) {
        try {
            for (String term : terms) {
                if (text.contains(term)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private void handleManualActivation() {
        try {
            if (tvLastCommand != null) {
                tvLastCommand.setText("Last Input: Start / Active Button");
            }
            if (isInternetOnline()) {
                activateSafarMode(false);
            } else {
                activateSafarMode(true);
            }
        } catch (Exception ignored) {
        }
    }

    private void handleManualDeactivation() {
        try {
            if (tvLastCommand != null) {
                tvLastCommand.setText("Last Input: Stop / Off Button");
            }
            deactivateSafarMode();
        } catch (Exception ignored) {
        }
    }

    /**
     * Activates SafarAwaz mode while strictly honoring the Online vs Offline rule:
     * - Online: Voice + Vibration
     * - Offline: Vibration ONLY (NEVER calls TextToSpeech)
     */
    private void activateSafarMode(boolean strongOfflineVibration) {
        try {
            isAppActive = true;
            acquirePartialWakeLock();

            String activeMsg = "Ji haan " + userName + ", main active ho gayi hoon, chalein safar shuru karein.";

            if (isInternetOnline()) {
                triggerVibration(false);
                updateAlertText(activeMsg);
                speakOnlyIfOnline(activeMsg);
            } else {
                // Strict Offline Rule: NEVER call TextToSpeech; VIBRATION ONLY + screen alert
                triggerVibration(strongOfflineVibration);
                if (strongOfflineVibration) {
                    updateAlertText("Offline Active Mode: " + userName + ", strong vibration active hai (No Voice).");
                } else {
                    updateAlertText("Offline Active: " + activeMsg + " (Sirf Vibration - No Voice)");
                }
            }

            refreshUiState();
        } catch (Exception e) {
            updateAlertText("Activation mein masla aaya.");
        }
    }

    /**
     * Deactivates SafarAwaz mode while strictly honoring the Online vs Offline rule:
     * - Online: Voice + Vibration
     * - Offline: Vibration ONLY (NEVER calls TextToSpeech)
     */
    private void deactivateSafarMode() {
        try {
            isAppActive = false;
            releasePartialWakeLock();

            String offMsg = userName + ", app off ho gayi hai.";

            if (isInternetOnline()) {
                triggerVibration(false);
                updateAlertText(offMsg);
                speakOnlyIfOnline(offMsg);
            } else {
                // Strict Offline Rule: NEVER call TextToSpeech; VIBRATION ONLY + screen alert
                triggerVibration(false);
                updateAlertText("Offline Mode: " + offMsg + " (Sirf Vibration - No Voice)");
            }

            refreshUiState();
        } catch (Exception e) {
            updateAlertText("Deactivation mein masla aaya.");
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        try {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                if (tvLastCommand != null) {
                    tvLastCommand.setText("Last Input: Hardware Volume UP");
                }
                if (isInternetOnline()) {
                    // Online: activate mode with voice + vibration
                    activateSafarMode(false);
                } else {
                    // Offline: vibrate only and show offline message (NEVER call TTS)
                    triggerVibration(false);
                    updateAlertText("Offline Alert (Volume UP): Internet band hai — sirf vibration active hai (No Voice).");
                    refreshUiState();
                }
                return true;
            }

            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                if (tvLastCommand != null) {
                    tvLastCommand.setText("Last Input: Hardware Volume DOWN");
                }
                if (!isInternetOnline()) {
                    // Offline: set active with strong vibration only (no voice)
                    activateSafarMode(true);
                } else {
                    // Online: deactivate mode with voice + vibration
                    deactivateSafarMode();
                }
                return true;
            }
        } catch (Exception ignored) {
        }
        return super.onKeyDown(keyCode, event);
    }

    private boolean isInternetOnline() {
        try {
            if (connectivityManager == null) {
                connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            }
            if (connectivityManager == null) {
                return false;
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Network activeNetwork = connectivityManager.getActiveNetwork();
                if (activeNetwork == null) {
                    return false;
                }
                NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
                if (capabilities == null) {
                    return false;
                }
                boolean hasInternetCap = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
                boolean hasTransport = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
                return hasInternetCap && hasTransport;
            } else {
                return isLegacyNetworkConnected();
            }
        } catch (Exception e) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    private boolean isLegacyNetworkConnected() {
        try {
            NetworkInfo activeInfo = connectivityManager.getActiveNetworkInfo();
            return activeInfo != null && activeInfo.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    private void speakOnlyIfOnline(String text) {
        try {
            // Strict guard: NEVER invoke TextToSpeech when offline
            if (!isInternetOnline()) {
                return;
            }
            if (textToSpeech != null && isTtsReady && text != null && !text.trim().isEmpty()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "SAFAR_AWAZ_TTS");
                } else {
                    speakLegacy(text);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private void speakLegacy(String text) {
        try {
            if (textToSpeech != null && isInternetOnline()) {
                textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null);
            }
        } catch (Exception ignored) {
        }
    }

    private void triggerVibration(boolean strongPattern) {
        try {
            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }

            long[] pattern = strongPattern
                    ? new long[]{0, 400, 120, 500, 120, 500}
                    : new long[]{0, 180, 90, 220};

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                int[] amplitudes = strongPattern
                        ? new int[]{0, 255, 0, 255, 0, 255}
                        : new int[]{0, 200, 0, 220};
                VibrationEffect effect = VibrationEffect.createWaveform(pattern, amplitudes, -1);
                vibrator.vibrate(effect);
            } else {
                vibrateLegacy(pattern);
            }
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrateLegacy(long[] pattern) {
        try {
            if (vibrator != null) {
                vibrator.vibrate(pattern, -1);
            }
        } catch (Exception ignored) {
        }
    }

    private void acquirePartialWakeLock() {
        try {
            if (wakeLock != null && !wakeLock.isHeld()) {
                // Safe 2-hour timeout for partial WakeLock
                wakeLock.acquire(2 * 60 * 60 * 1000L);
            }
        } catch (Exception ignored) {
        }
    }

    private void releasePartialWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Exception ignored) {
        }
    }

    private void registerNetworkMonitor() {
        try {
            if (connectivityManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                networkCallback = new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onAvailable(Network network) {
                        runOnUiThread(() -> refreshUiState());
                    }

                    @Override
                    public void onLost(Network network) {
                        runOnUiThread(() -> {
                            try {
                                // Immediately silence TTS if internet drops
                                if (textToSpeech != null) {
                                    textToSpeech.stop();
                                }
                            } catch (Exception ignored) {
                            }
                            refreshUiState();
                        });
                    }
                };
                NetworkRequest request = new NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build();
                connectivityManager.registerNetworkCallback(request, networkCallback);
            }
        } catch (Exception ignored) {
        }
    }

    private void updateAlertText(String message) {
        try {
            if (tvAlertMessage != null && message != null) {
                tvAlertMessage.setText(message);
            }
        } catch (Exception ignored) {
        }
    }

    private void refreshUiState() {
        try {
            boolean online = isInternetOnline();
            boolean wakeHeld = wakeLock != null && wakeLock.isHeld();

            if (tvUserName != null) {
                tvUserName.setText("Assalam-o-Alaikum, " + userName);
            }

            if (tvNetworkBadge != null) {
                if (online) {
                    tvNetworkBadge.setText("ONLINE • VOICE+VIB");
                    tvNetworkBadge.setTextColor(COLOR_DARK_TEXT);
                    tvNetworkBadge.setBackground(createSolidPill(COLOR_BADGE_ONLINE, 16));
                } else {
                    tvNetworkBadge.setText("OFFLINE • VIB ONLY");
                    tvNetworkBadge.setTextColor(COLOR_DARK_TEXT);
                    tvNetworkBadge.setBackground(createSolidPill(COLOR_BADGE_OFFLINE, 16));
                }
            }

            if (tvModeBadge != null) {
                if (isAppActive) {
                    tvModeBadge.setText("MODE: ACTIVE");
                    tvModeBadge.setTextColor(COLOR_WHITE);
                    tvModeBadge.setBackground(createSolidPill(COLOR_BADGE_ACTIVE, 16));
                } else {
                    tvModeBadge.setText("MODE: OFF");
                    tvModeBadge.setTextColor(COLOR_SOFT_BLUSH);
                    tvModeBadge.setBackground(createSolidPill(COLOR_BADGE_IDLE, 16));
                }
            }

            if (tvWakeLockBadge != null) {
                if (wakeHeld) {
                    tvWakeLockBadge.setText("WAKELOCK: ON");
                    tvWakeLockBadge.setTextColor(COLOR_DARK_TEXT);
                    tvWakeLockBadge.setBackground(createSolidPill(COLOR_ACCENT_NEON_PINK, 16));
                } else {
                    tvWakeLockBadge.setText("WAKELOCK: OFF");
                    tvWakeLockBadge.setTextColor(COLOR_SOFT_BLUSH);
                    tvWakeLockBadge.setBackground(createSolidPill(Color.parseColor("#4D1233"), 16));
                }
            }

            if (cardStatusBanner != null) {
                int[] bannerColors = isAppActive
                        ? new int[]{Color.parseColor("#880E4F"), Color.parseColor("#D81B60")}
                        : new int[]{COLOR_CARD_PINK, COLOR_CARD_BRIGHT_PINK};
                int strokeColor = isAppActive ? COLOR_BADGE_ONLINE : COLOR_ACCENT_HOT_PINK;
                GradientDrawable bannerBg = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        bannerColors
                );
                bannerBg.setCornerRadius(dp(22));
                bannerBg.setStroke(dp(2), strokeColor);
                cardStatusBanner.setBackground(bannerBg);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUiState();
    }

    @Override
    protected void onDestroy() {
        try {
            if (activeDialog != null && activeDialog.isShowing()) {
                activeDialog.dismiss();
                activeDialog = null;
            }
        } catch (Exception ignored) {
        }

        try {
            if (connectivityManager != null && networkCallback != null
                    && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                connectivityManager.unregisterNetworkCallback(networkCallback);
                networkCallback = null;
            }
        } catch (Exception ignored) {
        }

        try {
            if (textToSpeech != null) {
                textToSpeech.stop();
                textToSpeech.shutdown();
                textToSpeech = null;
            }
            isTtsReady = false;
        } catch (Exception ignored) {
        }

        try {
            if (vibrator != null) {
                vibrator.cancel();
            }
        } catch (Exception ignored) {
        }

        releasePartialWakeLock();

        super.onDestroy();
    }
}
