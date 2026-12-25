# 📜 Project History & Audit Log

> **Protocol**: Prepend new entries directly below the separator line (reverse chronological).

### Format Standard
```markdown
## 📦 [YYYY-MM-DD HH:MM AM/PM] · Feature / Fix Title
`STATUS: VERIFIED` · `SCOPE: <e.g. UI + ARCH + BUILD>`

> **TL;DR**: One-sentence high-level summary of what was accomplished and why.

#### ⚡ Highlights
- **[FEAT]** Description of new capabilities or screens.
- **[ARCH]** Structural changes, DI, Room schema, or refactorings.
- **[PERF]** Build optimizations, memory tuning, or query improvements.
- **[FIX]** Bug fixes, edge-case remedies, or contract alignments.

#### 📂 Blast Radius
* **Created**: `path/to/NewFile.kt`
* **Modified**: `path/to/ExistingFile.kt`
```

---

<!-- PREPEND NEW ENTRIES BELOW THIS LINE -->

## 📦 [2026-10-29 06:27 PM] · Toolchain Unification & In-App Theme Architecture
`STATUS: VERIFIED` · `SCOPE: CONFIG + UI + PERSISTENCE`

> **TL;DR**: Unified SDK versions (29/35/36) and Java 21 across the stack, implemented DataStore-backed theme switching with dynamic system bar contrast sync, and optimized R8 for small builds without obfuscation.

#### ⚡ Highlights
- **[ARCH]** Unified toolchain: Min SDK 29, Target SDK 35, Compile SDK 36, and Java 21 (`JavaVersion.VERSION_21` & `JvmTarget.JVM_21`) across all configs, docs, and tests.
- **[FEAT]** Built DataStore-backed `ThemePreferences` supporting `SYSTEM`, `LIGHT`, and `DARK` modes, wired into `AppContainer` and `MainActivity` via `collectAsStateWithLifecycle()`.
- **[FEAT]** Added `MainViewModel` and interactive `ThemeSelectorCard` on `MainScreen` with 100% extracted string resources.
- **[FIX]** Integrated dynamic status/navigation bar contrast synchronization via `WindowInsetsControllerCompat` in `Theme.kt`.
- **[PERF]** Configured R8 with `-dontobfuscate` + `-dontoptimize` in `proguard-rules.pro` for fast, lightweight release builds without name scrambling.
- **[FIX]** Added safe release signing configuration fallback in `app/build.gradle.kts` to prevent build crashes on clean machines.
- **[FIX]** Added Kotlinx Serialization keep rules in `proguard-rules.pro` for Navigation Compose.

#### 📂 Blast Radius
* **Created**: `data/preferences/ThemePreferences.kt`, `ui/screens/MainViewModel.kt`, `ui/MainViewModelTest.kt`
* **Modified**: `app/build.gradle.kts`, `proguard-rules.pro`, `MainActivity.kt`, `AppContainer.kt`, `MainScreen.kt`, `Theme.kt`, `strings.xml`, `TemplateBaselineTest.kt`, `AGENTS.md`, `ARCHITECTURE.md`
