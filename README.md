# MovieBox-GUI

An Android application for browsing, streaming and (in later milestones) downloading media from the providers supported by the Rust engine. The UI is native Kotlin and Jetpack Compose; provider logic, caching and the loopback relay are Rust.

This repository is the Android successor to [MovieBox-Tui](https://github.com/mesamirh/MovieBox-Tui). It is licensed under **GPL-3.0-only**.

## Project status

Under active development. The first milestone is a CI-signed development build with search, details and an embedded Media3 player. Downloads, live TV, addons, external-player handoff and TV-specific polish follow in later milestones.

- **Phone and tablet UI:** Compose Material 3, adaptive rail on large screens.
- **Android TV:** same app, leanback launcher entry, remote-friendly focus and D-pad navigation.
- **Playback:** Media3/ExoPlayer inside the app, with side-loaded subtitles. Signed URLs and DASH rewrites go through an in-process loopback relay; no child process is spawned.
- **Updates:** development builds are published as GitHub prereleases. The app checks for them in Settings and can download and hand a verified APK to Android's package installer.
- **Privacy:** no telemetry. The only automatic GitHub request is the update check (at most once per launch).

## Repository layout

```text
rust/core/     Shared headless engine (providers, cache, relay, history, ...)
rust/ffi/      Small JSON-over-JNI bridge used by Android
android/       Kotlin + Compose Android app
licenses/      Upstream MIT and Apache-2.0 license texts
.github/       CI, signing, publishing and (later) emulator workflows
```

## Building

**All compilation, tests and packaging run in GitHub Actions.** This is deliberate: contributors do not need a local Rust/Android toolchain, and release artifacts are reproducible from CI.

- Pull requests: Rust tests, Android unit tests, debug APK artifact.
- Pushes to `main`: signed development APK published as a `dev-<run>` prerelease with `update-dev.json`.
- Signing keys live only in encrypted GitHub Actions secrets and are never exposed to pull requests.

Workflow definition: [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Development updates

Each successful `main` build gets a monotonically increasing `versionCode` derived from the UTC time in minutes. Releases are tagged `dev-<run>` and are immutable. The app reads the `update-dev.json` asset from GitHub Releases, compares `versionCode`, downloads the APK, verifies:

1. package name,
2. file size and SHA-256 from the manifest,
3. signing certificate against the installed app.

Android always asks the user to confirm installation. Normal apps cannot silently self-update. Development and eventual stable builds use the same application ID and signing key so one installs over the other.

## Licensing

MovieBox-GUI is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, version 3.

The engine in `rust/core` and portions of the Android port derive from MovieBox-Tui, dual-licensed MIT OR Apache-2.0. Those license texts are retained in [`licenses/`](licenses/). Third-party dependencies remain under their respective licenses.

## Disclaimer

MovieBox-GUI hosts and stores no media. It only resolves and plays streams provided by third parties. Users are responsible for complying with the laws and regulations that apply to them.
