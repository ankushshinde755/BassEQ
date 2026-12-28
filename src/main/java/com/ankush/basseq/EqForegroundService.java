package com.ankush.basseq;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Build;
import android.os.IBinder;

public class EqForegroundService extends Service {

    public static final String CHANNEL_ID = "basseq_dsp_channel";
    public static final int NOTIF_ID = 1001;
    public static final String PREFS_NAME = "basseq_state_v1";

    public static final String ACTION_APPLY = "com.ankush.basseq.internal.APPLY";
    public static final String ACTION_STOP = "com.ankush.basseq.internal.STOP";

    public static volatile boolean isRunning = false;

    private Equalizer equalizer;
    private BassBoost bassBoost;
    private LoudnessEnhancer loudnessEnhancer;
    private final Object dspLock = new Object();

    @Override
    public void onCreate() {
        super.onCreate();
        isRunning = true;
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            releaseAudioEffects();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            );
        } else {
            startForeground(NOTIF_ID, notification);
        }

        applySavedDspSettings();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        releaseAudioEffects();
        super.onDestroy();
    }

    private void ensureEffectsAllocated(boolean needEq, boolean needBass, boolean needBoost) {
        if (needEq) {
            if (equalizer == null) {
                try {
                    equalizer = new Equalizer(0, 0);
                } catch (Throwable ignored) {
                    equalizer = null;
                }
            }
        } else if (equalizer != null) {
            try { equalizer.release(); } catch (Throwable ignored) {}
            equalizer = null;
        }

        if (needBass) {
            if (bassBoost == null) {
                try {
                    bassBoost = new BassBoost(0, 0);
                } catch (Throwable ignored) {
                    bassBoost = null;
                }
            }
        } else if (bassBoost != null) {
            try { bassBoost.release(); } catch (Throwable ignored) {}
            bassBoost = null;
        }

        if (needBoost) {
            if (loudnessEnhancer == null) {
                try {
                    loudnessEnhancer = new LoudnessEnhancer(0);
                } catch (Throwable ignored) {
                    loudnessEnhancer = null;
                }
            }
        } else if (loudnessEnhancer != null) {
            try { loudnessEnhancer.release(); } catch (Throwable ignored) {}
            loudnessEnhancer = null;
        }
    }

    private boolean isActiveRouteAllowed(SharedPreferences prefs) {
        boolean allowBt = prefs.getBoolean("route_bt", true);
        boolean allowWired = prefs.getBoolean("route_wired", true);
        boolean allowSpeaker = prefs.getBoolean("route_speaker", true);

        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return true;

        AudioDeviceInfo[] outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        boolean hasBt = false;
        boolean hasWired = false;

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

        if (hasBt) return allowBt;
        if (hasWired) return allowWired;
        return allowSpeaker;
    }

    private void applySavedDspSettings() {
        synchronized (dspLock) {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            boolean masterEnabled = prefs.getBoolean("master_enabled", true);
            boolean routeAllowed = isActiveRouteAllowed(prefs);

            boolean bassEnabled = prefs.getBoolean("bass_enabled", true);
            int bassPercent = clamp(prefs.getInt("bass", 45), 0, 100);
            boolean extraBass = prefs.getBoolean("extra_bass", false);

            boolean trebleEnabled = prefs.getBoolean("treble_enabled", true);
            int treblePercent = clamp(prefs.getInt("treble", 35), 0, 100);

            boolean boostEnabled = prefs.getBoolean("boost_enabled", true);
            int volumeBoostPercent = clamp(prefs.getInt("volume_boost", 0), 0, 100);

            int effectiveBassPct = bassEnabled ? bassPercent : 0;
            int effectiveTreblePct = trebleEnabled ? treblePercent : 0;
            int effectiveBoostPct = boostEnabled ? volumeBoostPercent : 0;

            boolean hasAnyEffectActive = masterEnabled && routeAllowed &&
                (effectiveBassPct > 0 || extraBass || effectiveTreblePct > 0 || effectiveBoostPct > 0);

            // Detach completely from global audio session 0 when bypassed or all sliders are 0 dB
            // so Android system touch/click sounds pass straight through untouched
            if (!hasAnyEffectActive) {
                releaseAudioEffectsLocked();
                return;
            }

            boolean needBass = (effectiveBassPct > 0) || extraBass;
            boolean needEq = needBass || (effectiveTreblePct > 0);
            boolean needBoost = (effectiveBoostPct > 0);

            ensureEffectsAllocated(needEq, needBass, needBoost);

            // Gain-staging headroom: prevent stacked BassBoost + EQ + Loudness from saturating DAC
            float totalLoad = (effectiveBassPct + (extraBass ? 25f : 0f) + effectiveTreblePct + effectiveBoostPct) / 325f;
            float headroomScale = totalLoad > 0.65f ? (0.65f / totalLoad) : 1.0f;
            headroomScale = Math.max(0.68f, Math.min(1.0f, headroomScale));

            // 1. Hardware BassBoost (capped at 820/1000 so sub-bass stays punchy without distortion)
            try {
                if (bassBoost != null) {
                    bassBoost.setEnabled(true);
                    if (bassBoost.getStrengthSupported()) {
                        float effectiveBass = extraBass
                            ? Math.min(100f, Math.max(0f, effectiveBassPct * 0.70f + 22f))
                            : (float) effectiveBassPct;
                        int strength = clamp((int) ((effectiveBass / 100f) * 820f * headroomScale), 0, 820);
                        bassBoost.setStrength((short) strength);
                    }
                }
            } catch (Throwable ignored) {}

            // 2. 5-Band Equalizer (scaled with headroom protection)
            try {
                if (equalizer != null) {
                    equalizer.setEnabled(true);
                    int numBands = equalizer.getNumberOfBands();
                    short[] range = equalizer.getBandLevelRange();
                    int minLevel = range[0];
                    int maxLevel = (int) (range[1] * 0.85f * headroomScale);

                    for (int i = 0; i < numBands; i++) {
                        short band = (short) i;
                        int centerFreqHz = equalizer.getCenterFreq(band) / 1000;
                        int targetLevel;

                        if (centerFreqHz <= 250) {
                            float baseRatio = (effectiveBassPct / 100f) * 0.65f;
                            float extraRatio = extraBass ? 0.25f : 0f;
                            float totalRatio = Math.min(1f, Math.max(0f, baseRatio + extraRatio));
                            targetLevel = (int) (totalRatio * maxLevel);
                        } else if (centerFreqHz <= 2000) {
                            targetLevel = (extraBass && effectiveBassPct > 60) ? (int) (-range[1] * 0.08f) : 0;
                        } else {
                            float trebleRatio = Math.min(1f, Math.max(0f, effectiveTreblePct / 100f));
                            targetLevel = (int) (trebleRatio * maxLevel);
                        }

                        equalizer.setBandLevel(band, (short) clamp(targetLevel, minLevel, range[1]));
                    }
                }
            } catch (Throwable ignored) {}

            // 3. LoudnessEnhancer (clean gain cap at +1000 mB = +10 dB with headroom scaling)
            try {
                if (loudnessEnhancer != null) {
                    loudnessEnhancer.setEnabled(true);
                    int gainMb = clamp((int) ((effectiveBoostPct / 100f) * 1000f * headroomScale), 0, 1000);
                    loudnessEnhancer.setTargetGain(gainMb);
                }
            } catch (Throwable ignored) {}
        }
    }

    private void releaseAudioEffects() {
        synchronized (dspLock) {
            releaseAudioEffectsLocked();
        }
    }

    private void releaseAudioEffectsLocked() {
        try { if (equalizer != null) equalizer.release(); } catch (Throwable ignored) {}
        try { if (bassBoost != null) bassBoost.release(); } catch (Throwable ignored) {}
        try { if (loudnessEnhancer != null) loudnessEnhancer.release(); } catch (Throwable ignored) {}
        equalizer = null;
        bassBoost = null;
        loudnessEnhancer = null;
    }

    private void createNotificationChannel() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "BassEQ Audio Engine",
                NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Keeps hardware bass and equalizer active in the background");
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, EqForegroundService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("BassEQ Active")
            .setContentText("Hardware Bass & Equalizer DSP running offline")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentIntent(openPending)
            .addAction(new Notification.Action.Builder(null, "Turn Off", stopPending).build())
            .setOngoing(true)
            .build();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}