package com.contoh.aplikasiku;

import android.content.Context;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private TextToSpeech tts;
    private boolean isTtsReady = false;

    private TextView statusText;
    private Button mainActionButton;
    private Button sellButton;
    private Button exitButton;

    // Pemutar khusus back sound
    private AudioPlayer backSoundPlayer;
    private MediaPlayer sfxPlayer;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    // Status game: 0 = siap lempar, 1 = menunggu sambaran, 2 = ikan menyambar (siap tarik)
    private int gameState = 0;
    private int money = 0;
    private int totalWeightKg = 0;
    private int fishCount = 0;

    private String currentFishName = "";
    private int currentFishWeight = 0;
    private int currentFishPrice = 0;

    private final String[] fishNames = {
            "Ikan Gabus", "Ikan Lele", "Ikan Patin", "Ikan Nila",
            "Ikan Gurame", "Ikan Mas", "Ikan Bawal", "Ikan Toman"
    };

    private final Runnable biteRunnable = new Runnable() {
        @Override
        public void run() {
            if (gameState == 1) {
                gameState = 2;
                currentFishName = fishNames[random.nextInt(fishNames.length)];
                currentFishWeight = random.nextInt(6) + 1; // 1 sampai 6 kg
                currentFishPrice = currentFishWeight * 15000;

                playSfx(R.raw.sambar);
                mainActionButton.setText("Tarik Ikan Sekarang");
                updateMessage("Ikan menyambar! Ada " + currentFishName + " " + currentFishWeight + " kilo. Tekan Tarik Ikan Sekarang!");
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initTts();
        buildUiProgrammatically();

        backSoundPlayer = new AudioPlayer(this, R.raw.sungai, 0.25f, true);
        backSoundPlayer.play();

        updateMessage("Selamat datang di audio game memancing. Tekan Lempar Umpan untuk mulai.");
    }

    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int langResult = tts.setLanguage(new Locale("id", "ID"));
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.getDefault());
                }
                tts.setSpeechRate(1.0f);
                isTtsReady = true;
                if (statusText != null) {
                    speak(statusText.getText().toString());
                }
            }
        });
    }

    private void buildUiProgrammatically() {
        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setGravity(Gravity.CENTER);
        rootLayout.setBackgroundColor(Color.parseColor("#102027"));
        int pad = dp(18);
        rootLayout.setPadding(pad, pad, pad, pad);

        TextView titleView = new TextView(this);
        titleView.setText("Audio Game Memancing");
        titleView.setTextColor(Color.parseColor("#4FC3F7"));
        titleView.setTextSize(22f);
        titleView.setGravity(Gravity.CENTER);
        titleView.setPadding(0, 0, 0, dp(12));
        rootLayout.addView(titleView);

        statusText = new TextView(this);
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(17f);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(dp(12), dp(14), dp(12), dp(14));
        statusText.setBackgroundColor(Color.parseColor("#1C313A"));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        statusParams.setMargins(0, 0, 0, dp(18));
        rootLayout.addView(statusText, statusParams);

        mainActionButton = createStyledButton("Lempar Umpan", Color.parseColor("#00897B"));
        mainActionButton.setOnClickListener(v -> handleMainAction());
        rootLayout.addView(mainActionButton);

        sellButton = createStyledButton("Jual Ikan", Color.parseColor("#F57C00"));
        sellButton.setOnClickListener(v -> handleSellFish());
        rootLayout.addView(sellButton);

        exitButton = createStyledButton("Keluar Game", Color.parseColor("#C62828"));
        exitButton.setOnClickListener(v -> {
            speak("Keluar dari game memancing.");
            finishAffinity();
        });
        rootLayout.addView(exitButton);

        setContentView(rootLayout);
    }

    private Button createStyledButton(String label, int bgColor) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setContentDescription(label);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(18f);
        btn.setBackgroundColor(bgColor);
        btn.setAllCaps(false);
        int vPad = dp(18);
        btn.setPadding(dp(12), vPad, dp(12), vPad);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, dp(12));
        btn.setLayoutParams(params);
        return btn;
    }

    private void handleMainAction() {
        if (gameState == 0) {
            gameState = 1;
            mainActionButton.setText("Menunggu Sambaran");
            playSfx(R.raw.lempar);
            updateMessage("Umpan dilempar ke sungai. Tunggu ikan menyambar.");

            int delayMs = (random.nextInt(3) + 2) * 1000; // 2 sampai 4 detik
            handler.removeCallbacks(biteRunnable);
            handler.postDelayed(biteRunnable, delayMs);

        } else if (gameState == 2) {
            handler.removeCallbacks(biteRunnable);
            playSfx(R.raw.tarik);

            handler.postDelayed(() -> {
                playSfx(R.raw.dapat);
                fishCount++;
                totalWeightKg += currentFishWeight;
                money += currentFishPrice;

                gameState = 0;
                mainActionButton.setText("Lempar Umpan");
                updateMessage("Berhasil menangkap " + currentFishName + " " + currentFishWeight +
                        " kilo. Total ikan " + fishCount + ", berat " + totalWeightKg +
                        " kilo, uang Rp" + money + ".");
            }, 450);
        }
    }

    private void handleSellFish() {
        if (fishCount == 0) {
            updateMessage("Tas ikan masih kosong. Tangkap ikan dulu sebelum menjual.");
            return;
        }
        int earned = money;
        playSfx(R.raw.jual);
        fishCount = 0;
        totalWeightKg = 0;
        money = 0;
        updateMessage("Semua ikan terjual. Saldo terkumpul Rp" + earned + ".");
    }

    private void updateMessage(String message) {
        statusText.setText(message);
        speak(message);
    }

    private void speak(String text) {
        if (isTtsReady && tts != null && text != null && !text.isEmpty()) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "narasi_mancing");
        }
    }

    private void playSfx(int resId) {
        try {
            if (sfxPlayer != null) {
                sfxPlayer.release();
                sfxPlayer = null;
            }
            sfxPlayer = MediaPlayer.create(this, resId);
            if (sfxPlayer != null) {
                sfxPlayer.setOnCompletionListener(mp -> {
                    mp.release();
                    if (sfxPlayer == mp) {
                        sfxPlayer = null;
                    }
                });
                sfxPlayer.start();
            }
        } catch (Exception ignored) {
        }
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (backSoundPlayer != null) {
            backSoundPlayer.play();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (backSoundPlayer != null) {
            backSoundPlayer.pause();
        }
        handler.removeCallbacks(biteRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(biteRunnable);
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (backSoundPlayer != null) {
            backSoundPlayer.release();
            backSoundPlayer = null;
        }
        if (sfxPlayer != null) {
            sfxPlayer.release();
            sfxPlayer = null;
        }
    }

    // Kelas pemutar khusus untuk back sound
    private static class AudioPlayer {
        private MediaPlayer player;
        private final Context appContext;
        private final int resId;
        private final float volume;
        private final boolean looping;

        AudioPlayer(Context context, int resId, float volume, boolean looping) {
            this.appContext = context.getApplicationContext();
            this.resId = resId;
            this.volume = volume;
            this.looping = looping;
        }

        void play() {
            try {
                if (player == null) {
                    player = MediaPlayer.create(appContext, resId);
                    if (player != null) {
                        player.setLooping(looping);
                        player.setVolume(volume, volume);
                        player.start();
                    }
                } else if (!player.isPlaying()) {
                    player.start();
                }
            } catch (Exception ignored) {
            }
        }

        void pause() {
            try {
                if (player != null && player.isPlaying()) {
                    player.pause();
                }
            } catch (Exception ignored) {
            }
        }

        void release() {
            try {
                if (player != null) {
                    player.release();
                    player = null;
                }
            } catch (Exception ignored) {
            }
        }
    }
}
