# System Architecture & Technical Reference

**Project Name**: AccentCoach
**Package Name**: `com.toukirstudio.accentcoach`
**Application ID**: `com.toukirstudio.accentcoach` (debug suffix `.debug`)

---

## 1. Core Tech Stack
* **Platform**: Android (Min SDK: 29 / Android 10+, Target SDK: 35, Compile SDK: 36, ABI: `arm64-v8a` for release, `arm64-v8a` + `x86_64` for debug)
* **Language & Tooling**: Kotlin `2.0.21`, Gradle `8.10.2`, AGP `8.8.0`, Java `21`, Kotlinx Serialization
* **Architecture**: Clean Architecture + MVVM with Unidirectional Data Flow (UDF), offline DSP core + optional Gemini audio coaching
* **Dependency Injection**: Manual DI via `AppContainer` with `DispatcherProvider` (zero reflection)
* **UI Toolkit**: Single-Activity Jetpack Compose + Material 3 (System / Light / Dark + Dynamic Monet toggle on Android 12+) + Type-Safe Navigation (`@Serializable` routes)
* **Local Persistence**: Room SQLite (`app_database` v4, non-destructive `MIGRATION_1_2` + `MIGRATION_2_3` + `MIGRATION_3_4`, KSP schema export to `app/schemas`)
* **Preferences**: Jetpack DataStore (`ThemePreferences`: `theme_mode`, `dynamic_color`, `default_playback_speed`, `gemini_voice_name`, `gemini_model_id`, `gemini_api_key_override`, `auto_ai_critique`)
* **Audio I/O & Optional Gemini AI**: Built-in Android SDK (`MediaExtractor`, `MediaCodec`, `AudioRecord`, `MediaPlayer` with `PlaybackParams`, Storage Access Framework), zero-dependency RFC 6455 WebSocket client for Gemini Live TTS (`BidiGenerateContent`), and zero-dependency REST transport for telemetry-grounded Gemini audio-to-audio critique & weak-point drill generation
* **Testing**: JUnit 4, `kotlinx-coroutines-test`, Turbine, Compose UI Test

---

## 2. Database & Schema Hierarchy (`app_database`, Version 4)

* **`app_configs`** (v1 baseline, preserved): `config_key` (PK), `config_value`, `updated_at`
* **`clips`** (added in `MIGRATION_1_2`, `transcript` added in `MIGRATION_2_3`): `id` (PK autoincrement), `title`, `source_name`, `file_path`, `duration_ms`, `peaks_json`, `transcript` (default `''`), `created_at`
* **`attempts`** (added in `MIGRATION_1_2`, `ai_critique_json` added in `MIGRATION_3_4`): `id` (PK autoincrement), `clip_id` (FK -> `clips.id` ON DELETE CASCADE, indexed), `user_file_path`, `transplanted_file_path` (nullable), `melody_score`, `rhythm_score`, `sound_score`, `comparison_json`, `ai_critique_json` (nullable), `created_at`

---

## 3. Pure-Kotlin DSP & Coaching Engine (`domain/engine/`)
Zero Android dependencies. All acoustic engines operate on 16 kHz mono normalized `AudioBuffer` PCM floats:
* **`WavCodec`**: 16-bit mono PCM WAV encode/decode and linear resampling.
* **`AudioPrep`**: Peak normalization, RMS energy frames, silence trimming, VAD mask, smoothing, UI peak downsampling.
* **`PhraseSlicer`**: Energy/pause-based auto-slicing of long podcasts into 3–15 s shadowing phrases.
* **`Fft`**: Pre-emphasis, Hamming window, iterative Cooley-Tukey radix-2 FFT, power spectrum.
* **`PitchTracker`**: YIN F0 estimator (70–450 Hz) with CMND, parabolic interpolation, RMS voicing gate, and 3-frame median smoothing.
* **`PitchNormalizer`**: Speaker-independent Hz -> Semitones (relative to median) -> Z-score normalization + gap interpolation.
* **`MfccExtractor`**: 26-band triangular Mel filterbank, DCT-II (13 MFCCs), CMVN, and Delta velocity features.
* **`DtwAligner`**: Sakoe-Chiba banded Derivative DTW (DDTW) for pitch contours and Delta-weighted cosine-distance DTW for MFCC+Delta vectors (downweights `c0` mic loudness).
* **`ScoringMath`**: Zero-floored linear calibration, Pearson correlation, and contour slope-direction agreement helpers.
* **`RhythmAnalyzer`**: Aligned energy-envelope correlation + syllable-peak nPVI variability + stress-vs-reduced dynamic contrast + speaking rate ratio.
* **`AccentComparator`**: Orchestrates zero-floored Melody/Rhythm/Sound Shape scoring, `isOffTarget` unrelated-speech gate, aligned overlay curves, and timestamped `MismatchSegment` extraction.
* **`TdPsolaEngine`**: Offline pitch-synchronous overlap-add prosody transplantation ("My Voice, Their Melody") preserving user vocal timbre.
* **`WeakPointAggregator`**: Cross-attempt aggregator ranking recurring `WeakArea` habits and collecting recent mispronounced word examples.

---

## 4. Package Architecture Map

```text
com.toukirstudio.accentcoach/
├── AccentCoachApplication.kt
├── MainActivity.kt
├── data/
│   ├── audio/            (AudioDecoder, AudioPlayer, AudioRecorder, ClipFileStore, GeminiClipGenerator, MediaServiceImpls)
│   ├── local/            (AppDatabase v4, Migrations 1->4, DAOs, Entities)
│   ├── preferences/      (ThemePreferences DataStore)
│   ├── remote/gemini/    (WsFrameCodec, Rfc6455WebSocketClient, GeminiLiveAudioClient, GeminiRestTransport, GeminiCritiqueClient, GeminiDrillClient)
│   └── repository/       (ClipRepositoryImpl, AttemptRepositoryImpl, ComparisonSerializer, AiCritiqueSerializer)
├── di/                   (AppContainer, DispatcherProvider, ViewModelFactoryHelper)
├── domain/
│   ├── engine/           (Pure Kotlin DSP pipeline + WeakPointAggregator)
│   ├── model/            (AudioModels, CritiqueModels, TtsModels)
│   └── repository/       (AccentRepositories, MediaServices)
└── ui/
    ├── common/           (ComparisonChart, ComparisonChartDrawing, WaveformComponents, WeakAreaLabels)
    ├── library/          (LibraryScreen, LibraryCards, WeakPointsCard, LibraryDialogs, GenerateAudioDialog, LibraryViewModel)
    ├── navigation/       (AppNavigation: LibraryRoute, PracticeRoute, SettingsRoute)
    ├── practice/         (PracticeScreen, PracticeControls, PracticeUiState, ScriptTeleprompterCard, WordHeatmapSection, ReviewHeroCard, AiCritiqueCard, ComparisonCards, PracticeViewModel)
    ├── screens/          (Baseline MainScreen & MainViewModel retained for baseline tests)
    ├── settings/         (SettingsScreen, GeminiSettingsCard, SettingsViewModel)
    └── theme/            (Color WCAG AAA/AA, Type, Theme with Monet + Light + Dark)
```
