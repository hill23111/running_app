# Stride

A personal running tracker for Android, built as a native app (Kotlin + Jetpack Compose).

## Features

- **Live tracking**: start, pause, resume and finish a run. GPS runs in a foreground service, so tracking keeps going with the screen locked or the app in the background. A notification shows distance, time and pace, with Pause/Finish buttons.
- **Live stats**: distance, moving time, current pace (last ~30 s) and average pace.
- **Map**: your route drawn live on an OpenStreetMap map (no API key needed).
- **History**: every finished run is saved on the phone (SQLite), with route map, per-km splits, and fastest 1K/5K/10K within that run. Runs can be deleted.
- **Stats**: this week / this month / all-time totals, weekly and monthly distance charts, and personal bests (fastest 1K, 5K, 10K, longest run, longest time).

All data stays on the device. Internet is only used to load map tiles.

## Install on your phone

1. On your Android phone, open the [latest release](../../releases/latest) (or the `preview` pre-release for builds from a branch) and download the `Stride-<number>.apk` file.
2. Open the downloaded file. If Android asks, allow your browser or Files app to **install unknown apps**, then tap **Install**.
3. Open Stride and tap **Start**. Allow **Precise** location ("While using the app") and notifications.
4. Recommended: tap the "allow unrestricted battery" link on the Run screen so the phone never pauses tracking during a long run. On Samsung, Xiaomi or OnePlus phones also check Settings > Apps > Stride > Battery and set it to **Unrestricted**.

Newer builds install over the old one and keep your run history, as long as they come from this repo's workflow (same signing key).

## Build

The GitHub Actions workflow `.github/workflows/build-apk.yml` builds a signed release APK on every push, uploads it as a workflow artifact, and publishes it as a GitHub release (`latest` from `main`, `preview` from other branches).

Release builds are signed with `app/stride-sideload.jks`, a key committed to the repo on purpose so every build installs over the previous one and keeps your run history. It is not secret, so anyone could sign an APK with it: only install Stride APKs from this repo's releases. To switch to a private key, add repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` and `KEY_ALIAS` (changing keys means one last uninstall).

Local build (needs the Android SDK and JDK 17):

```
./gradlew assembleRelease
```

## Roadmap

- Audio pace alerts every km
- 5K / 10K training plans
- GPX export/import and Strava sync
- Cloud backup
