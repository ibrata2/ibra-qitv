# Build & install

## Automatic (recommended)
Every push to `main` builds the app on GitHub Actions. Open **Actions → Android CI → latest run → Artifacts** to download:

- `IBRA-QITV-v1.0.0-universal.apk` — works on every device (use this one)
- `IBRA-QITV-v1.0.0-arm64.apk`, `-armeabi-v7a.apk`, `-x86_64.apk` — per-architecture copies
- `IBRA-QITV-v1.0.0.aab` — App Bundle for Google Play
- `SHA256SUMS.txt`

Every push to `main` also publishes (or updates) the GitHub Release `v<versionName>` with these files attached.

> The app has no native code, so the per-ABI APKs contain the same code as the universal one; they are produced because they were requested.

## Local (Android Studio)
1. Install Android Studio (Ladybug or newer) with Android SDK 35 and JDK 17.
2. Open this folder; let Gradle sync (Gradle 8.14.3, AGP 8.7.3, Kotlin 2.0.21).
3. Run `gradle testDebugUnitTest lintDebug assembleRelease bundleRelease`.

Outputs: `app/build/outputs/apk/release/` and `app/build/outputs/bundle/release/`.

## Install
- Phone/tablet: open the APK and allow "install unknown apps" for your file manager.
- Android TV / TV box: copy via USB stick, or `adb install IBRA-QITV-v1.0.0-universal.apk`.
- Car head unit: same as phone (USB stick + file manager).
