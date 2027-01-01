# Reelweft

**Every story, woven in.**

Reelweft is a native Android app for browsing, streaming and downloading media from multiple providers, with an embedded player, VLC handoff, an offline MP4 library and a Material You interface. The UI is Kotlin and Jetpack Compose; provider logic, caching, downloads and the loopback relay are Rust.

Reelweft is the GPLv3 Android successor to [MovieBox-Tui](https://github.com/mesamirh/MovieBox-Tui).

## Project status

Under active development. The current milestone is a CI-signed development build with provider browsing, search, details, embedded Media3 playback, external-player handoff, GitHub-based updates, a Material You interface in Reelweft blue, and direct-MP4 offline downloads. DASH/HLS standalone MP4 export is the next milestone.

- **App ID:** `com.reelweft`
- **Material You UI:** Compose Material 3 with tonal blue surfaces, large rounded shapes, system/light/dark appearance and optional Android 12+ wallpaper colours in Settings. The launcher icon, TV banner and player controls follow the same blue palette, with a monochrome themed-icon layer on Android 13+.
- **Phone and tablet UI:** Compose Material 3 with a floating curved bottom dock overlaid on top of content on phones (its top edge rises and glides around the selected tab), a navigation rail from 600 dp, adaptive poster/download grids, two-pane details on expanded screens, centred Settings content, edge-to-edge transparent system bars, safe-drawing insets and short lightweight transitions. Tab changes use a soft depth fade-through; opening details uses a gentle shared-axis push.
- **Android TV:** same APK, leanback launcher entry, blue TV banner, remote-friendly focus rings, scaling and D-pad navigation.
- **Playback:** Media3/ExoPlayer with side-loaded subtitles and custom Material You controls (seek bar, ±10 seconds, previous/next episode, play/pause, speed, rotate, lock and zoom reset). When a series episode finishes, the next episode starts automatically, including moving into the next season after a season finale. Signed URLs and DASH rewrites go through an in-process loopback relay; no child process is spawned.
- **Player gestures:** optional VLC-style touch controls — double-tap left/right to seek 10 seconds, double-tap centre to pause, horizontal drag to scrub with a time preview, vertical drag on the left for brightness and on the right for volume, long-press for temporary 2× speed, and pinch/pan to zoom up to 3× with a reset button. Gestures can be turned off in Settings; button and remote controls remain available.
- **Search suggestions and history:** debounced MovieBox suggestions while typing, plus an on-device recent-search list (up to 20 entries) with per-row delete, **Clear all** confirmation, and a **Search history** card in Settings.
- **VLC and external players:** the playback sheet's **Another app** action starts a foreground relay service and hands a local stream URL to Android's app chooser.
- **Offline downloads:** the **Downloads** tab manages a persistent queue with resume metadata, pause/resume/cancel/retry, a foreground progress notification, and an offline library. Files stay in Reelweft's app-managed library for reliable offline playback and VLC handoff; **Export** copies a finished MP4 into public `Movies/Reelweft` (MediaStore on Android 10+, system file picker on Android 8–9). Direct MP4 sources are supported now; DASH/HLS remuxing to a single MP4 is planned next.
- **Updates:** development builds are published as GitHub prereleases. The app checks for them in Settings, verifies any cached package against the offered release, downloads the APK, checks its checksum, version code, application ID and signing certificate, and stages it through Android's PackageInstaller session flow.
- **Privacy:** no telemetry. The GitHub update check is the only automatic external request made by the app itself.

## Repository layout

```text
rust/core/     Shared headless engine (providers, cache, relay, downloads, ...)
rust/ffi/      Small JSON-over-JNI bridge used by Android (libreelweft_ffi.so)
android/       Kotlin + Compose Android app
licenses/      Upstream MIT and Apache-2.0 license texts
.github/       CI, signing, publishing and emulator workflows
```

## Building

**All compilation, tests and packaging run in GitHub Actions.** Contributors do not need a local Rust or Android toolchain, and release artifacts are built reproducibly in CI.

- Pull requests: Rust tests, Android unit tests, debug APK artifact.
- Pushes to `main`: a signed development APK is built, exercised on an Android emulator, and published as a `dev-<run>` prerelease with `update-dev.json`.
- Signing keys live only in encrypted GitHub Actions secrets and are never exposed to pull requests.

Workflow definition: [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Development builds and updates

Download the latest APK from [GitHub Releases](https://github.com/pdev-labs/Reelweft/releases). Each `dev-<run>` release contains `reelweft-dev.apk` and `update-dev.json`.

Each successful `main` build gets a monotonically increasing `versionCode` derived from UTC time in minutes. The app:

1. Compares its `versionCode` with the newest development build.
2. Downloads the APK and verifies package name, size, SHA-256, and signing certificate against the manifest and the installed app.
3. Opens Android's package installer for confirmation.

Android does not allow normal apps to install updates silently. Development and eventual stable builds share the same signing key and application ID, so each installs over the previous Reelweft build.

## Licensing

Reelweft is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, version 3.

The engine in `rust/core` and portions of the Android port derive from MovieBox-Tui, dual-licensed MIT OR Apache-2.0. Those license texts are retained in [`licenses/`](licenses/). Third-party dependencies remain under their respective licenses.

## Disclaimer

Reelweft hosts and stores no media. It only resolves and plays streams provided by third parties. Users are responsible for complying with the laws and regulations that apply to them.
