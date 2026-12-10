package com.contoh.aplikasiku;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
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

    private static final String PREFS_NAME = "mancing_seru_by_satria_prefs";
    private static final String KEY_BALANCE = "balance";
    private static final String KEY_ROD_LEVEL = "rod_level";
    private static final String KEY_HAS_BOAT_RIVER = "has_boat_river";
    private static final String KEY_HAS_SHIP_RIVER = "has_ship_river";
    private static final String KEY_HAS_SHIP_SEA = "has_ship_sea";
    private static final String KEY_LOCATION_ID = "location_id";

    // Harga alat pancing dan wahana
    private static final int PRICE_ROD_LV2 = 150000;
    private static final int PRICE_ROD_LV3 = 400000;
    private static final int PRICE_BOAT_RIVER = 500000;
    private static final int PRICE_SHIP_RIVER = 1000000;
    private static final int PRICE_SHIP_SEA = 2000000;

    // Faktor pengali agar suara laut lebih pelan daripada suara sungai
    private static final float SEA_AMBIENCE_ATTENUATION = 0.55f;

    // ID Lokasi:
    // 0 = Sungai (awal)
    // 1 = Perahu di Sungai
    // 2 = Kapal di Sungai
    // 3 = Kapal di Laut
    private static final int LOC_RIVER_BANK = 0;
    private static final int LOC_BOAT_RIVER = 1;
    private static final int LOC_SHIP_RIVER = 2;
    private static final int LOC_SHIP_SEA = 3;

    private TextToSpeech tts;
    private boolean isTtsReady = false;
    private String selectedTtsEngine = null;

    private TextView statusText;

    // Kontainer mode tampilan
    private LinearLayout fishingModeLayout;
    private LinearLayout logisticsModeLayout;

    // Tombol mode memancing
    private Button mainActionButton;
    private Button sellButton;
    private Button balanceButton;
    private Button logisticsButton;
    private Button audioSettingsButton;
    private Button exitButton;

    // Tombol mode logistik
    private Button upgradeRod2Button;
    private Button upgradeRod3Button;
    private Button buyBoatRiverButton;
    private Button buyShipRiverButton;
    private Button buyShipSeaButton;
    private Button backButton;

    // Panel Pengaturan Audio dan TTS
    private LinearLayout audioSettingsPanel;
    private TextView ttsVolumeText;
    private TextView backgroundVolumeText;
    private TextView sfxVolumeText;
    private TextView currentEngineText;

    private float ttsVolume = 1.0f;
    private float backgroundVolume = 0.25f;
    private float sfxVolume = 1.0f;
    private boolean isSeaAmbienceActive = false;

    // Pemutar latar & efek suara
    private AudioPlayer backSoundPlayer;
    private MediaPlayer sfxPlayer;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    // Status game: 0 = siap lempar, 1 = menunggu sambaran (tombol nonaktif), 2 = ikan menyambar (tombol tarik aktif)
    private int gameState = 0;

    // Data tersimpan
    private int balance = 0;
    private int rodLevel = 1;
    private boolean hasBoatRiver = false;
    private boolean hasShipRiver = false;
    private boolean hasShipSea = false;
    private int currentLocationId = LOC_RIVER_BANK;

    // Ikan yang ada di tas (belum dijual)
    private int pendingValue = 0;
    private int totalWeightKg = 0;
    private int fishCount = 0;

    private String currentFishName = "";
    private int currentFishWeight = 0;
    private int currentFishPrice = 0;

    private final String[] riverFishNames = {
            "Ikan Gabus", "Ikan Lele", "Ikan Patin", "Ikan Nila",
            "Ikan Gurame", "Ikan Mas", "Ikan Baung", "Ikan Jelawat"
    };

    private final String[] seaFishNames = {
            "Ikan Kakap", "Ikan Kerapu", "Ikan Tenggiri", "Ikan Tuna",
            "Ikan Baronang", "Ikan Marlin", "Ikan Kuwe", "Ikan Layaran"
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

                boolean isSea = isSeaLocation(currentLocationId);
                String[] pool = isSea ? seaFishNames : riverFishNames;
                currentFishName = pool[random.nextInt(pool.length)];

                int minWeight = 1 + (rodLevel - 1) + (currentLocationId / 2);
                int maxWeight = (isSea ? 10 : 6) + (rodLevel * 2) + (currentLocationId * 2);
                currentFishWeight = random.nextInt(maxWeight - minWeight + 1) + minWeight;

                int pricePerKg = getPricePerKg();
                currentFishPrice = currentFishWeight * pricePerKg;

                playRawIfExists("sambar");
                setMainButtonState("Tarik Ikan", true);
                updateMessage("Ikan menyambar di " + getLocationName(currentLocationId) + "! Ada " +
                        currentFishName + " " + currentFishWeight +
                        " kilo. Segera tekan Tarik Ikan sebelum kabur!");

                handler.removeCallbacks(escapeRunnable);
                handler.postDelayed(escapeRunnable, 3000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        loadProgress();
        initTts(null);
        buildUiProgrammatically();
        refreshLogisticsLabels();
        startAmbienceForLocation(currentLocationId);

        updateMessage("Selamat datang di game Mancing Seru by Satria. Lokasi saat ini: " +
                getLocationName(currentLocationId) + ", alat pancing level " + rodLevel +
                ", saldo Rp" + balance + ". Tekan Lempar Umpan untuk mulai.");
    }

    private void loadProgress() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        balance = prefs.getInt(KEY_BALANCE, 0);
        rodLevel = prefs.getInt(KEY_ROD_LEVEL, 1);
        hasBoatRiver = prefs.getBoolean(KEY_HAS_BOAT_RIVER, false);
        hasShipRiver = prefs.getBoolean(KEY_HAS_SHIP_RIVER, false);
        hasShipSea = prefs.getBoolean(KEY_HAS_SHIP_SEA, false);
        currentLocationId = prefs.getInt(KEY_LOCATION_ID, LOC_RIVER_BANK);

        if (rodLevel < 1) rodLevel = 1;
        if (rodLevel > 3) rodLevel = 3;
    }

    private void saveProgress() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit()
                .putInt(KEY_BALANCE, balance)
                .putInt(KEY_ROD_LEVEL, rodLevel)
                .putBoolean(KEY_HAS_BOAT_RIVER, hasBoatRiver)
                .putBoolean(KEY_HAS_SHIP_RIVER, hasShipRiver)
                .putBoolean(KEY_HAS_SHIP_SEA, hasShipSea)
                .putInt(KEY_LOCATION_ID, currentLocationId)
                .apply();
    }

    private boolean isSeaLocation(int locId) {
        return locId == LOC_SHIP_SEA;
    }

    private String getLocationName(int locId) {
        switch (locId) {
            case LOC_BOAT_RIVER:
                return "Perahu di Sungai";
            case LOC_SHIP_RIVER:
                return "Kapal di Sungai";
            case LOC_SHIP_SEA:
                return "Kapal di Laut";
            case LOC_RIVER_BANK:
            default:
                return "Sungai";
        }
    }

    private int getPricePerKg() {
        int basePerKg;
        switch (currentLocationId) {
            case LOC_BOAT_RIVER:
                basePerKg = 25000;
                break;
            case LOC_SHIP_RIVER:
                basePerKg = 40000;
                break;
            case LOC_SHIP_SEA:
                basePerKg = 65000;
                break;
            case LOC_RIVER_BANK:
            default:
                basePerKg = 15000;
                break;
        }

        if (rodLevel == 2) {
            return basePerKg + 10000;
        } else if (rodLevel >= 3) {
            return basePerKg + 25000;
        }
        return basePerKg;
    }

    private float getEffectiveBackgroundVolume(boolean isSea) {
        float effective = isSea ? (backgroundVolume * SEA_AMBIENCE_ATTENUATION) : backgroundVolume;
        if (effective < 0.0f) return 0.0f;
        if (effective > 1.0f) return 1.0f;
        return effective;
    }

    private void startAmbienceForLocation(int locId) {
        if (backSoundPlayer != null) {
            backSoundPlayer.release();
            backSoundPlayer = null;
        }
        int resId = 0;
        boolean useSea = false;
        if (isSeaLocation(locId)) {
            resId = getResources().getIdentifier("laut", "raw", getPackageName());
            if (resId != 0) {
                useSea = true;
            }
        }
        if (resId == 0) {
            resId = R.raw.sungai;
            useSea = false;
        }
        isSeaAmbienceActive = useSea;
        backSoundPlayer = new AudioPlayer(this, resId, getEffectiveBackgroundVolume(isSeaAmbienceActive), true);
        backSoundPlayer.play();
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

        // --- MODE 1: TAMPILAN UTAMA MEMANCING ---
        fishingModeLayout = new LinearLayout(this);
        fishingModeLayout.setOrientation(LinearLayout.VERTICAL);

        mainActionButton = createStyledButton("Lempar Umpan", Color.parseColor("#00897B"));
        mainActionButton.setOnClickListener(v -> handleMainAction());
        fishingModeLayout.addView(mainActionButton);

        sellButton = createStyledButton("Jual Ikan", Color.parseColor("#F57C00"));
        sellButton.setOnClickListener(v -> handleSellFish());
        fishingModeLayout.addView(sellButton);

        balanceButton = createStyledButton("Cek Saldo", Color.parseColor("#1976D2"));
        balanceButton.setOnClickListener(v -> handleCheckBalance());
        fishingModeLayout.addView(balanceButton);

        logisticsButton = createStyledButton("Logistik Memancing", Color.parseColor("#00695C"));
        logisticsButton.setOnClickListener(v -> openLogisticsMode());
        fishingModeLayout.addView(logisticsButton);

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
        fishingModeLayout.addView(audioSettingsButton);

        audioSettingsPanel = buildAudioSettingsPanel();
        fishingModeLayout.addView(audioSettingsPanel);

        exitButton = createStyledButton("Keluar Game", Color.parseColor("#C62828"));
        exitButton.setOnClickListener(v -> {
            saveProgress();
            speak("Keluar dari game Mancing Seru by Satria.");
            finishAffinity();
        });
        fishingModeLayout.addView(exitButton);

        rootLayout.addView(fishingModeLayout);

        // --- MODE 2: TAMPILAN LOGISTIK MEMANCING ---
        logisticsModeLayout = new LinearLayout(this);
        logisticsModeLayout.setOrientation(LinearLayout.VERTICAL);
        logisticsModeLayout.setVisibility(View.GONE);

        upgradeRod2Button = createStyledButton("Upgrade Pancing Level 2", Color.parseColor("#00838F"));
        upgradeRod2Button.setOnClickListener(v -> handleUpgradeRod(2, PRICE_ROD_LV2));
        logisticsModeLayout.addView(upgradeRod2Button);

        upgradeRod3Button = createStyledButton("Upgrade Pancing Level 3", Color.parseColor("#006064"));
        upgradeRod3Button.setOnClickListener(v -> handleUpgradeRod(3, PRICE_ROD_LV3));
        logisticsModeLayout.addView(upgradeRod3Button);

        buyBoatRiverButton = createStyledButton("Perahu Sungai", Color.parseColor("#1565C0"));
        buyBoatRiverButton.setOnClickListener(v -> handlePurchaseLocation(
                LOC_BOAT_RIVER, PRICE_BOAT_RIVER, "Perahu di Sungai", 1
        ));
        logisticsModeLayout.addView(buyBoatRiverButton);

        buyShipRiverButton = createStyledButton("Kapal di Sungai", Color.parseColor("#EF6C00"));
        buyShipRiverButton.setOnClickListener(v -> handlePurchaseLocation(
                LOC_SHIP_RIVER, PRICE_SHIP_RIVER, "Kapal di Sungai", 2
        ));
        logisticsModeLayout.addView(buyShipRiverButton);

        buyShipSeaButton = createStyledButton("Kapal di Laut", Color.parseColor("#AD1457"));
        buyShipSeaButton.setOnClickListener(v -> handlePurchaseLocation(
                LOC_SHIP_SEA, PRICE_SHIP_SEA, "Kapal di Laut", 3
        ));
        logisticsModeLayout.addView(buyShipSeaButton);

        backButton = createStyledButton("Kembali", Color.parseColor("#2E7D32"));
        backButton.setOnClickListener(v -> closeLogisticsMode());
        logisticsModeLayout.addView(backButton);

        rootLayout.addView(logisticsModeLayout);

        scrollView.addView(rootLayout);
        setContentView(scrollView);
    }

    private void openLogisticsMode() {
        if (gameState == 1) {
            handler.removeCallbacks(biteRunnable);
            handler.removeCallbacks(escapeRunnable);
            gameState = 0;
            setMainButtonState("Lempar Umpan", true);
        }
        fishingModeLayout.setVisibility(View.GONE);
        logisticsModeLayout.setVisibility(View.VISIBLE);
        refreshLogisticsLabels();
        updateMessage("Masuk ke Logistik Memancing. Saldo kamu Rp" + balance +
                ". Pilih upgrade alat pancing atau beli perahu dan kapal.");
    }

    private void closeLogisticsMode() {
        logisticsModeLayout.setVisibility(View.GONE);
        fishingModeLayout.setVisibility(View.VISIBLE);
        updateMessage("Kembali ke mode memancing di " + getLocationName(currentLocationId) +
                ", alat pancing level " + rodLevel + ".");
    }

    private void refreshLogisticsLabels() {
        String lv2Text = (rodLevel >= 2)
                ? "Alat Pancing Level 2 (Sudah Dimiliki)"
                : "Upgrade Pancing Level 2 — Rp" + PRICE_ROD_LV2;
        upgradeRod2Button.setText(lv2Text);
        upgradeRod2Button.setContentDescription(lv2Text);

        String lv3Text = (rodLevel >= 3)
                ? "Alat Pancing Level 3 (Sudah Dimiliki)"
                : "Upgrade Pancing Level 3 — Rp" + PRICE_ROD_LV3;
        upgradeRod3Button.setText(lv3Text);
        upgradeRod3Button.setContentDescription(lv3Text);

        String boatRiverText = hasBoatRiver
                ? (currentLocationId == LOC_BOAT_RIVER ? "Perahu di Sungai (Sedang Digunakan)" : "Pakai Perahu di Sungai")
                : "Beli Perahu di Sungai — Rp" + PRICE_BOAT_RIVER;
        buyBoatRiverButton.setText(boatRiverText);
        buyBoatRiverButton.setContentDescription(boatRiverText);

        String shipRiverText = hasShipRiver
                ? (currentLocationId == LOC_SHIP_RIVER ? "Kapal di Sungai (Sedang Digunakan)" : "Pakai Kapal di Sungai")
                : "Beli Kapal di Sungai — Rp" + PRICE_SHIP_RIVER;
        buyShipRiverButton.setText(shipRiverText);
        buyShipRiverButton.setContentDescription(shipRiverText);

        String shipSeaText = hasShipSea
                ? (currentLocationId == LOC_SHIP_SEA ? "Kapal di Laut (Sedang Digunakan)" : "Pakai Kapal di Laut")
                : "Beli Kapal di Laut — Rp" + PRICE_SHIP_SEA;
        buyShipSeaButton.setText(shipSeaText);
        buyShipSeaButton.setContentDescription(shipSeaText);
    }

    private void handleUpgradeRod(int targetLevel, int price) {
        if (rodLevel >= targetLevel) {
            updateMessage("Alat pancing kamu sudah level " + rodLevel + ".");
            return;
        }
        if (targetLevel - rodLevel > 1) {
            updateMessage("Upgrade alat pancing ke level " + (rodLevel + 1) + " terlebih dahulu.");
            return;
        }
        if (balance < price) {
            int kurang = price - balance;
            updateMessage("Saldo belum cukup untuk upgrade ke level " + targetLevel +
                    ". Saldo kamu Rp" + balance + ", masih kurang Rp" + kurang + ".");
            return;
        }

        balance -= price;
        rodLevel = targetLevel;
        saveProgress();
        playRawIfExists("beli");
        refreshLogisticsLabels();
        updateMessage("Berhasil membeli dan upgrade alat pancing ke level " + rodLevel +
                "! Sisa saldo kamu Rp" + balance + ".");
    }

    private void handlePurchaseLocation(int locId, int price, String labelName, int ownedFlagIndex) {
        boolean alreadyOwned = isLocationOwned(ownedFlagIndex);
        if (alreadyOwned) {
            if (currentLocationId == locId) {
                updateMessage("Kamu sudah berada di " + labelName + ".");
            } else {
                currentLocationId = locId;
                saveProgress();
                startAmbienceForLocation(currentLocationId);
                refreshLogisticsLabels();
                updateMessage("Berpindah ke " + labelName + ".");
            }
            return;
        }

        if (balance < price) {
            int kurang = price - balance;
            updateMessage("Saldo belum cukup untuk membeli " + labelName +
                    ". Saldo kamu Rp" + balance + ", masih kurang Rp" + kurang + ".");
            return;
        }

        balance -= price;
        setLocationOwned(ownedFlagIndex);
        currentLocationId = locId;
        saveProgress();
        startAmbienceForLocation(currentLocationId);
        playRawIfExists("beli");
        refreshLogisticsLabels();
        updateMessage("Selamat! Berhasil membeli dan menggunakan " + labelName +
                ". Sisa saldo kamu Rp" + balance + ".");
    }

    private boolean isLocationOwned(int flagIndex) {
        if (flagIndex == 1) return hasBoatRiver;
        if (flagIndex == 2) return hasShipRiver;
        if (flagIndex == 3) return hasShipSea;
        return false;
    }

    private void setLocationOwned(int flagIndex) {
        if (flagIndex == 1) hasBoatRiver = true;
        else if (flagIndex == 2) hasShipRiver = true;
        else if (flagIndex == 3) hasShipSea = true;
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

        backgroundVolumeText = new TextView(this);
        backgroundVolumeText.setTextColor(Color.WHITE);
        backgroundVolumeText.setTextSize(16f);
        updateBackgroundVolumeLabel();
        panel.addView(backgroundVolumeText);

        Button bgVolDown = createStyledButton("Kurangi Volume Background", Color.parseColor("#37474F"));
        bgVolDown.setOnClickListener(v -> adjustBackgroundVolume(-0.1f));
        panel.addView(bgVolDown);

        Button bgVolUp = createStyledButton("Tambah Volume Background", Color.parseColor("#455A64"));
        bgVolUp.setOnClickListener(v -> adjustBackgroundVolume(0.1f));
        panel.addView(bgVolUp);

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
            updateMessage("Pengaturan audio dan TTS dibuka. Di dalamnya ada volume TTS, volume background, volume efek suara, dan pilih mesin TTS.");
        }
    }

    private void adjustTtsVolume(float delta) {
        ttsVolume = clamp01(ttsVolume + delta);
        updateTtsVolumeLabel();
        int percent = Math.round(ttsVolume * 100);
        updateMessage("Volume TTS diatur ke " + percent + " persen.");
    }

    private void adjustBackgroundVolume(float delta) {
        backgroundVolume = clamp01(backgroundVolume + delta);
        if (backSoundPlayer != null) {
            backSoundPlayer.setVolume(getEffectiveBackgroundVolume(isSeaAmbienceActive));
        }
        updateBackgroundVolumeLabel();
        int percent = Math.round(backgroundVolume * 100);
        updateMessage("Volume background diatur ke " + percent + " persen.");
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

    private void updateBackgroundVolumeLabel() {
        if (backgroundVolumeText != null) {
            backgroundVolumeText.setText("Volume Background: " + Math.round(backgroundVolume * 100) + "%");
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
            updateMessage("Umpan dilempar di " + getLocationName(currentLocationId) +
                    ". Tunggu ikan menyambar.");

            int delayMs = (random.nextInt(3) + 2) * 1000;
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

        saveProgress();
        playRawIfExists("jual");
        updateMessage("Berhasil menjual " + soldCount + " ikan senilai Rp" + soldAmount +
                ". Total saldo kamu sekarang Rp" + balance + ".");
    }

    private void handleCheckBalance() {
        playRawIfExists("saldo");

        String locName = getLocationName(currentLocationId);
        if (fishCount > 0) {
            updateMessage("Saldo kamu saat ini Rp" + balance +
                    ". Lokasi " + locName + ", pancing level " + rodLevel +
                    ". Masih ada " + fishCount + " ikan di tas senilai Rp" + pendingValue + " yang belum dijual.");
        } else {
            updateMessage("Saldo kamu saat ini Rp" + balance +
                    ". Lokasi " + locName + ", pancing level " + rodLevel +
                    ". Tas ikan sedang kosong.");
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
        saveProgress();
        if (backSoundPlayer != null) {
            backSoundPlayer.pause();
        }
        handler.removeCallbacks(biteRunnable);
        handler.removeCallbacks(escapeRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        saveProgress();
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
