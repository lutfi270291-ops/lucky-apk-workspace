package com.contoh.aplikasiku;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeech.EngineInfo;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private static final String AUDIO_SETTINGS_OPEN_TEXT = "Pengaturan Audio dan TTS — Tekan tahan untuk membuka";
    private static final String AUDIO_SETTINGS_CLOSE_TEXT = "Pengaturan Audio dan TTS — Tekan tahan untuk menutup";

    private TextToSpeech tts;
    private boolean isTtsReady = false;
    private String selectedTtsEngine = null;

    private TextView statusText;
    private Button mainActionButton;
    private Button sellButton;
    private Button balanceButton;
    private Button audioSettingsButton;
    private Button exitButton;

    // Panel Pengaturan Audio dan TTS (di dalam layar yang sama)
    private LinearLayout audioSettingsPanel;
    private TextView ttsVolumeText;
    private TextView riverVolumeText;
    private TextView sfxVolumeText;
    private TextView currentEngineText;

    private float ttsVolume = 1.0f;     // 0.0f - 1.0f
    private float riverVolume = 0.25f;  // 0.0f - 1.0f
    private float sfxVolume = 1.0f;    // 0.0f - 1.0f

    // Pemutar khusus back sound (sungai.mp3)
    private AudioPlayer backSoundPlayer;
    private MediaPlayer sfxPlayer;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    // Status game: 0 = siap lempar, 1 = menunggu sambaran (tombol nonaktif), 2 = ikan menyambar (tombol tarik aktif)
    private int gameState = 0;

    // Saldo utama (terkumpul terus dari semua hasil jual ikan)
    private int balance = 0;

    // Ikan yang ada di tas (belum dijual)
    private int pendingValue = 0;
    private int totalWeightKg = 0;
    private int fishCount = 0;

    private String currentFishName = "";
    private int currentFishWeight = 0;
    private int currentFishPrice = 0;

    private final String[] fishNames = {
            "Ikan Gabus", "Ikan Lele", "Ikan Patin", "Ikan Nila",
            "Ikan Gurame", "Ikan Mas", "Ikan Bawal", "Ikan Toman"
    };

    private final Runnable escapeRunnable = new Runnable() {
        @Override
        public void run() {
            if (gameState == 2) {
                gameState = 0;
                setMainButtonState("Lempar Umpan", true);
                playRawIfExists("kabur");
                updateMessage("Terlambat! " + currentFishName + " kabur. Tekan Lempar Umpan untuk mencoba lagi.");
            }
        }
    };

    private final Runnable biteRunnable = new Runnable() {
        @Override
        public void run() {
            if (gameState == 1) {
                gameState = 2;
                currentFishName = fishNames[random.nextInt(fishNames.length)];
                currentFishWeight = random.nextInt(6) + 1; // 1 sampai 6 kg
                currentFishPrice = currentFishWeight * 15000;

                playRawIfExists("sambar");
                setMainButtonState("Tarik Ikan", true);
                updateMessage("Ikan menyambar! Ada " + currentFishName + " " + currentFishWeight +
                        " kilo. Segera tekan Tarik Ikan sebelum kabur!");

                handler.removeCallbacks(escapeRunnable);
                handler.postDelayed(escapeRunnable, 3000); // 3 detik sebelum ikan kabur
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initTts(null);
        buildUiProgrammatically();

        backSoundPlayer = new AudioPlayer(this, R.raw.sungai, riverVolume, true);
        backSoundPlayer.play();

        updateMessage("Selamat datang di game Mancing Seru by Satria. Tekan Lempar Umpan untuk mulai.");
    }

    private void initTts(String enginePackage) {
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception ignored) {
            }
            tts = null;
        }
        isTtsReady = false;

        TextToSpeech.OnInitListener initListener = status -> {
            if (status == TextToSpeech.SUCCESS) {
                int langResult = tts.setLanguage(new Locale("id", "ID"));
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.getDefault());
                }
                tts.setSpeechRate(1.0f);
                isTtsReady = true;
                updateEngineLabel();
                if (statusText != null) {
                    speak(statusText.getText().toString());
                }
            }
        };

        if (enginePackage != null && !enginePackage.isEmpty()) {
            selectedTtsEngine = enginePackage;
            tts = new TextToSpeech(this, initListener, enginePackage);
        } else {
            tts = new TextToSpeech(this, initListener);
        }
    }

    private void buildUiProgrammatically() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.parseColor("#102027"));

        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setGravity(Gravity.CENTER_HORIZONTAL);
        rootLayout.setBackgroundColor(Color.parseColor("#102027"));
        int pad = dp(18);
        rootLayout.setPadding(pad, pad, pad, pad);

        TextView titleView = new TextView(this);
        titleView.setText("Mancing Seru by Satria");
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

        balanceButton = createStyledButton("Cek Saldo", Color.parseColor("#1976D2"));
        balanceButton.setOnClickListener(v -> handleCheckBalance());
        rootLayout.addView(balanceButton);

        audioSettingsButton = createStyledButton(AUDIO_SETTINGS_OPEN_TEXT, Color.parseColor("#5E35B1"));
        audioSettingsButton.setOnClickListener(v -> {
            if (audioSettingsPanel.getVisibility() == View.VISIBLE) {
                speak("Tekan tahan tombol ini untuk menutup pengaturan audio dan TTS.");
            } else {
                speak("Tekan tahan tombol ini untuk membuka pengaturan audio dan TTS.");
            }
        });
        audioSettingsButton.setOnLongClickListener(v -> {
            toggleAudioSettingsPanel();
            return true;
        });
        rootLayout.addView(audioSettingsButton);

        audioSettingsPanel = buildAudioSettingsPanel();
        rootLayout.addView(audioSettingsPanel);

        exitButton = createStyledButton("Keluar Game", Color.parseColor("#C62828"));
        exitButton.setOnClickListener(v -> {
            speak("Keluar dari game Mancing Seru by Satria.");
            finishAffinity();
        });
        rootLayout.addView(exitButton);

        scrollView.addView(rootLayout);
        setContentView(scrollView);
    }

    private void setMainButtonState(String label, boolean enabled) {
        mainActionButton.setText(label);
        mainActionButton.setContentDescription(enabled ? label : label + ", tidak tersedia");
        mainActionButton.setEnabled(enabled);
        mainActionButton.setAlpha(enabled ? 1.0f : 0.45f);
    }

    private LinearLayout buildAudioSettingsPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Color.parseColor("#1A2B34"));
        int pad = dp(14);
        panel.setPadding(pad, pad, pad, pad);
        panel.setVisibility(View.GONE);

        LinearLayout.LayoutParams panelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        panelParams.setMargins(0, 0, 0, dp(14));
        panel.setLayoutParams(panelParams);

        // 1. Volume TTS
        ttsVolumeText = new TextView(this);
        ttsVolumeText.setTextColor(Color.WHITE);
        ttsVolumeText.setTextSize(16f);
        updateTtsVolumeLabel();
        panel.addView(ttsVolumeText);

        Button ttsVolDown = createStyledButton("Kurangi Volume TTS", Color.parseColor("#37474F"));
        ttsVolDown.setOnClickListener(v -> adjustTtsVolume(-0.1f));
        panel.addView(ttsVolDown);

        Button ttsVolUp = createStyledButton("Tambah Volume TTS", Color.parseColor("#455A64"));
        ttsVolUp.setOnClickListener(v -> adjustTtsVolume(0.1f));
        panel.addView(ttsVolUp);

        // 2. Volume Latar Sungai
        riverVolumeText = new TextView(this);
        riverVolumeText.setTextColor(Color.WHITE);
        riverVolumeText.setTextSize(16f);
        updateRiverVolumeLabel();
        panel.addView(riverVolumeText);

        Button riverVolDown = createStyledButton("Kurangi Volume Latar Sungai", Color.parseColor("#37474F"));
        riverVolDown.setOnClickListener(v -> adjustRiverVolume(-0.1f));
        panel.addView(riverVolDown);

        Button riverVolUp = createStyledButton("Tambah Volume Latar Sungai", Color.parseColor("#455A64"));
        riverVolUp.setOnClickListener(v -> adjustRiverVolume(0.1f));
        panel.addView(riverVolUp);

        // 3. Volume Efek Suara
        sfxVolumeText = new TextView(this);
        sfxVolumeText.setTextColor(Color.WHITE);
        sfxVolumeText.setTextSize(16f);
        updateSfxVolumeLabel();
        panel.addView(sfxVolumeText);

        Button sfxVolDown = createStyledButton("Kurangi Volume Efek Suara", Color.parseColor("#37474F"));
        sfxVolDown.setOnClickListener(v -> adjustSfxVolume(-0.1f));
        panel.addView(sfxVolDown);

        Button sfxVolUp = createStyledButton("Tambah Volume Efek Suara", Color.parseColor("#455A64"));
        sfxVolUp.setOnClickListener(v -> adjustSfxVolume(0.1f));
        panel.addView(sfxVolUp);

        // 4. Pilih Mesin TTS
        currentEngineText = new TextView(this);
        currentEngineText.setTextColor(Color.parseColor("#80CBC4"));
        currentEngineText.setTextSize(16f);
        updateEngineLabel();
        panel.addView(currentEngineText);

        Button chooseEngineButton = createStyledButton("Pilih Mesin TTS", Color.parseColor("#00796B"));
        chooseEngineButton.setOnClickListener(v -> showTtsEngineDialog());
        panel.addView(chooseEngineButton);

        return panel;
    }

    private void toggleAudioSettingsPanel() {
        if (audioSettingsPanel.getVisibility() == View.VISIBLE) {
            audioSettingsPanel.setVisibility(View.GONE);
            audioSettingsButton.setText(AUDIO_SETTINGS_OPEN_TEXT);
            audioSettingsButton.setContentDescription(AUDIO_SETTINGS_OPEN_TEXT);
            updateMessage("Pengaturan audio dan TTS ditutup.");
        } else {
            audioSettingsPanel.setVisibility(View.VISIBLE);
            audioSettingsButton.setText(AUDIO_SETTINGS_CLOSE_TEXT);
            audioSettingsButton.setContentDescription(AUDIO_SETTINGS_CLOSE_TEXT);
            updateMessage("Pengaturan audio dan TTS dibuka. Di dalamnya ada volume TTS, volume latar sungai, volume efek suara, dan pilih mesin TTS.");
        }
    }

    private void adjustTtsVolume(float delta) {
        ttsVolume = clamp01(ttsVolume + delta);
        updateTtsVolumeLabel();
        int percent = Math.round(ttsVolume * 100);
        updateMessage("Volume TTS diatur ke " + percent + " persen.");
    }

    private void adjustRiverVolume(float delta) {
        riverVolume = clamp01(riverVolume + delta);
        if (backSoundPlayer != null) {
            backSoundPlayer.setVolume(riverVolume);
        }
        updateRiverVolumeLabel();
        int percent = Math.round(riverVolume * 100);
        updateMessage("Volume latar sungai diatur ke " + percent + " persen.");
    }

    private void adjustSfxVolume(float delta) {
        sfxVolume = clamp01(sfxVolume + delta);
        updateSfxVolumeLabel();
        int percent = Math.round(sfxVolume * 100);
        updateMessage("Volume efek suara diatur ke " + percent + " persen.");
    }

    private void updateTtsVolumeLabel() {
        if (ttsVolumeText != null) {
            ttsVolumeText.setText("Volume TTS: " + Math.round(ttsVolume * 100) + "%");
        }
    }

    private void updateRiverVolumeLabel() {
        if (riverVolumeText != null) {
            riverVolumeText.setText("Volume Latar Sungai: " + Math.round(riverVolume * 100) + "%");
        }
    }

    private void updateSfxVolumeLabel() {
        if (sfxVolumeText != null) {
            sfxVolumeText.setText("Volume Efek Suara: " + Math.round(sfxVolume * 100) + "%");
        }
    }

    private void updateEngineLabel() {
        if (currentEngineText == null) return;
        String activeName = "Bawaan Sistem";
        if (tts != null) {
            String pkg = (selectedTtsEngine != null) ? selectedTtsEngine : tts.getDefaultEngine();
            List<EngineInfo> engines = tts.getEngines();
            if (engines != null && pkg != null) {
                for (EngineInfo info : engines) {
                    if (pkg.equals(info.name)) {
                        activeName = info.label;
                        break;
                    }
                }
            }
        }
        currentEngineText.setText("Mesin TTS Aktif: " + activeName);
    }

    private void showTtsEngineDialog() {
        if (tts == null) {
            updateMessage("Mesin TTS belum siap.");
            return;
        }
        List<EngineInfo> engines = tts.getEngines();
        if (engines == null || engines.isEmpty()) {
            updateMessage("Tidak ada daftar mesin TTS yang terdeteksi.");
            return;
        }

        String[] labels = new String[engines.size()];
        String[] packages = new String[engines.size()];
        for (int i = 0; i < engines.size(); i++) {
            labels[i] = engines.get(i).label;
            packages[i] = engines.get(i).name;
        }

        speak("Pilih mesin TTS dari daftar.");
        new AlertDialog.Builder(this)
                .setTitle("Pilih Mesin TTS")
                .setItems(labels, (dialog, which) -> {
                    String chosenLabel = labels[which];
                    String chosenPkg = packages[which];
                    initTts(chosenPkg);
                    updateMessage("Mesin TTS diganti ke " + chosenLabel + ".");
                })
                .setNegativeButton("Batal", (dialog, which) -> updateMessage("Batal mengganti mesin TTS."))
                .show();
    }

    private float clamp01(float value) {
        if (value < 0.0f) return 0.0f;
        if (value > 1.0f) return 1.0f;
        return Math.round(value * 10f) / 10f;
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
            setMainButtonState("Menunggu Sambaran", false);
            playRawIfExists("lempar");
            updateMessage("Umpan dilempar ke sungai. Tunggu ikan menyambar.");

            int delayMs = (random.nextInt(3) + 2) * 1000; // 2 sampai 4 detik
            handler.removeCallbacks(biteRunnable);
            handler.removeCallbacks(escapeRunnable);
            handler.postDelayed(biteRunnable, delayMs);

        } else if (gameState == 2) {
            handler.removeCallbacks(biteRunnable);
            handler.removeCallbacks(escapeRunnable);

            playRawIfExists("tarik");

            fishCount++;
            totalWeightKg += currentFishWeight;
            pendingValue += currentFishPrice;

            playRawIfExists("dapat");
            gameState = 0;
            setMainButtonState("Lempar Umpan", true);
            updateMessage("Berhasil menangkap " + currentFishName + " " + currentFishWeight +
                    " kilo. Di tas ada " + fishCount + " ikan seberat " + totalWeightKg +
                    " kilo, estimasi nilai Rp" + pendingValue + ".");
        }
    }

    private void handleSellFish() {
        if (fishCount == 0 || pendingValue == 0) {
            updateMessage("Tidak ada ikan di tas untuk dijual. Saldo kamu saat ini Rp" + balance + ".");
            return;
        }

        int soldAmount = pendingValue;
        int soldCount = fishCount;

        balance += soldAmount;
        pendingValue = 0;
        totalWeightKg = 0;
        fishCount = 0;

        playRawIfExists("jual");
        updateMessage("Berhasil menjual " + soldCount + " ikan senilai Rp" + soldAmount +
                ". Total saldo kamu sekarang Rp" + balance + ".");
    }

    private void handleCheckBalance() {
        playRawIfExists("saldo");

        if (fishCount > 0) {
            updateMessage("Saldo terkumpul kamu saat ini Rp" + balance +
                    ". Masih ada " + fishCount + " ikan di tas senilai Rp" + pendingValue + " yang belum dijual.");
        } else {
            updateMessage("Saldo terkumpul kamu saat ini Rp" + balance + ". Tas ikan sedang kosong.");
        }
    }

    private void playRawIfExists(String rawName) {
        try {
            int resId = getResources().getIdentifier(rawName, "raw", getPackageName());
            if (resId != 0) {
                playSfx(resId);
            }
        } catch (Exception ignored) {
        }
    }

    private void updateMessage(String message) {
        statusText.setText(message);
        speak(message);
    }

    private void speak(String text) {
        if (isTtsReady && tts != null && text != null && !text.isEmpty()) {
            Bundle params = new Bundle();
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, ttsVolume);
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "narasi_mancing");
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
                sfxPlayer.setVolume(sfxVolume, sfxVolume);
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
        handler.removeCallbacks(escapeRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(biteRunnable);
        handler.removeCallbacks(escapeRunnable);
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception ignored) {
            }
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
        private float volume;
        private final boolean looping;

        AudioPlayer(Context context, int resId, float volume, boolean looping) {
            this.appContext = context.getApplicationContext();
            this.resId = resId;
            this.volume = volume;
            this.looping = looping;
        }

        void setVolume(float newVolume) {
            this.volume = newVolume;
            try {
                if (player != null) {
                    player.setVolume(volume, volume);
                }
            } catch (Exception ignored) {
            }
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
                    player.setVolume(volume, volume);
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