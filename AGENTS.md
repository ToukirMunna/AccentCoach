# AGENT MANDATES & CODING INVARIANTS

### 1. Discussion Gate
- Q&A/Discussion: NEVER edit project source files or run modifying commands. Chat first. Planning artifacts (`implementation_plan.md`, `walkthrough.md`) are permitted.
- Edit project code ONLY on explicit imperative instructions (e.g. "implement", "apply") or approved `implementation_plan.md`.
- Pre-existing Work Inviolability: Inspect git status before editing. NEVER reset, overwrite, stash, or discard pre-existing user changes.

### 2. Context Updates
- `ARCHITECTURE.md`: Update ONLY on structural changes (new packages, Room schemas, tech stack, or DI changes).
- `LOGS.md`: **DO NOT read `LOGS.md`** at the start of a conversation or before updating it. On EVERY implemented change or fix (never on pure Q&A/discussion), prepend a **strictly 2-line** entry at the top of `LOGS.md` (below `# Project Logs`) without reading the rest of the file:
  `[YYYY-MM-DD HH:MM AM/PM]`
  `<Summary of changes in a few sentences.>`

### 3. Git & GitHub Protocol
- Automatic Commits & Pushes: Always run `git add` (only task-relevant files, preserving pre-existing user changes), `git commit`, and `git push` automatically every time you finish an implemented change or fix (after updating `LOGS.md` so it is included in the commit).
- Author: `Toukir Munna <toukirahmhedmunna@gmail.com>`, default branch: `main`.

### 4. Architecture & Line Ceilings
- Max 50 lines per `@Composable` function body (excluding parameter signatures).
- Max 250 lines per production kt file (`app/src/main/`). Never exceed this limit.
- If a Composable exceeds 50 lines, extract logical sections into `private` sub-composables or separate component files.
- Test suites (`app/src/test/`): If approaching 250 lines, split into domain-specific test classes (e.g. `ViewModelDspTest.kt`, `ViewModelQualityTest.kt`) rather than reducing test coverage.
- UDF Layer Purity:
  - `ui/`: Rendering & state collection only. Zero business logic. Always collect via `collectAsStateWithLifecycle()`, never raw `collectAsState()`.
  - `ViewModel`: Exposes immutable `StateFlow<UiState>`. Zero Android View/Context references.
  - `domain/engine/`: Pure Kotlin. Zero Android dependencies.
- Lazy Layouts: Explicit, unique `key = { ... }` mandatory for all `items()` in `LazyColumn`/`LazyRow`.

### 5. Zero Hardcoded User-Facing Strings
- 100% of user-facing UI strings in `res/values/strings.xml` via `stringResource(R.string.x, ...)` or `context.getString(R.string.x, ...)`. Zero raw string literals in UI. Technical strings (routes, DB keys, log tags) are exempt.

### 6. Design System & Semantic Colors
- Use only semantic `MaterialTheme.colorScheme` tokens or `ui/theme/Color.kt`.
- Themes: Dynamic Monet (optional toggle on Android 12+), System, Light, and Dark only.
- No pure #000000 / #FFFFFF:
  - Light: BG `#F8F9FA`, Surface `#FEFEFE`, Container `#F1F3F5`.
  - Dark: BG `#121316`, Surface `#1A1C1E`, Container `#222428`.
- WCAG AA contrast minimum. 1.dp `outlineVariant` tactile borders on cards and containers (not plain text/buttons).
- System Bar Contrast Invariant: Status bar and navigation bar icon contrast (`isAppearanceLightStatusBars`/`NavigationBars`) MUST dynamically synchronize with the active theme on every theme change. Zero invisible or low-contrast status bar icons in light mode.

### 7. Zero Emojis
- Material vector icons (`androidx.compose.material.icons.*`) only. Emojis strictly banned in UI, code, and layouts.

### 8. Single Warm Daemon Protocol
- User starts daemon via `start-daemon.bat` (or Mission Control GUI).
- Agent attaches for `testDebugUnitTest` and `assembleDebug`:
  `$env:JAVA_HOME="C:\Java\jdk-21"; $env:PATH="$env:JAVA_HOME\bin;$env:PATH"; .\gradlew.bat --daemon <task>`
- Never pass CLI JVM/heap flags (strictly in `gradle.properties`).
- Daemon check command: `@(Get-CimInstance Win32_Process -Filter "Name='java.exe' AND CommandLine like '%GradleDaemon%'").Count -gt 0` (filtering `Name='java.exe'` prevents PowerShell from matching its own command line).
- Mandatory Pre-check: Always run daemon check before running Gradle. If false (no daemon in RAM): STOP immediately and ask user to run `start-daemon.bat`. NEVER run Gradle commands if no daemon is running.
- Release builds (`assembleRelease`, `bundleRelease`): user-triggered only (`--max-workers=2`).

