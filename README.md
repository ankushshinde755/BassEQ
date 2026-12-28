# BassEQ (Offline Liquid DSP Equalizer)

[![Release](https://img.shields.io/github/v/release/ankushshinde755/BassEQ?style=flat-square&label=RELEASE&color=2563EB)](https://github.com/ankushshinde755/BassEQ/releases/latest)
[![Release APK](https://img.shields.io/badge/RELEASE%20APK-29%20KB-00C853?style=flat-square)](https://github.com/ankushshinde755/BassEQ/releases/latest)
[![Get it on Obtainium](https://img.shields.io/badge/GET%20IT%20ON-OBTAINIUM-8E24AA?style=flat-square)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.ankush.basseq%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fankushshinde755%2FBassEQ%22%2C%22author%22%3A%22ankushshinde755%22%2C%22name%22%3A%22BassEQ%22%7D)
[![License](https://img.shields.io/badge/LICENSE-MIT-F57C00?style=flat-square)](LICENSE)

> **1-Tap Download:** [Download Latest Release APK](https://github.com/ankushshinde755/BassEQ/releases/latest)

A lightweight, 100% offline liquid DSP audio equalizer for Android phones, tablets, Android TV, and Fire TV Stick. BassEQ uses pure Android SDK audio effects to tune bass, treble, loudness, and system output routes while keeping all settings on-device.

<p align="center">
  <img width="360" alt="BassEQ app screenshot" src="https://github.com/user-attachments/assets/e96c3128-6c25-4738-a675-fdf26cb43ad3">
</p>


## Features

- **Pure Android SDK & Offline DSP:** Uses native `Equalizer`, `BassBoost`, `LoudnessEnhancer`, and `AudioManager` APIs with no internet dependency or third-party SDK bloat.
- **Liquid Animated Controls:** Custom animated liquid-style sliders provide a responsive, hardware-DSP-inspired interface for bass, treble, loudness, and system volume.
- **Studio-Safe Sound Presets:** Switch between **Flat**, **Deep Bass**, **Vocal**, **Club**, and **Cinema** curves, or reset every control to a clean zero-gain default.
- **Independent Audio Routing:** Apply DSP effects separately to Bluetooth, wired audio, and the built-in speaker with automatic detection of the active output route.
- **Gain-Staging Protection:** Balances stacked bass, treble, and loudness effects with headroom scaling to reduce clipping and distortion.
- **Phone, Tablet & TV Ready:** Responsive layout for touch devices plus Android TV / Fire TV leanback launcher support and D-pad-friendly slider controls.
- **Persistent Foreground Audio Engine:** Runs as a foreground media service with a low-priority notification and continues using the last saved DSP profile while enabled.
- **Hardware Volume Sync:** The on-screen volume control follows physical hardware volume buttons and system media-volume changes.

## Offline & Privacy Architecture

- **No Internet Permission:** The app does not declare `INTERNET` and contains no network or cloud-data flow.
- **Local Settings Only:** Presets and control values are stored in private Android `SharedPreferences`; no account or server is required.
- **No Backup Exposure:** Android backup and cloud/USB data extraction are disabled by the app manifest and extraction rules.
- **Safe DSP Bypass:** Releasing the audio effects when the master switch or all gains are disabled restores a direct, untouched system audio path.

## Installation via Obtainium

1. Install [Obtainium](https://github.com/ImranR98/Obtainium).
2. Tap the **Get it on Obtainium** badge at the top of this page, or paste this URL inside Obtainium:
   ```text
   https://github.com/ankushshinde755/BassEQ
   ```
3. Obtainium automatically tracks `vX.Y.Z` GitHub Releases and installs `BassEQ-vX.Y.Z.apk`.

## Repository Layout

```text
BassEQ/
+-- src/main/
|   +-- AndroidManifest.xml
|   +-- java/com/ankush/basseq/
|   |   +-- EqForegroundService.java
|   |   +-- LiquidSliderView.java
|   |   +-- MainActivity.java
|   +-- res/
|   |   +-- drawable/
|   |   +-- layout/
|   |   +-- mipmap-anydpi-v26/
|   |   +-- values/
|   |   +-- values-night/
|   |   +-- xml/
+-- .gitignore
+-- module.toml
+-- proguard-rules.pro
+-- README.md
```

## License

BassEQ is distributed under the MIT License. See [LICENSE](LICENSE) for details.
