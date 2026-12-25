# Project Logs
[2026-12-25 06:06 PM]
Upgraded Gemini audio critique with DSP telemetry grounding, anti-stereotype evidence rules, word-by-word ratings with mouth/tongue tips, and Room v4 persistence (`MIGRATION_3_4`, `AiCritiqueSerializer`); added tappable color-coded `WordHeatmapSection`, AI sub-score bars and physical drills in `AiCritiqueCard`, optional Auto-Run AI Critique setting, and Library `WeakPointsCard` with 1-tap Gemini drill clip generation (`WeakPointAggregator`, `GeminiDrillClient`).
[2026-12-25 05:54 PM]
Replaced fat-tail exp scoring with zero-floored Pearson pitch correlation, slope-direction matching, aligned energy-envelope rhythm correlation, Delta-weighted MFCC distance (downweighting c0), and an isOffTarget gate so Bangla/gibberish scores low instead of ~40%; added optional Gemini audio-to-audio accent critique (GeminiCritiqueClient, AiCritiqueCard, OffTargetWarningCard) and ScoringCalibrationTest.
[2026-12-25 05:44 PM]
Moved Gemini API key out of source into gitignored local.properties injected via BuildConfig.GEMINI_API_KEY (plus Settings override), scrubbed the key from git history, updated AGENTS.md Rule 3 to always commit and push after finishing changes, and published the public GitHub repository ToukirMunna/AccentCoach.
[2026-12-25 05:41 PM]
Added Room v3 non-destructive MIGRATION_2_3 (`clips.transcript`), saved exact Gemini TTS scripts automatically, built ScriptTeleprompterCard with live word highlighting and EditScriptDialog, upgraded Play & Review screen with seekable waveform scrubber, live vertical mic meter and recording timer, ReviewHeroCard ring gauge with delta badge and coaching verdict, live playback cursor and Y-axis labels on ComparisonChart, and delete-take button.
[2026-12-25 05:37 PM]
Ported zero-dependency Gemini Live WebSocket TTS from MasterMCQ (WsFrameCodec, Rfc6455WebSocketClient, GeminiLiveAudioClient with General American delivery styles and embedded key fallback), added GeminiClipGenerator (24kHz PCM to 16kHz WAV), wired DataStore voice/model/API-key preferences, added Generate Shadow Clip dialog in Library and Gemini Live TTS controls in Settings, and re-enabled INTERNET permission.
[2026-12-25 05:22 PM]
Implemented full offline Compose UI (Library with SAF import, auto-slice, mic ref recording, rename/delete; Practice Studio with 3-step ladder, DTW pitch/stress chart, tap-to-A/B replay, TD-PSOLA Golden Melody, Rhythm Contrast, Take History; Settings with System/Light/Dark + Dynamic Monet + speed), fixed strings.xml positional format and deprecated icon warning, updated ARCHITECTURE.md, and verified tests and debug APK build.
[2026-12-25 05:14 PM]
Added Room v2 schema (ClipEntity, AttemptEntity, DAOs, non-destructive MIGRATION_1_2), JSON ComparisonSerializer, Clip/Attempt repositories, offline audio I/O (ClipFileStore, AudioDecoder, AudioRecorder, AudioPlayer with speed/loop/A-B), and wired AppContainer; verified with unit tests.
[2026-12-25 05:13 PM]
Implemented pure-Kotlin offline DSP engine (WavCodec, AudioPrep, PhraseSlicer, Fft, PitchTracker/YIN, PitchNormalizer semitone+Z-score, MfccExtractor CMVN+Delta, DtwAligner DDTW/cosine, RhythmAnalyzer nPVI/stress contrast, AccentComparator, TdPsolaEngine) and verified all unit tests pass.
[2026-12-25 05:10 PM]
Fixed AGENTS.md bottlenecks (self-matching daemon filter, push-only-when-remote-exists, Dynamic Monet theme clarity, script reference), pinned JVM/Kotlin daemon args in gradle.properties, fixed Color.kt WCAG AAA/AA contrast and removed pure white, wired dynamicColor in ThemePreferences/MainActivity, and switched AndroidManifest permissions to offline RECORD_AUDIO.
