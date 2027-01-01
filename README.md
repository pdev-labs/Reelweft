# Reelweft

**Every story, woven in.**

Reelweft is a native Android app for browsing, streaming and downloading media from multiple providers. It has an embedded Media3 player, VLC and external-player handoff, an offline MP4 library and a Material You interface. The UI is Kotlin and Jetpack Compose. Provider logic, caching, downloads and the local relay are Rust.

Reelweft is the GPLv3 Android successor to [MovieBox-Tui](https://github.com/mesamirh/MovieBox-Tui).

## Project status

Reelweft is under active development. Development builds are built, signed and tested in GitHub Actions, then published as `dev-<run>` prereleases.

- The interface uses Compose Material 3 in Reelweft blue, with system, light and dark modes plus optional Android 12+ wallpaper colours. The launcher icon, TV banner and player controls use the same palette, and Android 13+ gets a monochrome themed-icon layer.
- Phones use a floating curved bottom dock over the content. Tablets get a navigation rail from 600 dp, adaptive poster and download grids, and a two-pane details layout. System bars are transparent and content clears the dock and system insets.
- Android TV uses the same APK, with a leanback launcher entry, TV banner, focus rings and D-pad navigation.
- Playback uses Media3/ExoPlayer with side-loaded subtitles and custom controls for the seek bar, ±10 seconds, previous and next episode, play/pause, speed, rotation, locking and zoom reset. When an episode ends, Reelweft starts the next one, including the first episode of the next season. An in-process loopback relay handles signed URLs and rewrites DASH manifests and HLS playlists.
- Player gestures are optional VLC-style touch controls: double-tap left or right to seek 10 seconds, double-tap the centre to pause, drag horizontally to scrub, drag on the left for brightness or on the right for volume, hold for temporary 2× speed, and pinch or pan to zoom up to 3×. Gestures can be turned off in Settings.
- Search has debounced MovieBox suggestions and an on-device history of up to 20 recent searches, with per-row delete and a clear-all confirmation.
- The external-player action starts a foreground relay service and opens Android's app chooser with a local stream URL.
- Offline downloads save every selected source as a standalone MP4 in Reelweft's app library. Direct MP4 files use the Rust downloader and keep resume metadata. DASH and HLS sources are read through the loopback relay by a bundled FFmpeg executable: stream copy is tried first, with H.264/AAC transcode as the fallback. The persistent queue supports pause, resume, cancel and retry, runs with a foreground progress notification, and saves subtitle sidecars. A paused DASH or HLS conversion starts again when resumed. Export copies a finished file into public `Movies/Reelweft` with MediaStore on Android 10+ or the system file picker on Android 8 and 9. VLC opens an offline file through a FileProvider `content://` URI with temporary read permission.
- Updates check the newest development release on GitHub Releases without HTTP caching. Reelweft verifies the APK size, SHA-256, version code, package ID and signing certificate, then stages it with a PackageInstaller session. Settings has a persistent Recheck for updates button, and Android asks for confirmation before installing.
- Reelweft sends no telemetry. The GitHub update check is the only automatic request the app makes.

## Repository layout

```text
rust/core/     Shared headless engine (providers, cache, relay, downloads)
rust/ffi/      Small JSON-over-JNI bridge used by Android (libreelweft_ffi.so)
android/       Kotlin and Compose Android app
scripts/       FFmpeg Android build script, emulator smoke flow and UI helper
licenses/      Upstream MIT and Apache-2.0 license texts
.github/       CI, signing, publishing and emulator workflows
```

## Building

All compilation, tests and packaging run in GitHub Actions. Contributors do not need a local Rust or Android toolchain, and release artifacts are built in CI.

The workflow has four jobs:

- `rust` runs the Rust tests and Clippy, then cross-compiles `libreelweft_ffi.so` for arm64-v8a, armeabi-v7a and x86_64.
- `ffmpeg` builds minimal FFmpeg 7.1 binaries for the same three ABIs from source with NDK r27c. It builds static x264 and libxml2 first and writes each FFmpeg binary as `libffmpeg.so`. The job caches sources and finished binaries.
- `android` runs unit tests, builds the debug APK and signed release APK, verifies signatures with `apksigner`, and checks that each ABI contains both native libraries. Pushes to `main` publish the signed APK and `update-dev.json`.
- `emulator` installs the signed development APK on an Android 15 emulator and runs `scripts/emulator-smoke.sh`.

Pull requests stop after the Android build. Signing keys live only in encrypted GitHub Actions secrets and are never exposed to pull requests.

Workflow definition: [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Development builds and updates

Download the latest APK from [GitHub Releases](https://github.com/pdev-labs/Reelweft/releases). Each `dev-<run>` release contains `reelweft-dev.apk` and `update-dev.json`.

Each successful `main` build gets a monotonically increasing `versionCode` derived from UTC time in minutes. The app:

1. Compares its `versionCode` with the newest development build.
2. Downloads the APK and verifies package name, size, SHA-256 and signing certificate against the manifest and the installed app.
3. Opens Android's package installer for confirmation.

Android does not allow normal apps to install updates silently. Development and eventual stable builds share the same signing key and application ID, so each installs over the previous Reelweft build.

## Licensing

Reelweft is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, version 3.

The engine in `rust/core` and portions of the Android port derive from MovieBox-Tui, dual-licensed MIT OR Apache-2.0. Those license texts are retained in [`licenses/`](licenses/), and [`NOTICE.md`](NOTICE.md) lists the main third-party components.

Release APKs bundle an executable built from FFmpeg 7.1 under GPL-3.0-or-later, configured with `--enable-gpl --enable-version3`, together with x264 under GPL-2.0-or-later and libxml2 2.13.5 under MIT. The source URLs and build options are recorded in [`scripts/build-ffmpeg-android.sh`](scripts/build-ffmpeg-android.sh). FFmpeg, x264 and libxml2 source is available from the upstream projects listed there and in [`NOTICE.md`](NOTICE.md).

## Disclaimer

Reelweft hosts and stores no media. It only resolves and plays streams provided by third parties. Users are responsible for complying with the laws and regulations that apply to them.
