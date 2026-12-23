# Auralis Pro — Audiophile Android Music Player

A visually refined, offline-first Android music player built with **Kotlin**, **Jetpack Compose (Material 3)**, and **AndroidX Media3 ExoPlayer**, featuring automatic full-device song discovery and a custom real-time **32-bit float PCM DSP engine** with a 10-band parametric/shelving EQ and Dolby-inspired 3D spatial surround sound.

## Highlights

- **Automatic Song Discovery (`MusicScanner`)**
  - Queries `MediaStore.Audio.Media` automatically on launch (supports Android 13+ `READ_MEDIA_AUDIO` and Android 8–12 `READ_EXTERNAL_STORAGE`).
  - Live `ContentObserver` picks up newly downloaded or copied audio files in real time.
  - Deep **Rescan Device** button triggers `MediaScannerConnection` across `Music`, `Download`, `Podcasts`, `Audiobooks`, `Recordings`, `Audio`, and `Songs`.
  - Organizes your library automatically into **Songs**, **Albums**, **Artists**, **Folders**, **Playlists**, **Favorites**, **Hi-Res / HQ**, **Recently Played**, and **Most Played**.
  - Supports MP3, FLAC, WAV, AAC/M4A, OGG, OPUS, ALAC, AIFF, and DSD (where device decoders allow).

- **Pro Audio DSP Engine (`ProAudioDspProcessor`)**
  - Runs directly inside Media3 ExoPlayer's `DefaultAudioSink` (32-bit float output enabled) so it works consistently on every Android device — independent of OEM 5-band Equalizer limits.
  - **10-Band RBJ Biquad Graphic EQ** (`31 Hz, 62 Hz, 125 Hz, 250 Hz, 500 Hz, 1 kHz, 2 kHz, 4 kHz, 8 kHz, 16 kHz`, `±15 dB`) with exact mathematical curve rendering over live FFT spectrum bars.
  - **Dolby-Inspired Spatial 3D Profiles**: `Off`, `Music`, `Cinema`, `Dynamic`, `Voice`, and `Studio` (decorrelated early-reflection stereo delay network + binaural crossfeed).
  - **Mid/Side Stereo Soundstage Widener** (`0%–200%`) with **Bass Mono Coherence** (high-passes the Side channel below `140 Hz` so sub-bass stays tight and centered).
  - **Sub-Bass Punch** (75 Hz resonant low-shelf + gentle harmonic warmth exciter) and **Vocal Clarity** (`2.6 kHz` presence lift).
  - **Studio Mastering Controls**: Dynamic RMS **Volume Leveler**, **Auto-Headroom Guard**, and asymptotic `tanh` **True-Peak Soft Limiter** (`-0.3 dBFS` ceiling).
  - **Hardware Spatializer Detection** on Android 12L+ (`SpatializerHelper`).
  - **Zero-Permission Live Visualizer**: Computes a 28-band radix-2 FFT spectrum & L/R peak/RMS VU meters directly from playback PCM buffers (no `RECORD_AUDIO` permission needed).

- **Obsidian Dark Audiophile UI**
  - Dynamic **artwork-extracted accent glow** (`Palette` API) across the Now Playing screen, Mini Player, and Sound Lab.
  - Interactive touch-draggable EQ response curve, 10 vertical precision faders (double-tap to reset), tactile rotary acoustic knobs, and stereo VU peak meters.
  - Swipe left/right on the floating Mini Player to skip tracks.
  - Built-in **Hi-Res Track Info Inspector**, **Sleep Timer**, **Playback Speed (0.5x–2.0x)**, **Favorites**, **Custom Playlists**, and **Custom EQ Presets** persisted with Jetpack DataStore.

## Build & Install

```bash
gradle testDebugUnitTest assembleDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

Install onto a connected Android device with USB debugging enabled:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
