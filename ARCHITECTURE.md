# 🏗️ System Architecture & Technical Reference

**Project Name**: AccentCoach
**Package Name**: `com.toukirstudio.accentcoach`  
**Application ID**: `com.toukirstudio.accentcoach`  

---

## 1. Core Tech Stack
* **Platform**: Android (Min SDK: 29 / Android 10+, Target SDK: 35, Compile SDK: 36, ABI: `arm64-v8a` for release, `arm64-v8a` + `x86_64` for debug emulators)
* **Language & Tooling**: Kotlin `2.0.21`, Gradle `8.10.2`, AGP `8.8.0`, Java `21`, Kotlinx Serialization
* **Architecture**: Clean Architecture + MVVM with Unidirectional Data Flow (UDF)
* **Dependency Injection**: Manual DI via `AppContainer` with `DispatcherProvider` (Zero-reflection, zero-overhead, instant compilation)
* **UI Toolkit**: Single-Activity Jetpack Compose + Material 3 (Monet + Light + Dark) + Type-Safe Navigation (`@Serializable` routes)
* **Local Persistence**: Room SQLite (Local-First, TypeConverters, Non-Destructive Migrations, KSP schema export to `app/schemas`)
* **Remote Networking (Optional)**: Retrofit / Ktor / Firebase / WebSockets
* **Preferences**: Jetpack DataStore / EncryptedSharedPreferences
* **Async & Concurrency**: Kotlin Coroutines (abstracted via `DispatcherProvider`) + Flow
* **Testing Pipeline**: JUnit 4, `kotlinx-coroutines-test` (`runTest`), Turbine (`Flow.test {}`), Compose UI Test Rule
* **Background Tasks**: Android WorkManager (Periodic & OneTime Workers)
* **Build & Shrinking**: R8 Minification + Resource Shrinking (-dontobfuscate, -dontoptimize) + ProGuard Keep Rules

---

## 2. Database & Schema Hierarchy

### Room Database (`app_database`, Version 1)

* **`app_configs` Table**:
  * `config_key` (`TEXT PRIMARY KEY NOT NULL`)
  * `config_value` (`TEXT NOT NULL`)
  * `updated_at` (`INTEGER NOT NULL`)

---

## 3. Core Domain Engines & Business Logic

*(Document core business logic engines, calculators, algorithms, or sync processors here)*

---

## 4. Workspace & Repository Structure

```text
AccentCoach/
├── .editorconfig         <-- Formatting rules (UTF-8, LF, 4-space indent)
├── .gitattributes        <-- Line ending normalization
├── app/                  <-- Main application module (schemas/, src/)
├── gradle/               <-- Pinned Gradle wrapper & libs.versions.toml
├── AGENTS.md             <-- Machine contract & coding invariants
├── ARCHITECTURE.md       <-- System architecture & package reference
├── LOGS.md               <-- Audit history
├── build.gradle.kts      <-- Root build script
├── settings.gradle.kts   <-- Repository & project definitions
├── gradle.properties     <-- JVM & compiler flags
├── gradlew / gradlew.bat <-- Universal Gradle wrapper binaries
└── release-key-TKR.jks   <-- Universal release keystore (gitignored)
```

---

## 5. Package Architecture Map

> *Note: This package hierarchy is the foundational baseline. Create feature-specific sub-packages and modular files under their respective architectural layers (`data/`, `domain/`, `service/`, `ui/`) as features expand to maintain clean separation and respect the 250-line file ceiling.*

```text
[package_name]/
├── AccentCoachApplication.kt <-- Application host for DI container
├── data/
│   ├── local/            <-- AppDatabase, DAOs (AppConfigDao), Entities (AppConfigEntity)
│   ├── remote/           <-- Remote API Clients, DTOs, WebSockets, Firebase Data Sources
│   ├── preferences/      <-- DataStore (ThemePreferences) / SharedPreferences Wrappers
│   └── repository/       <-- Repository Implementations
├── di/
│   ├── AppContainer.kt           <-- Manual DI Container (zero-reflection)
│   ├── DispatcherProvider.kt     <-- Coroutine Dispatchers abstraction for testability
│   └── ViewModelFactoryHelper.kt <-- CreationExtras & ViewModelProvider.Factory bridge
├── domain/
│   ├── engine/           <-- Business Logic Engines & Algorithmic Processors
│   ├── model/            <-- Domain Data Classes
│   └── repository/       <-- Repository Interfaces
├── service/
│   ├── worker/           <-- WorkManager Workers
│   ├── receiver/         <-- Broadcast Receivers
│   └── notification/     <-- System Notification Helpers
├── ui/
│   ├── common/           <-- Reusable UI Components (Cards, Buttons, Dialogs)
│   ├── screens/          <-- Feature Screens & Decomposed Composables (MainScreen, MainViewModel)
│   ├── theme/            <-- Color, Type, Theme (Monet + Light + Dark)
│   └── navigation/       <-- Type-Safe Compose Navigation Graph (AppNavigation.kt)
└── MainActivity.kt       <-- Edge-to-Edge Single-Activity Host
```