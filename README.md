# NoteFix v2

A clean Android Jetpack Compose rewrite of NoteFix, initialized using [`h-smagh/Notefix_app`](https://github.com/h-smagh/Notefix_app) as a reference.

## Stack

- **Kotlin** `2.2.10` + **Jetpack Compose** (`compose-bom` `2025.08.00`, Material 3)
- **AGP** `9.1.1` / **Gradle** `9.3.1`
- **Package / Application ID:** `com.notefix.app`
- **SDK:** `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`
- **Java:** 17

## What's Included

- Clean Gradle & version catalog setup (`gradle/libs.versions.toml`)
- Proper Android `.gitignore` (excludes `.gradle/`, `build/`, keystores, and local config)
- Cool-slate light/dark Material 3 theme (`ui/theme/`) and bundled font families (`res/font/`)
- Launcher icons and logo assets (`res/mipmap-*`, `res/drawable/`)
- Minimal `MainActivity` starter screen and JUnit test stub
- GitHub Actions workflow (`.github/workflows/build-apk.yml`) to build debug APKs and publish them to GitHub Releases on push to `main`

## Local Build

Generate a temporary debug keystore (ignored by git) and assemble the debug APK:

```bash
keytool -genkeypair -v \
  -keystore ./debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -dname "CN=Android Debug,O=Android,C=US" \
  -keyalg RSA -keysize 2048 -validity 10000

./gradlew :app:assembleDebug
```