### 9. Data Safety & Room Migrations
- Room SQLite local-first. Schema changes require explicit non-destructive `MIGRATION_X_Y`. Never use `fallbackToDestructiveMigration()`.

### 10. Wireless ADB & Deployment
- ADB binary: `$adb = "C:\Android\Sdk\platform-tools\adb.exe"`
- Fast Wireless Preset: Subnet preset `192.168.1.x`. Connect shorthand `<last_octet>:<port>` (e.g. `15:42123`). Last address auto-cached in `C:\Projects\Scratch\last_phone.txt`.
- Device Selector (ignores offline/ghost entries):
  `$dev = (& $adb devices | Where-Object { $_ -match '\tdevice$' } | ForEach-Object { ($_ -split '\t')[0] } | Select-Object -First 1)`
- Deploy & Launch Pipeline:
  1. Device Check: If `$dev` is empty: report "No active ADB device detected" immediately and STOP. No retry loops.
  2. Build APK: `.\gradlew.bat --daemon assembleDebug`
  3. Install: `& $adb -s $dev install -r app\build\outputs\apk\debug\app-debug.apk`
  4. Launch: `& $adb -s $dev shell am start -n com.toukirstudio.<appname>.debug/.MainActivity`
- Zero Polling Loops: Never poll progress, loop, or sleep on background tasks/builds/subagents. Stop tools and await reactive notifications.

### 11. Pinned Toolchain & Bootstrap
- Target Hardware: Physical devices via wireless ADB (ARM64 target).
- Package & ApplicationId:
  - Base / Namespace / Release: `com.toukirstudio.<appname>`
  - Debug Builds (automatic suffix): `com.toukirstudio.<appname>.debug`
- SDKs: Min `29` (Android 10+), Target `35`, Compile `36`. Java Target: `JavaVersion.VERSION_21`.
- ABI: `ndk { abiFilters += listOf("arm64-v8a") }` (add `"x86_64"` only if running on desktop emulators).
- New App Bootstrap:
  1. `settings.gradle.kts`: `rootProject.name = "<App_Name>"`
  2. `app/build.gradle.kts`: update `namespace` & `applicationId = "com.toukirstudio.<app_name>"`
  3. `app/src/main/res/values/strings.xml`: update `app_name`
  4. Mandatory Theme Architecture: Every app MUST provide an in-app System / Light / Dark theme switcher plus a Dynamic Monet toggle (Android 12+) in Settings from day one, backed by persistent DataStore preferences and observed app-wide.
- Pinned Golden Stack deps: Gradle `8.10.2`, AGP `8.8.0`, Kotlin `2.0.21`, Compose BOM `2024.11.00`, Room `2.6.1`, JUnit `4.13.2`. NEVER upgrade, downgrade, replace, or add libraries unless explicitly ordered.

### 12. Verification Discipline
- `testDebugUnitTest`: Mandatory for `domain/`, `data/`, ViewModels, Room, algorithms. Never build an APK for pure logic.
- `assembleDebug`: Only for Compose UI, `res/`, manifest, Gradle changes. Fix test failures immediately.
- Test Inviolability: Existing tests are immutable. NEVER delete, weaken, or comment out existing tests/assertions to make builds pass. Fix implementation only.
- Minimal Blast Radius: Surgical edits only. Touch ONLY lines strictly required for the prompt. Never reformat, reorder, or refactor untouched code.

### 13. Workspace & Tooling Invariants
- Zero Android Studio Dependency: Pure standalone OpenJDK 21 at `C:\Java\jdk-21` and Android SDK at `C:\Android\Sdk`.
- Root Invariant: `C:\Projects\` must strictly contain folders only. Never place loose files in the root.
- Global Scripts: All automated workflow scripts are located in `C:\Projects\Scripts\` and globally registered on system `PATH` (`dashboard`, `new-app`, `connect-phone`, `start-daemon`, `stop-daemon`, `deploy`, `status`). Note: Rule 8's `start-daemon.bat` refers to the `start-daemon` command in that scripts folder.

### 14. Contrast & Accessibility Invariant (WCAG AAA / AA)
- Core content, counters, and primary accents must achieve WCAG AAA (≥ 7.0:1) contrast against canvas and surface backgrounds.
- All secondary text, icons, controls, and selection states must strictly maintain WCAG AA (≥ 4.5:1) minimum contrast across every light and dark theme palette.
