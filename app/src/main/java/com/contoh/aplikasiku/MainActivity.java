package com.contoh.aplikasiku;

import android.graphics.Color;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private TextToSpeech tts;
    private boolean isTtsReady = false;

    private MediaPlayer spinSfxPlayer;

    private TextView statusText;
    private EditText frontInput;
    private EditText leftInput;
    private EditText rightInput;
    private EditText backInput;
    private Button spinButton;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private boolean isSpinning = false;
    private int currentIndex = 0;
    private int stepsRemaining = 0;
    private int currentDelayMs = 85;

    // Urutan searah jarum jam: Depan -> Kanan -> Belakang -> Kiri
    private static final String[] SLOT_POSITIONS = {"Depan", "Kanan", "Belakang", "Kiri"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initTts();
        buildUiProgrammatically();
        updateMessage("Selamat datang di Spin Pilihan. Isi atau edit nama barang di empat kolom, lalu tekan Putar.");
    }

    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int langResult = tts.setLanguage(new Locale("id", "ID"));
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.getDefault());
                }
                tts.setSpeechRate(1.05f);
                isTtsReady = true;
                if (statusText != null) {
                    speak(statusText.getText().toString(), TextToSpeech.QUEUE_FLUSH);
                }
            }
        });
    }

    private void buildUiProgrammatically() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.parseColor("#102027"));

        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setGravity(Gravity.CENTER_HORIZONTAL);
        rootLayout.setBackgroundColor(Color.parseColor("#102027"));
        int pad = dp(16);
        rootLayout.setPadding(pad, pad, pad, pad);

        TextView titleView = new TextView(this);
        titleView.setText("Spin Pilihan");
        titleView.setTextColor(Color.parseColor("#4FC3F7"));
        titleView.setTextSize(22f);
        titleView.setGravity(Gravity.CENTER);
        titleView.setPadding(0, 0, 0, dp(10));
        rootLayout.addView(titleView);

        statusText = new TextView(this);
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(16f);
        statusText.setGravity(Gravity.CENTER);
        statusText.setBackgroundColor(Color.parseColor("#1C313A"));
        statusText.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        statusParams.setMargins(0, 0, 0, dp(16));
        rootLayout.addView(statusText, statusParams);

        // 1. Kolom Depan (atas)
        frontInput = createSlotEditText("gitar", "Kolom depan, isi nama barang");
        LinearLayout.LayoutParams frontParams = new LinearLayout.LayoutParams(
                dp(170),
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        frontParams.setMargins(0, 0, 0, dp(12));
        rootLayout.addView(frontInput, frontParams);

        // 2. Baris tengah: Kiri | Tombol Putar | Kanan
        LinearLayout middleRow = new LinearLayout(this);
        middleRow.setOrientation(LinearLayout.HORIZONTAL);
        middleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.setMargins(0, 0, 0, dp(12));
        middleRow.setLayoutParams(rowParams);

        leftInput = createSlotEditText("kopi", "Kolom kiri, isi nama barang");
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1.0f
        );
        leftParams.setMargins(0, 0, dp(8), 0);
        middleRow.addView(leftInput, leftParams);

        spinButton = new Button(this);
        spinButton.setText("Putar");
        spinButton.setContentDescription("Putar");
        spinButton.setTextColor(Color.WHITE);
        spinButton.setTextSize(18f);
        spinButton.setAllCaps(false);
        spinButton.setBackgroundColor(Color.parseColor("#00897B"));
        spinButton.setPadding(dp(10), dp(22), dp(10), dp(22));
        spinButton.setOnClickListener(v -> startSpin());

        LinearLayout.LayoutParams spinParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1.1f
        );
        spinParams.setMargins(0, 0, dp(8), 0);
        middleRow.addView(spinButton, spinParams);

        rightInput = createSlotEditText("buku", "Kolom kanan, isi nama barang");
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1.0f
        );
        middleRow.addView(rightInput, rightParams);

        rootLayout.addView(middleRow);

        // 3. Kolom Belakang (bawah)
        backInput = createSlotEditText("helm", "Kolom belakang, isi nama barang");
        LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(
                dp(170),
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rootLayout.addView(backInput, backParams);

        scrollView.addView(rootLayout);
        setContentView(scrollView);
    }

    private EditText createSlotEditText(String defaultText, String contentDesc) {
        EditText editText = new EditText(this);
        editText.setText(defaultText);
        editText.setContentDescription(contentDesc);
        editText.setTextColor(Color.WHITE);
        editText.setHintTextColor(Color.parseColor("#90A4AE"));
        editText.setTextSize(16f);
        editText.setGravity(Gravity.CENTER);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        editText.setBackgroundColor(Color.parseColor("#263238"));
        editText.setPadding(dp(10), dp(14), dp(10), dp(14));
        return editText;
    }

    private String[] getSlotItems() {
        String front = frontInput.getText().toString().trim();
        String right = rightInput.getText().toString().trim();
        String back = backInput.getText().toString().trim();
        String left = leftInput.getText().toString().trim();

        return new String[]{
                front.isEmpty() ? "barang depan" : front,
                right.isEmpty() ? "barang kanan" : right,
                back.isEmpty() ? "barang belakang" : back,
                left.isEmpty() ? "barang kiri" : left
        };
    }

    private void startSpin() {
        if (isSpinning) return;

        isSpinning = true;
        spinButton.setEnabled(false);
        spinButton.setAlpha(0.45f);
        spinButton.setText("Memutar...");
        spinButton.setContentDescription("Memutar, tidak tersedia");

        playRawIfExists("putar");

        currentIndex = random.nextInt(4);
        stepsRemaining = 14 + random.nextInt(10); // 14 sampai 23 langkah putaran
        currentDelayMs = 85; // mulai cepat

        statusText.setText("Sedang berputar...");
        handler.removeCallbacks(spinRunnable);
        handler.post(spinRunnable);
    }

    private final Runnable spinRunnable = new Runnable() {
        @Override
        public void run() {
            int idx = currentIndex % SLOT_POSITIONS.length;
            String positionLabel = SLOT_POSITIONS[idx];
            String itemValue = getSlotItems()[idx];

            // Selama berputar cukup sebutkan posisinya saja (Depan, Kanan, Belakang, Kiri)
            speak(positionLabel, TextToSpeech.QUEUE_ADD);

            if (stepsRemaining > 1) {
                stepsRemaining--;
                currentIndex = (currentIndex + 1) % SLOT_POSITIONS.length;

                if (stepsRemaining <= 4) {
                    currentDelayMs += 135;
                } else if (stepsRemaining <= 8) {
                    currentDelayMs += 65;
                } else {
                    currentDelayMs += 15;
                }
                handler.postDelayed(this, currentDelayMs);
            } else {
                isSpinning = false;
                spinButton.setEnabled(true);
                spinButton.setAlpha(1.0f);
                spinButton.setText("Putar");
                spinButton.setContentDescription("Putar");

                stopSpinSfx();

                String resultText = "Spin berhenti di " + positionLabel.toLowerCase(Locale.ROOT) + " " + itemValue;
                statusText.setText(resultText);
                speak(resultText, TextToSpeech.QUEUE_ADD);
            }
        }
    };

    private void playRawIfExists(String rawName) {
        try {
            int resId = getResources().getIdentifier(rawName, "raw", getPackageName());
            if (resId != 0) {
                stopSpinSfx();
                spinSfxPlayer = MediaPlayer.create(this, resId);
                if (spinSfxPlayer != null) {
                    spinSfxPlayer.setOnCompletionListener(mp -> {
                        mp.release();
                        if (spinSfxPlayer == mp) {
                            spinSfxPlayer = null;
                        }
                    });
                    spinSfxPlayer.start();
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void stopSpinSfx() {
        try {
            if (spinSfxPlayer != null) {
                spinSfxPlayer.release();
                spinSfxPlayer = null;
            }
        } catch (Exception ignored) {
        }
    }

    private void updateMessage(String message) {
        statusText.setText(message);
        speak(message, TextToSpeech.QUEUE_FLUSH);
    }

    private void speak(String text, int queueMode) {
        if (isTtsReady && tts != null && text != null && !text.isEmpty()) {
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
            tts.speak(text, queueMode, params, "spin_pilihan_" + System.nanoTime());
        }
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(spinRunnable);
        stopSpinSfx();
        if (isSpinning) {
            isSpinning = false;
            if (spinButton != null) {
                spinButton.setEnabled(true);
                spinButton.setAlpha(1.0f);
                spinButton.setText("Putar");
                spinButton.setContentDescription("Putar");
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(spinRunnable);
        stopSpinSfx();
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception ignored) {
            }
        }
    }
}
