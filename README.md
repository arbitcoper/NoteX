# NoteX

[![Download Latest APK](https://img.shields.io/badge/Download-NoteX.apk-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/arbitcoper/NoteX/releases/latest/download/NoteX.apk)
[![Latest Release](https://img.shields.io/github/v/release/arbitcoper/NoteX?style=for-the-badge&label=Release)](https://github.com/arbitcoper/NoteX/releases/latest)

A cross-device, native **Kotlin + Jetpack Compose** Android notes, tasks, mind-map, doodle, and offline media vault app inspired by **Xiaomi / HyperOS Notes**, built with a **₹0 lifetime budget** and the **Xiaomi-Yellow NoteX Ribbon** visual identity.

## Download & Installation

- **Direct Download (Latest Release):** [Download NoteX.apk](https://github.com/arbitcoper/NoteX/releases/latest/download/NoteX.apk)
- **All Releases:** [GitHub Releases](https://github.com/arbitcoper/NoteX/releases)

### Install on Android (Android 8.0 / API 26+)

1. Tap the **[Download NoteX.apk](https://github.com/arbitcoper/NoteX/releases/latest/download/NoteX.apk)** link on your Android device.
2. Open the downloaded `NoteX.apk` file from your notifications or file manager.
3. If prompted, allow your browser or file manager to **Install unknown apps**, then confirm **Install**.

## Features

- **Notes & Tasks Dual-Tab Home:**
  - Masonry 2-column Grid & compact List views, folder sliding bar (`All`, `Uncategorized`, custom colored folders), search across titles/body/checklists/`#tags`/OCR text, media filters (`Pinned`, `GIFs & Images`, `Voice`, `Doodles`, `Mind Maps`, `Checklists`), tap `+` for instant note creation or hold `+` for Mind Map/Doodle/Templates, and long-press multi-select actions.
  - Dedicated **Tasks** tab with subtasks, priority stars, quick reminder notifications (`WorkManager`), Daily/Weekly/Monthly auto-repeating tasks, check-off animations, and collapsible Completed history.
- **Hidden Private Vault & Recycle Bin:**
  - Pull down past the top of the Notes list (or tap the lock icon) to unlock **Hidden Notes** via **BiometricPrompt**, a local PBKDF2-SHA256 **PIN**, or a **3×3 Pattern Lock** (verifies current lock before resetting or changing, with optional security-question recovery for forgotten PIN/pattern).
  - **Recycle Bin** retains deleted notes for 30 days with Restore, Delete Forever, and Empty Trash.
- **Rich Editor, Animated GIFs, Voice Memos & Offline OCR:**
  - Headings (`H1`–`H3`), Bold, Italic, Underline, Strikethrough, Text & Highlight colors, Left/Center/Right alignment, Bullets, Numbered lists, Indents, Quote/Excerpt blocks, Code blocks, Dividers, and Checklists (with optional auto-sort of checked items).
  - **9 Paper Skins** (Classic, Mi Yellow, Sky Blue, Mint, Blush, Lavender, Ruled, Dot Grid, Obsidian Gold).
  - **Lossless Animated GIFs & Photos** (`Coil` + `ImageDecoderDecoder`/`GifDecoder`), zoomable lightbox, captions, and **on-device ML Kit OCR** ("Recognise Text").
  - **Voice Memos** (`MediaRecorder` `.m4a`) with live amplitude meter, playback seekbar, `1x / 1.5x / 2x` speed toggle, and optional `SpeechRecognizer` transcript.
  - **Note Version History** automatic snapshots & **Templates Gallery**.
- **Doodle Sketchpad & Mind Maps:**
  - **Doodle**: Pen, Marker, Eraser, **Lasso Select & Move** tool, paper styles (Blank/Ruled/Grid), Undo/Redo, and re-editable vector stroke JSON + PNG export.
  - **Mind Map**: Pan/zoom tree canvas (Dual-Side & Right Tree layouts), branch colors, collapse/expand, Text Note ↔ Mind Map conversion, and Markdown export.
- **Quick Capture & Exports:**
  - Floating Quick Note edge handle, Android Share Target (`text/plain` & `image/*` including GIFs), and resizable **Home Screen Widget** (`+ Note`, `+ Task`).
  - Export individual notes as **Long Image Cards (`.png`)**, **Markdown (`.md`)**, **Markdown + Media `.zip`**, or **Plain Text**.
- **₹0 Media Storage, Discrete Auto-Sync & Backup:**
  - Content-addressed **SHA-256 Media Vault** (`filesDir/notex_media/`) deduplicates GIFs/images/audio across notes.
  - **Discrete Incremental Auto-Sync**: automatically pushes only modified visible `vault/notes/<id>.json` / `tasks/<id>.json` and `media/<sha256>.<ext>` blobs on edit (debounced) or every **6 hours** via **SAF/Syncthing Folder** or **GitHub Private Repo** (batched single-commit via Git Data API); hidden notes and hidden-only media are never synced in plaintext.
  - Full `.notex.zip` and optional **AES-256-GCM encrypted `.notex`** backup & restore (`Merge` or `Replace`), excluding hidden vault notes/media by default unless explicitly unlocked and encrypted, plus bulk Markdown export/import.

## Tech Stack

- **Language & UI:** Kotlin 2.0, Jetpack Compose (Material 3), Navigation, Core SplashScreen
- **Persistence:** Room SQLite + Content-Addressed Local Media Vault + SharedPreferences
- **Media & Vision:** Coil (`coil-compose`, `coil-gif`), ML Kit Text Recognition (`16.0.1`), Android `MediaRecorder` / `MediaPlayer`
- **Background & System:** WorkManager, BiometricPrompt, Storage Access Framework (`DocumentFile`), `AppWidgetProvider`

## Project Structure

```text
app/src/main/java/com/notex/app/
├── MainActivity.kt                  # Navigation, Share Intent handler, Widget deep-links, Splash
├── NoteXApplication.kt              # Room DB, MediaVault, BackupManager & Coil GIF setup
├── model/NoteModels.kt              # Blocks, MindMapData, DoodleStroke, NoteSkins, Settings
├── data/
│   ├── Entities.kt & Daos.kt        # Room schema & DAOs
│   ├── NoteXDatabase.kt             # Database singleton & first-run seed
│   ├── MediaVaultManager.kt         # SHA-256 deduplicated media storage & GC
│   └── SettingsStore.kt             # Preferences & PBKDF2 Hidden Vault PIN / Pattern
├── utils/
│   ├── BackupManager.kt             # .notex.zip / AES-256 .notex, PNG card, SAF & GitHub sync
│   ├── DiscreteSyncEngine.kt        # Per-note incremental sync (on edit & 6h WorkManager)
│   ├── MarkdownConverter.kt         # Bidirectional Markdown & Mind Map converter
│   ├── OcrHelper.kt                 # On-device ML Kit text recognition
│   └── ReminderScheduler.kt         # WorkManager task & note notifications
├── widget/NoteXWidgetProvider.kt    # Android Home Screen widget
└── ui/
    ├── theme/Theme.kt               # Mi Yellow & Dark color scheme
    ├── viewmodel/NoteXViewModel.kt  # Reactive state & repository actions
    ├── components/                  # Vault PIN/Pattern dialog, Templates, Quick Note sheet
    └── screens/                     # Home, Editor, Tasks, Doodle, MindMap, Vault, Trash, Backup
```

## Build & Test

### Prerequisites
- JDK 17
- Android SDK (API 35) configured via `local.properties` (`sdk.dir=...`) or `ANDROID_HOME`

### Commands

```powershell
# Run JVM unit tests
.\gradlew.bat testDebugUnitTest --no-daemon

# Build debug APK
.\gradlew.bat assembleDebug --no-daemon

# Install onto a connected device via ADB
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## CI/CD Pipeline

[`.github/workflows/android-ci-release.yml`](.github/workflows/android-ci-release.yml) runs automatically on pushes/PRs to `main`, `v*` tags, and manual `workflow_dispatch`:
- Runs `./gradlew testDebugUnitTest` and uploads test reports.
- Builds `NoteX.apk` (`assembleRelease`, signed with `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` when configured, or default keystore fallback otherwise) and uploads it as a workflow artifact.
- On `v*` tags (or manual dispatch with `version_tag`): publishes a full GitHub Release (`prerelease: false`) with `NoteX.apk` attached.
