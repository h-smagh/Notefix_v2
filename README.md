# NoteFix v2

Android Jetpack Compose rewrite of NoteFix, ported cleanly from [`h-smagh/Notefix_app`](https://github.com/h-smagh/Notefix_app) under `com.notefix.app`.

## Features Included

- **Converter (Home):** Fix NotebookLM notes containing raw LaTeX, Greek letters, math symbols, and Markdown tables into clean Unicode and rich formatted text.
- **Block Editor:** Rich visual & Markdown block editor with bold/italic/code/math/sup/sub formatting, lists, tables, symbol picker, outline sheet, drag-to-reorder, undo/redo, and multi-select actions.
- **Personal Notes:** Save, pin, organize into folders, and send notes back to the converter or export studio.
- **Export Studio:** Customizable note export layouts and formatting.
- **Settings:** Conversion options, theme settings, and animated light/dark mode toggle.

## Stack

- **Kotlin** `2.2.10` + **Jetpack Compose** (`compose-bom` `2025.08.00`, Material 3)
- **AGP** `9.1.1` / **Gradle** `9.3.1`
- **Package / Application ID:** `com.notefix.app`
- **App Name:** `NoteFix v2`
- **SDK:** `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`
- **Java:** 17

## CI / Releases

Pushes to `main` trigger [Build Debug APK](.github/workflows/build-apk.yml), which builds and publishes **`notefix-v2.apk`** to GitHub Releases:

- Latest APK: `https://github.com/h-smagh/Notefix_v2/releases/latest/download/notefix-v2.apk`

## Local Build & Tests

Generate a temporary debug keystore (ignored by git) and run tests / build:

```bash
keytool -genkeypair -v \
  -keystore ./debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -dname "CN=Android Debug,O=Android,C=US" \
  -keyalg RSA -keysize 2048 -validity 10000

./gradlew :app:testDebugUnitTest :app:assembleDebug
```
