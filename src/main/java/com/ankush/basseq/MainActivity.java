package com.ankush.basseq;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.UiModeManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int TAG_STATUS_TV = 0x7F0A0001;
    private static final int TAG_DEVICE_SW = 0x7F0A0002;

    private Switch masterSwitch;
    private TextView statusBadge;

    private Switch bassSwitch;
    private LiquidSliderView bassSlider;
    private TextView bassValueText;

    private Switch extraBassSwitch;

    private Switch trebleSwitch;
    private LiquidSliderView trebleSlider;
    private TextView trebleValueText;

    private LiquidSliderView volumeSlider;
    private TextView volumeValueText;

    private Switch boostSwitch;
    private LiquidSliderView boostSlider;
    private TextView boostValueText;

    private Switch btSwitch;
    private TextView btStatusText;

    private Switch wiredSwitch;
    private TextView wiredStatusText;

    private Switch speakerSwitch;
    private TextView speakerStatusText;

    private ValueAnimator orbAnimator;
    private boolean isApplyingPreset = false;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingDspSync;

    private ContentObserver volumeContentObserver;
    private BroadcastReceiver volumeBroadcastReceiver;

    private static class SliderControlHolder {
        final Switch toggleSwitch;
        final TextView valueText;
        final LiquidSliderView slider;
        final LinearLayout container;

        SliderControlHolder(Switch toggleSwitch, TextView valueText, LiquidSliderView slider, LinearLayout container) {
            this.toggleSwitch = toggleSwitch;
            this.valueText = valueText;
            this.slider = slider;
            this.container = container;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestNotificationPermissionIfNeeded();

        SharedPreferences prefs = getSharedPreferences(EqForegroundService.PREFS_NAME, Context.MODE_PRIVATE);
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int currentVolPct = getSystemMediaVolumePercent(audioManager);

        boolean masterEnabled = prefs.getBoolean("master_enabled", true);

        boolean bassEnabled = prefs.getBoolean("bass_enabled", true);
        int bassVal = clamp(prefs.getInt("bass", 45), 0, 100);
        boolean extraBass = prefs.getBoolean("extra_bass", false);

        boolean trebleEnabled = prefs.getBoolean("treble_enabled", true);
        int trebleVal = clamp(prefs.getInt("treble", 35), 0, 100);

        boolean boostEnabled = prefs.getBoolean("boost_enabled", true);
        int boostVal = clamp(prefs.getInt("volume_boost", 0), 0, 100);

        boolean routeBt = prefs.getBoolean("route_bt", true);
        boolean routeWired = prefs.getBoolean("route_wired", true);
        boolean routeSpeaker = prefs.getBoolean("route_speaker", true);

        final boolean isTv = isTelevisionDevice();
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        boolean isWideScreen = screenWidthDp >= 600 || isTv;

        // Root Scroll Container
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.parseColor("#070B14"));

        // Outer Frame centers content on Tablets & Fire TV and handles Android 15-17 Edge-to-Edge WindowInsets
        final FrameLayout outerFrame = new FrameLayout(this);
        final int baseHPad = isTv ? dp(36) : dp(16);
        final int baseTopPad = isTv ? dp(24) : dp(16);
        final int baseBottomPad = dp(28);
        outerFrame.setPadding(baseHPad, baseTopPad, baseHPad, baseBottomPad);

        outerFrame.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Insets sysBars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                    );
                    v.setPadding(
                        baseHPad + sysBars.left,
                        baseTopPad + sysBars.top,
                        baseHPad + sysBars.right,
                        baseBottomPad + sysBars.bottom
                    );
                } else {
                    v.setPadding(
                        baseHPad + insets.getSystemWindowInsetLeft(),
                        baseTopPad + insets.getSystemWindowInsetTop(),
                        baseHPad + insets.getSystemWindowInsetRight(),
                        baseBottomPad + insets.getSystemWindowInsetBottom()
                    );
                }
                return insets;
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        int rootWidth = isWideScreen ? dp(620) : FrameLayout.LayoutParams.MATCH_PARENT;
        FrameLayout.LayoutParams rootParams = new FrameLayout.LayoutParams(
            rootWidth,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER_HORIZONTAL
        );

        // =========================================================================
        // 1. TOP HEADER BAR (Logo + Title + Master Power Toggle)
        // =========================================================================
        LinearLayout headerCard = createGlassCard("#0F172A", "#1E3A8A", 22, true);
        headerCard.setOrientation(LinearLayout.HORIZONTAL);
        headerCard.setGravity(Gravity.CENTER_VERTICAL);
        headerCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        headerCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                masterSwitch.setChecked(!masterSwitch.isChecked());
            }
        });

        final FrameLayout brandBadge = new FrameLayout(this);
        GradientDrawable orbDrawable = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[]{Color.parseColor("#0B132B"), Color.parseColor("#1D4ED8")}
        );
        orbDrawable.setShape(GradientDrawable.OVAL);
        orbDrawable.setStroke(dp(2), Color.parseColor("#38BDF8"));
        brandBadge.setBackground(orbDrawable);

        ImageView eqLogoView = new ImageView(this);
        eqLogoView.setImageResource(R.drawable.ic_launcher_foreground);
        eqLogoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        brandBadge.addView(eqLogoView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        headerCard.addView(brandBadge, new LinearLayout.LayoutParams(dp(44), dp(44)));

        orbAnimator = ValueAnimator.ofFloat(0.95f, 1.05f);
        orbAnimator.setDuration(1800L);
        orbAnimator.setRepeatMode(ValueAnimator.REVERSE);
        orbAnimator.setRepeatCount(ValueAnimator.INFINITE);
        orbAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        orbAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float scale = (Float) animation.getAnimatedValue();
                brandBadge.setScaleX(scale);
                brandBadge.setScaleY(scale);
            }
        });
        orbAnimator.start();

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(dp(14), 0, dp(8), 0);

        TextView titleText = new TextView(this);
        titleText.setText("BassEQ");
        titleText.setTextSize(21f);
        titleText.setTypeface(Typeface.DEFAULT_BOLD);
        titleText.setTextColor(Color.WHITE);

        statusBadge = new TextView(this);
        statusBadge.setText(masterEnabled ? "OFFLINE DSP ACTIVE" : "DSP BYPASSED");
        statusBadge.setTextSize(11f);
        statusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        statusBadge.setTextColor(masterEnabled ? Color.parseColor("#38BDF8") : Color.parseColor("#64748B"));

        titleCol.addView(titleText);
        titleCol.addView(statusBadge);
        headerCard.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        masterSwitch = new Switch(this);
        masterSwitch.setChecked(masterEnabled);
        masterSwitch.setFocusable(false);
        masterSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isApplyingPreset) return;
                scheduleSaveAndSync(true);
                updateControlsEnabledState(isChecked);
            }
        });
        headerCard.addView(masterSwitch);
        root.addView(headerCard);

        // =========================================================================
        // 2. PRESETS + RESET TO DEFAULT ROW
        // =========================================================================
        LinearLayout presetHeaderRow = new LinearLayout(this);
        presetHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        presetHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        presetHeaderRow.setPadding(dp(4), dp(14), dp(2), dp(8));

        TextView presetsTitle = new TextView(this);
        presetsTitle.setText("SOUND PRESETS");
        presetsTitle.setTextSize(11f);
        presetsTitle.setTypeface(Typeface.DEFAULT_BOLD);
        presetsTitle.setTextColor(Color.parseColor("#94A3B8"));
        presetHeaderRow.addView(presetsTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button resetBtn = new Button(this);
        resetBtn.setText("Reset Default");
        resetBtn.setAllCaps(false);
        resetBtn.setFocusable(true);
        resetBtn.setTextSize(11f);
        resetBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetBtn.setTextColor(Color.parseColor("#38BDF8"));
        resetBtn.setPadding(dp(12), 0, dp(12), 0);
        resetBtn.setBackground(createFocusablePillDrawable("#0F172A", "#1D4ED8", 12));
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetToDefault();
            }
        });
        presetHeaderRow.addView(resetBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)));
        root.addView(presetHeaderRow);

        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);

        // Balanced studio-safe preset curves (zero clipping)
        final String[] presetNames = {"Flat", "Deep Bass", "Vocal", "Club", "Cinema"};
        final boolean[] presetExtras = {false, true, false, true, true};
        final int[][] presetVals = {
            {0, 0, 0},
            {75, 25, 10},
            {20, 70, 10},
            {80, 65, 15},
            {70, 50, 15}
        };

        for (int i = 0; i < presetNames.length; i++) {
            final boolean pExtra = presetExtras[i];
            final int pBass = presetVals[i][0];
            final int pTreble = presetVals[i][1];
            final int pBoost = presetVals[i][2];

            Button btn = new Button(this);
            btn.setText(presetNames[i]);
            btn.setAllCaps(false);
            btn.setFocusable(true);
            btn.setTextSize(11.5f);
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setTextColor(Color.parseColor("#E2E8F0"));
            btn.setPadding(dp(4), 0, dp(4), 0);
            btn.setBackground(createFocusablePillDrawable("#111A2E", "#1E3A8A", 14));
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    applyPresetAtomically(pExtra, pBass, pTreble, pBoost);
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            if (i > 0) lp.leftMargin = dp(6);
            presetRow.addView(btn, lp);
        }
        root.addView(presetRow);

        // =========================================================================
        // 3. MAIN DSP SLIDERS CARD
        // =========================================================================
        LinearLayout slidersCard = createGlassCard("#0B1221", "#1E293B", 22, false);
        slidersCard.setOrientation(LinearLayout.VERTICAL);
        slidersCard.setPadding(dp(16), dp(14), dp(16), dp(16));

        // 3A. BASS SLIDER + TOGGLE
        SliderControlHolder bassHolder = createStudioSliderBlock(
            "Bass",
            formatBassDb(bassVal),
            "0 dB",
            "+15 dB",
            bassEnabled,
            bassVal,
            Color.parseColor("#2563EB"),
            Color.parseColor("#06B6D4"),
            true
        );
        bassSwitch = bassHolder.toggleSwitch;
        bassValueText = bassHolder.valueText;
        bassSlider = bassHolder.slider;
        bassSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isApplyingPreset) return;
                bassSlider.setSliderEnabled(masterSwitch.isChecked() && isChecked);
                scheduleSaveAndSync(true);
            }
        });
        bassSlider.setOnProgressChangedListener(new LiquidSliderView.OnProgressChangedListener() {
            @Override
            public void onProgressChanged(int value, boolean fromUser) {
                bassValueText.setText(formatBassDb(value));
                if (!isApplyingPreset) scheduleSaveAndSync(false);
            }
        });
        slidersCard.addView(bassHolder.container);

        addDivider(slidersCard);

        // 3B. EXTRA BASS SUB-TOGGLE ROW
        LinearLayout extraRow = new LinearLayout(this);
        extraRow.setOrientation(LinearLayout.HORIZONTAL);
        extraRow.setGravity(Gravity.CENTER_VERTICAL);
        extraRow.setPadding(dp(4), dp(10), dp(4), dp(10));

        LinearLayout extraTextCol = new LinearLayout(this);
        extraTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView extraTitle = new TextView(this);
        extraTitle.setText("Extra Bass Boost");
        extraTitle.setTextSize(14f);
        extraTitle.setTypeface(Typeface.DEFAULT_BOLD);
        extraTitle.setTextColor(Color.parseColor("#F8FAFC"));

        TextView extraSub = new TextView(this);
        extraSub.setText("Deep sub-bass shelf + hardware low-end punch");
        extraSub.setTextSize(11.5f);
        extraSub.setTextColor(Color.parseColor("#94A3B8"));

        extraTextCol.addView(extraTitle);
        extraTextCol.addView(extraSub);
        extraRow.addView(extraTextCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        extraBassSwitch = new Switch(this);
        extraBassSwitch.setChecked(extraBass);
        extraBassSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isApplyingPreset) return;
                scheduleSaveAndSync(true);
            }
        });
        extraRow.addView(extraBassSwitch);
        slidersCard.addView(extraRow);

        addDivider(slidersCard);

        // 3C. TREBLE SLIDER + TOGGLE
        SliderControlHolder trebleHolder = createStudioSliderBlock(
            "Treble",
            formatTrebleDb(trebleVal),
            "0 dB",
            "+15 dB",
            trebleEnabled,
            trebleVal,
            Color.parseColor("#7C3AED"),
            Color.parseColor("#EC4899"),
            true
        );
        trebleSwitch = trebleHolder.toggleSwitch;
        trebleValueText = trebleHolder.valueText;
        trebleSlider = trebleHolder.slider;
        trebleSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isApplyingPreset) return;
                trebleSlider.setSliderEnabled(masterSwitch.isChecked() && isChecked);
                scheduleSaveAndSync(true);
            }
        });
        trebleSlider.setOnProgressChangedListener(new LiquidSliderView.OnProgressChangedListener() {
            @Override
            public void onProgressChanged(int value, boolean fromUser) {
                trebleValueText.setText(formatTrebleDb(value));
                if (!isApplyingPreset) scheduleSaveAndSync(false);
            }
        });
        slidersCard.addView(trebleHolder.container);

        addDivider(slidersCard);

        // 3D. LOUDNESS BOOST SLIDER + TOGGLE
        SliderControlHolder boostHolder = createStudioSliderBlock(
            "Loudness Boost",
            formatBoostDb(boostVal),
            "0 dB",
            "+10 dB",
            boostEnabled,
            boostVal,
            Color.parseColor("#D97706"),
            Color.parseColor("#FBBF24"),
            true
        );
        boostSwitch = boostHolder.toggleSwitch;
        boostValueText = boostHolder.valueText;
        boostSlider = boostHolder.slider;
        boostSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isApplyingPreset) return;
                boostSlider.setSliderEnabled(masterSwitch.isChecked() && isChecked);
                scheduleSaveAndSync(true);
            }
        });
        boostSlider.setOnProgressChangedListener(new LiquidSliderView.OnProgressChangedListener() {
            @Override
            public void onProgressChanged(int value, boolean fromUser) {
                boostValueText.setText(formatBoostDb(value));
                if (!isApplyingPreset) scheduleSaveAndSync(false);
            }
        });
        slidersCard.addView(boostHolder.container);

        addDivider(slidersCard);

        // 3E. SYSTEM VOLUME SLIDER (Syncs both ways with hardware volume buttons!)
        SliderControlHolder volHolder = createStudioSliderBlock(
            "Volume",
            currentVolPct + "%",
            "0%",
            "100%",
            true,
            currentVolPct,
            Color.parseColor("#059669"),
            Color.parseColor("#34D399"),
            false
        );
        volumeValueText = volHolder.valueText;
        volumeSlider = volHolder.slider;
        volumeSlider.setOnProgressChangedListener(new LiquidSliderView.OnProgressChangedListener() {
            @Override
            public void onProgressChanged(int value, boolean fromUser) {
                volumeValueText.setText(value + "%");
                if (fromUser) {
                    try {
                        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                        if (am != null) {
                            int maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                            int targetVol = clamp((int) Math.round((value / 100.0) * maxVol), 0, maxVol);
                            am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0);
                        }
                    } catch (Throwable ignored) {}
                }
            }
        });
        slidersCard.addView(volHolder.container);

        LinearLayout.LayoutParams slidersParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        slidersParams.topMargin = dp(12);
        root.addView(slidersCard, slidersParams);

        // =========================================================================
        // 4. OUTPUT DEVICES CARD
        // =========================================================================
        LinearLayout devicesCard = createGlassCard("#0B1221", "#1E293B", 22, false);
        devicesCard.setOrientation(LinearLayout.VERTICAL);
        devicesCard.setPadding(dp(16), dp(10), dp(16), dp(10));

        LinearLayout btRow = createDeviceRow("Bluetooth audio", routeBt, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (!isApplyingPreset) scheduleSaveAndSync(true);
            }
        });
        btStatusText = (TextView) btRow.getTag(TAG_STATUS_TV);
        btSwitch = (Switch) btRow.getTag(TAG_DEVICE_SW);
        devicesCard.addView(btRow);

        addDivider(devicesCard);

        LinearLayout wiredRow = createDeviceRow("Wired connection", routeWired, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (!isApplyingPreset) scheduleSaveAndSync(true);
            }
        });
        wiredStatusText = (TextView) wiredRow.getTag(TAG_STATUS_TV);
        wiredSwitch = (Switch) wiredRow.getTag(TAG_DEVICE_SW);
        devicesCard.addView(wiredRow);

        addDivider(devicesCard);

        LinearLayout speakerRow = createDeviceRow("Built-in speaker", routeSpeaker, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (!isApplyingPreset) scheduleSaveAndSync(true);
            }
        });
        speakerStatusText = (TextView) speakerRow.getTag(TAG_STATUS_TV);
        speakerSwitch = (Switch) speakerRow.getTag(TAG_DEVICE_SW);
        devicesCard.addView(speakerRow);

        LinearLayout.LayoutParams devParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        devParams.topMargin = dp(12);
        root.addView(devicesCard, devParams);

        // =========================================================================
        // 5. OFFLINE PRIVACY & VERSION FOOTER
        // =========================================================================
        TextView footerText = new TextView(this);
        footerText.setText("100% Offline • Anti-Clipping Limiter • v1.0.0");
        footerText.setTextSize(11f);
        footerText.setGravity(Gravity.CENTER);
        footerText.setTextColor(Color.parseColor("#64748B"));
        footerText.setPadding(0, dp(16), 0, dp(4));
        root.addView(footerText);

        outerFrame.addView(root, rootParams);
        scrollView.addView(outerFrame);
        setContentView(scrollView);

        refreshOutputDeviceStatus();
        updateControlsEnabledState(masterEnabled);
        commitSaveAndSyncNow();
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerHardwareVolumeObservers();
        syncVolumeSliderFromSystem();
    }

    @Override
    protected void onStop() {
        unregisterHardwareVolumeObservers();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncVolumeSliderFromSystem();
        refreshOutputDeviceStatus();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
            // Let system change volume first, then immediately update the UI slider
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    syncVolumeSliderFromSystem();
                }
            }, 40L);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (orbAnimator != null) orbAnimator.cancel();
        if (pendingDspSync != null) mainHandler.removeCallbacks(pendingDspSync);
        super.onDestroy();
    }

    private void registerHardwareVolumeObservers() {
        if (volumeContentObserver == null) {
            volumeContentObserver = new ContentObserver(mainHandler) {
                @Override
                public void onChange(boolean selfChange) {
                    syncVolumeSliderFromSystem();
                }
            };
            try {
                getContentResolver().registerContentObserver(
                    Settings.System.CONTENT_URI,
                    true,
                    volumeContentObserver
                );
            } catch (Throwable ignored) {}
        }

        if (volumeBroadcastReceiver == null) {
            volumeBroadcastReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    syncVolumeSliderFromSystem();
                    refreshOutputDeviceStatus();
                }
            };
            try {
                IntentFilter filter = new IntentFilter();
                filter.addAction("android.media.VOLUME_CHANGED_ACTION");
                filter.addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
                filter.addAction(AudioManager.ACTION_HEADSET_PLUG);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(volumeBroadcastReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    registerReceiver(volumeBroadcastReceiver, filter);
                }
            } catch (Throwable ignored) {}
        }
    }

    private void unregisterHardwareVolumeObservers() {
        if (volumeContentObserver != null) {
            try { getContentResolver().unregisterContentObserver(volumeContentObserver); } catch (Throwable ignored) {}
            volumeContentObserver = null;
        }
        if (volumeBroadcastReceiver != null) {
            try { unregisterReceiver(volumeBroadcastReceiver); } catch (Throwable ignored) {}
            volumeBroadcastReceiver = null;
        }
    }

    private void syncVolumeSliderFromSystem() {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int pct = getSystemMediaVolumePercent(am);
        if (volumeSlider != null && volumeValueText != null) {
            volumeSlider.setProgress(pct);
            volumeValueText.setText(pct + "%");
        }
    }

    private void applyPresetAtomically(boolean pExtra, int pBass, int pTreble, int pBoost) {
        isApplyingPreset = true;
        try {
            masterSwitch.setChecked(true);
            bassSwitch.setChecked(pBass > 0 || pExtra);
            trebleSwitch.setChecked(pTreble > 0);
            boostSwitch.setChecked(pBoost > 0);
            extraBassSwitch.setChecked(pExtra);

            bassSlider.setProgress(pBass);
            trebleSlider.setProgress(pTreble);
            boostSlider.setProgress(pBoost);

            bassValueText.setText(formatBassDb(pBass));
            trebleValueText.setText(formatTrebleDb(pTreble));
            boostValueText.setText(formatBoostDb(pBoost));

            updateControlsEnabledState(true);
        } finally {
            isApplyingPreset = false;
        }
        // Single atomic DSP update instead of 8 rapid IPC calls
        scheduleSaveAndSync(true);
    }

    private void resetToDefault() {
        isApplyingPreset = true;
        try {
            masterSwitch.setChecked(true);
            bassSwitch.setChecked(true);
            extraBassSwitch.setChecked(false);
            trebleSwitch.setChecked(true);
            boostSwitch.setChecked(true);

            bassSlider.setProgress(0);
            trebleSlider.setProgress(0);
            boostSlider.setProgress(0);

            bassValueText.setText(formatBassDb(0));
            trebleValueText.setText(formatTrebleDb(0));
            boostValueText.setText(formatBoostDb(0));

            btSwitch.setChecked(true);
            wiredSwitch.setChecked(true);
            speakerSwitch.setChecked(true);

            updateControlsEnabledState(true);
        } finally {
            isApplyingPreset = false;
        }
        scheduleSaveAndSync(true);
        Toast.makeText(this, "Reset to default (0 dB)", Toast.LENGTH_SHORT).show();
    }

    private void scheduleSaveAndSync(boolean immediate) {
        if (pendingDspSync != null) {
            mainHandler.removeCallbacks(pendingDspSync);
        }
        pendingDspSync = new Runnable() {
            @Override
            public void run() {
                commitSaveAndSyncNow();
            }
        };
        if (immediate) {
            mainHandler.post(pendingDspSync);
        } else {
            // 45ms debounce prevents audio glitching when sliding rapidly
            mainHandler.postDelayed(pendingDspSync, 45L);
        }
    }

    private void commitSaveAndSyncNow() {
        boolean masterEnabled = masterSwitch.isChecked();
        getSharedPreferences(EqForegroundService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("master_enabled", masterEnabled)
            .putBoolean("bass_enabled", bassSwitch.isChecked())
            .putInt("bass", clamp(bassSlider.getProgress(), 0, 100))
            .putBoolean("extra_bass", extraBassSwitch.isChecked())
            .putBoolean("treble_enabled", trebleSwitch.isChecked())
            .putInt("treble", clamp(trebleSlider.getProgress(), 0, 100))
            .putBoolean("boost_enabled", boostSwitch.isChecked())
            .putInt("volume_boost", clamp(boostSlider.getProgress(), 0, 100))
            .putInt("media_vol_percent", clamp(volumeSlider.getProgress(), 0, 100))
            .putBoolean("route_bt", btSwitch.isChecked())
            .putBoolean("route_wired", wiredSwitch.isChecked())
            .putBoolean("route_speaker", speakerSwitch.isChecked())
            .commit();

        startOrUpdateService(masterEnabled);
    }

    private void refreshOutputDeviceStatus() {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        boolean hasBt = false;
        boolean hasWired = false;

        if (am != null) {
            AudioDeviceInfo[] outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            for (AudioDeviceInfo dev : outputs) {
                int type = dev.getType();
                if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    type == AudioDeviceInfo.TYPE_BLE_SPEAKER) {
                    hasBt = true;
                } else if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                           type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                           type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                           type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                           type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                           type == AudioDeviceInfo.TYPE_HDMI) {
                    hasWired = true;
                }
            }
        }

        setDeviceStatusLabel(btStatusText, hasBt);
        setDeviceStatusLabel(wiredStatusText, hasWired);
        setDeviceStatusLabel(speakerStatusText, true);
    }

    private void setDeviceStatusLabel(TextView tv, boolean connected) {
        if (tv == null) return;
        if (connected) {
            tv.setText("Connected •");
            tv.setTextColor(Color.parseColor("#34D399"));
        } else {
            tv.setText("Disconnected •");
            tv.setTextColor(Color.parseColor("#F87171"));
        }
    }

    private LinearLayout createDeviceRow(
        String title,
        boolean checked,
        CompoundButton.OnCheckedChangeListener listener
    ) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(8), dp(4), dp(8));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(14f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(Color.parseColor("#F1F5F9"));

        TextView statusTv = new TextView(this);
        statusTv.setText("Disconnected •");
        statusTv.setTextSize(11.5f);
        statusTv.setTypeface(Typeface.DEFAULT_BOLD);
        statusTv.setTextColor(Color.parseColor("#F87171"));

        textCol.addView(titleTv);
        textCol.addView(statusTv);
        row.addView(textCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);

        row.setTag(TAG_STATUS_TV, statusTv);
        row.setTag(TAG_DEVICE_SW, sw);
        return row;
    }

    private SliderControlHolder createStudioSliderBlock(
        String label,
        String initialValueText,
        String minLabel,
        String maxLabel,
        boolean initialToggle,
        int initialProgress,
        int startColor,
        int endColor,
        boolean showSwitch
    ) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(dp(4), dp(8), dp(4), dp(10));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, dp(6));

        TextView titleView = new TextView(this);
        titleView.setText(label + ": ");
        titleView.setTextSize(14.5f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(Color.parseColor("#F8FAFC"));

        TextView valueView = new TextView(this);
        valueView.setText(initialValueText);
        valueView.setTextSize(14.5f);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(endColor);

        topRow.addView(titleView);
        topRow.addView(valueView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Switch toggle = null;
        if (showSwitch) {
            toggle = new Switch(this);
            toggle.setChecked(initialToggle);
            topRow.addView(toggle);
        }
        block.addView(topRow);

        LinearLayout sliderRow = new LinearLayout(this);
        sliderRow.setOrientation(LinearLayout.HORIZONTAL);
        sliderRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView minTv = new TextView(this);
        minTv.setText(minLabel);
        minTv.setTextSize(10.5f);
        minTv.setTypeface(Typeface.DEFAULT_BOLD);
        minTv.setTextColor(Color.parseColor("#64748B"));
        minTv.setGravity(Gravity.CENTER);

        LiquidSliderView slider = new LiquidSliderView(this, startColor, endColor);
        slider.setProgress(initialProgress);
        slider.setSliderEnabled(initialToggle);

        TextView maxTv = new TextView(this);
        maxTv.setText(maxLabel);
        maxTv.setTextSize(10.5f);
        maxTv.setTypeface(Typeface.DEFAULT_BOLD);
        maxTv.setTextColor(Color.parseColor("#64748B"));
        maxTv.setGravity(Gravity.CENTER);

        sliderRow.addView(minTv, new LinearLayout.LayoutParams(dp(34), LinearLayout.LayoutParams.WRAP_CONTENT));
        sliderRow.addView(slider, new LinearLayout.LayoutParams(0, dp(36), 1f));
        sliderRow.addView(maxTv, new LinearLayout.LayoutParams(dp(40), LinearLayout.LayoutParams.WRAP_CONTENT));

        block.addView(sliderRow);

        return new SliderControlHolder(toggle, valueView, slider, block);
    }

    private void addDivider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(Color.parseColor("#18243C"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(1)
        );
        lp.topMargin = dp(2);
        lp.bottomMargin = dp(2);
        parent.addView(line, lp);
    }

    private String formatBassDb(int pct) {
        float db = (pct / 100f) * 15f;
        return String.format(java.util.Locale.US, "+%.1f dB (%d%%)", db, pct);
    }

    private String formatTrebleDb(int pct) {
        float db = (pct / 100f) * 15f;
        return String.format(java.util.Locale.US, "+%.1f dB (%d%%)", db, pct);
    }

    private String formatBoostDb(int pct) {
        float db = (pct / 100f) * 10f;
        return String.format(java.util.Locale.US, "+%.1f dB (%d%%)", db, pct);
    }

    private boolean isTelevisionDevice() {
        UiModeManager uiModeManager = (UiModeManager) getSystemService(Context.UI_MODE_SERVICE);
        boolean isTvMode = uiModeManager != null &&
            uiModeManager.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
        return isTvMode || getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    private LinearLayout createGlassCard(String fillHex, String strokeHex, int radiusDp, boolean focusableCard) {
        LinearLayout card = new LinearLayout(this);
        card.setFocusable(focusableCard);
        card.setClickable(focusableCard);
        if (focusableCard) {
            card.setBackground(createFocusablePillDrawable(fillHex, strokeHex, radiusDp));
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor(fillHex));
            bg.setStroke(dp(1), Color.parseColor(strokeHex));
            bg.setCornerRadius(dp(radiusDp));
            card.setBackground(bg);
        }
        return card;
    }

    private RippleDrawable createFocusablePillDrawable(String fillHex, String strokeHex, int radiusDp) {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.parseColor(fillHex));
        normal.setStroke(dp(1), Color.parseColor(strokeHex));
        normal.setCornerRadius(dp(radiusDp));

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(Color.parseColor("#16233D"));
        focused.setStroke(dp(2), Color.parseColor("#38BDF8"));
        focused.setCornerRadius(dp(radiusDp));

        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{}, normal);

        return new RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#3338BDF8")),
            states,
            null
        );
    }

    private void updateControlsEnabledState(boolean enabled) {
        statusBadge.setText(enabled ? "OFFLINE DSP ACTIVE" : "DSP BYPASSED");
        statusBadge.setTextColor(enabled ? Color.parseColor("#38BDF8") : Color.parseColor("#64748B"));

        bassSwitch.setEnabled(enabled);
        bassSlider.setSliderEnabled(enabled && bassSwitch.isChecked());

        extraBassSwitch.setEnabled(enabled);

        trebleSwitch.setEnabled(enabled);
        trebleSlider.setSliderEnabled(enabled && trebleSwitch.isChecked());

        boostSwitch.setEnabled(enabled);
        boostSlider.setSliderEnabled(enabled && boostSwitch.isChecked());

        volumeSlider.setSliderEnabled(enabled);
    }

    private void startOrUpdateService(boolean masterEnabled) {
        Intent intent = new Intent(this, EqForegroundService.class);
        intent.setAction(masterEnabled ? EqForegroundService.ACTION_APPLY : EqForegroundService.ACTION_STOP);
        if (masterEnabled) {
            startForegroundService(intent);
        } else if (EqForegroundService.isRunning) {
            startService(intent);
        }
    }

    private int getSystemMediaVolumePercent(AudioManager am) {
        if (am == null) return 70;
        int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int cur = clamp(am.getStreamVolume(AudioManager.STREAM_MUSIC), 0, max);
        return clamp((int) Math.round((cur / (double) max) * 100.0), 0, 100);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
