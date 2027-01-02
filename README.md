# Reelweft

**Every story, woven in.**

Reelweft is a native Android app for browsing, streaming and downloading media from multiple providers. It has an embedded Media3 player, VLC and external-player handoff, an offline MP4 library and a Material You interface. The UI is Kotlin and Jetpack Compose. Provider logic, caching, downloads and the local relay are Rust.

Reelweft is the GPLv3 Android successor to [MovieBox-Tui](https://github.com/mesamirh/MovieBox-Tui).

## Project status

Reelweft uses two branches and matching update channels. `stable` is the default branch and publishes versioned releases from `android/version.properties`. Every push to `dev` builds, signs and tests a `dev-<run>` prerelease.

- The interface uses Compose Material 3 in Reelweft blue, with system, light and dark modes plus optional Android 12+ wallpaper colours. The adaptive launcher icon is a flat Material You split-loop play mark on a tonal blue container with day and night variants, Android 13+ gets a monochrome themed-icon layer, and the TV banner uses the same mark and palette. Spring press and focus motion is shared across buttons, cards, chips, switches, navigation and player controls; opening Settings plays a shared-axis slide and scale transition with staggered card reveals.
- Layouts adapt to the actual window width and height, including rotation, split-screen and resizable windows. Phones use a floating curved bottom dock over the content; from 600 dp a navigation rail takes over and narrows in short landscape windows. Poster, watchlist, playlist, search and player recommendation grids never collapse to one oversized column on small phones and grow up to seven balanced columns on tablets and TVs, while download cards flow from one to three columns. Content uses shared responsive gutters and max-width containers, large page titles shrink in short landscape windows, details and Settings use two panes on expanded displays, and action bars, preference headers, sheet buttons and player controls wrap or stack instead of clipping. Dialogs, bottom sheets and the half-screen player stay centered and bounded on tablets and TVs, sheets scroll in landscape, and the player keeps large-screen orientation unlocked instead of forcing portrait. System bars are transparent and content clears the dock and system insets.
- Android TV uses the same APK, with a leanback launcher entry and TV banner. On TV, tabs switch without horizontal paging, D-pad direction repeats are rate-limited and cleared on key-up, focus loss and pause so focus cannot run away, and every interactive control gets a high-contrast focus ring and lift so the focused option is obvious from across the room. The Search field never traps the D-pad: left and right reach the clear and voice buttons, down jumps to suggestions or the provider filters, and recent searches and provider chips are fully focusable.
- Playback uses Media3/ExoPlayer with side-loaded subtitles and custom controls for the seek bar, ±10 seconds, previous and next episode, play/pause, speed, fullscreen, picture-in-picture, locking and zoom reset. The player opens as a YouTube-style half-screen card with a slim bottom progress bar, the running series' season and episode chips and recommended titles below; fullscreen hides the rest of the UI. When an episode or playlist item ends, Reelweft starts the next one automatically. An in-process loopback relay handles signed URLs and rewrites DASH manifests and HLS playlists.
- Playback keeps running when you leave the player: minimize it to a floating mini-player over the rest of the app, expand it again with one tap, use Android picture-in-picture, or let audio continue in the background with a media notification. Back from the player minimizes instead of stopping.
- Player gestures are optional VLC-style touch controls: double-tap left or right to seek 10 seconds and double-tap the centre to pause in both half-screen and fullscreen, drag horizontally to scrub, drag on the left for brightness or on the right for volume, hold for temporary 2× speed, and pinch or pan to zoom up to 3×. Drag down in half-screen to minimize and drag up to enter fullscreen. The advanced fullscreen gestures can be turned off in Settings.
- Search covers MovieBox, NetMirror, 4KHDHub, Dramachi, CircleFTP, DhakaFlix and every enabled custom provider. **All** is the default and searches the built-in providers plus enabled custom providers at once, merging results, tolerating a failed source, and labelling results with their provider or custom add-on name. Each enabled custom provider gets its own Search chip using the name you gave it, or **Custom providers** when the name is empty. Picking another provider shows only that provider's results. Search opens with the saved default provider from Settings, and changing the chips on Search is temporary. Results load more pages automatically near the bottom, skip duplicates, and show a small footer with retry if a page fails. It also has debounced MovieBox suggestions and an on-device history of up to 20 recent searches; deleting one search or clearing all of them asks for confirmation and offers an Undo button for 3 seconds. NetMirror searches its Netflix, Prime Video and Hotstar catalogs together and resolves playback through the NewTV API; its HLS streams run through the same relay, player and FFmpeg download path as other sources.
- Incognito mode is available from Search, You and Settings. While it is on, new searches, watch progress and resume points are not saved and recent searches are hidden. Downloads, watchlist entries and playlists you add on purpose are still kept.
- Settings has an Advanced section with a warning and detailed info dialogs. NetMirror server override and custom providers live there. Add or edit a custom provider from a Stremio-compatible add-on base URL, manifest URL or `stremio://` link, with an optional name and a clipboard paste button. Leave the name empty to show as **Custom providers**, or enter a name to use it for the Search chip, Home chip, default provider picker, Home cards and source labels. Reelweft checks the manifest, lists what it provides, lets you enable, disable, edit or remove it, keeps its id and switch state when edited, and warns when another provider already uses that link. Removing a custom provider asks for confirmation and offers an Undo button for 3 seconds. Every Settings card has an info button with a longer guide.
- Playback remembers where you left off. Online progress is stored per provider, title, season and episode; offline progress is stored per download. Reelweft saves about once a second and immediately on pause, backgrounding, back, episode changes and completion. Videos under 5 seconds or near the end start from the beginning, and the last 8% marks a title watched. Resuming always resolves a fresh stream and keeps the preferred release and subtitle choice.
- The **You** tab holds quick preferences, Continue watching (the latest unfinished episode per show), the Watchlist, custom Playlists and Watch history. Watch history is an on-device list of up to 200 entries with per-item removal and clear-all; both ask for confirmation and offer Undo for 3 seconds. Any title can be saved from its details page with the bookmark button, and Watchlist items open straight back to details. Removing from the Watchlist also asks first and can be undone for 3 seconds. Settings is one tap away from You and keeps appearance, playback, provider, search, NetMirror and licensing controls; update checks and channel controls live in Quick preferences on You. Your history, watchlist, playlists and preferences stay on this device.
- Home mixes MovieBox pages with catalogs from enabled custom providers, deduplicates titles, and shuffles them with a fresh seed on every launch and pull-to-refresh. The same provider chips as Search sit below the Search bar on Home: **All**, every built-in provider (**MovieBox**, **NetMirror**, **4KHDHub**, **Dramachi**, **CircleFTP**, **DhakaFlix**) and each enabled custom provider by its chosen name (or **Custom providers** when unnamed). Picking a chip filters the mix, featured carousel and recommendation rows to that source; **All** keeps the full mixed feed. Providers without a Home catalog show their own empty state until they return titles or you search them. A featured carousel of five to six titles auto-slides with smooth scale and fade, shows page dots, preloads the next poster, and pauses while touched, focused or in the background. Scrolling near the bottom loads the next page automatically with a loading footer and retry state; when sources run out, the collected pool reshuffles so the feed keeps going. A circular up-arrow button appears once Home, Search results or Downloads scroll away from the start. A small on-device cache paints Home quickly on launch while fresh titles load. Pull down on Home or on Search results to reload through an expressive Material You capsule that appears below the search bar, grows and turns as it is pulled; approaching the threshold, the arrow shrinks and morphs into the animated wavy circular spinner that keeps moving while refreshing the feed or rerunning the current search. On phones, swipe horizontally across the bottom tabs to move between Home, Search, Downloads and You.
- Every title card shows a three-dot menu and supports long-press for the same actions: play now, add or remove from Watchlist, add to a playlist, view details and find similar titles.
- Custom playlists live on the device. Create, rename and delete up to 50 playlists (60-character names, 500 titles each), add titles from any title menu, play a whole playlist with automatic next-item playback, or remove items from a playlist page. Deleting a playlist or removing a title asks for confirmation and offers an Undo button for 3 seconds.
- Loading screens use animated skeleton placeholders for the home feed, search results and details. Active, queued and preparing downloads and updates show a Material You wavy linear progress: a slim rounded track with a stop-indicator dot, an animated wavy stroke for the downloaded portion, and a pale remaining track; unknown totals and queued downloads use a travelling indeterminate wavy segment.
- NetMirror normally discovers a working NewTV server automatically. Settings also lets you override the base URL with an `https://` host, shows a warning about trusting third-party servers, provides an info guide explaining how to find and enter a usable address, rejects paths/queries/userinfo, and can reset to automatic discovery.
- The external-player action starts a foreground relay service and opens Android's app chooser with a local stream URL.
- Offline downloads save every selected source as a standalone MP4 in Reelweft's app library, organized on disk under the title and season: `<Title>/<file>.mp4` for movies and `<Title>/Season N/SxxEyy - <file>.mp4` for episodes. Series pages let you select multiple episodes or download a whole season at once; Reelweft prepares each episode with the selected quality and source preference, queues them together, skips ones already saved, and reports how many were added. The Downloads tab lists each title as a card with its poster, title, season/episode counts and any active download progress. Tapping a title opens its own view with every downloaded season in a separate card and that season's episodes listed underneath, each with Play, VLC, Export, Pause/Resume and Delete controls. Deleting the last item in a season removes that season card, and deleting a title's last item returns to the title list. Direct MP4 files use the Rust downloader and keep resume metadata. DASH and HLS sources are read through the loopback relay by a bundled FFmpeg executable: stream copy is tried first, with H.264/AAC transcode as the fallback. The persistent queue supports pause, resume, cancel and retry, runs with a foreground progress notification, and saves subtitle sidecars. Cancelling an active download or deleting one asks for confirmation and shows an Undo snackbar for a full 3 seconds before files are removed; the item stays hidden during the undo window and reappears if you undo. A paused DASH or HLS conversion starts again when resumed. Export copies a finished file into public `Movies/Reelweft` under the same title and season folders with MediaStore on Android 10+ or the system file picker on Android 8 and 9. VLC opens an offline file through a FileProvider `content://` URI with temporary read permission.
- Updates check the newest release for the channel selected in Settings (Stable or Dev) on GitHub Releases without HTTP caching. Downloads retry transient failures, and Reelweft verifies the APK size, SHA-256, version code, package ID and signing certificate before staging it with a fresh PackageInstaller session. Cached update packages are re-verified before every install, failed sessions are cleaned up, and pending sessions survive the app being restarted. Settings has a persistent Recheck for updates button, and Android asks for confirmation before installing.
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
- `android` runs unit tests, builds the debug APK and signed release APK, verifies signatures with `apksigner`, and checks that each ABI contains both native libraries. Pushes to `dev` publish `reelweft-dev.apk` and `update-dev.json` as a prerelease. Pushes to `stable` publish `reelweft.apk` and `update.json` as a versioned release when the tag is new; bump `android/version.properties` to cut a stable release.
- `emulator` installs the signed APK from either branch on an Android 15 emulator and runs `scripts/emulator-smoke.sh`.

Pull requests stop after the Android build. Signing keys live only in encrypted GitHub Actions secrets and are never exposed to pull requests.

Workflow definition: [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Branches, update channels and versioning

Download the latest APK from [GitHub Releases](https://github.com/pdev-labs/Reelweft/releases).

- `stable` is the default branch and holds stable releases. Bump `versionName` in `android/version.properties`, move the change to `stable`, and CI creates a `v<versionName>` release containing `reelweft.apk` and `update.json`. If that tag already exists, CI still builds and tests the branch but skips publishing.
- `dev` is the development branch. Every successful push publishes a `dev-<run>` prerelease containing `reelweft-dev.apk` and `update-dev.json`, with a version like `1.0.0-dev.42`.

The base version lives in [`android/version.properties`](android/version.properties) and is currently `1.2.8`. Bump it before pushing to `stable` to publish the next stable release.

Settings has a Stable/Dev channel switch. A stable build starts on Stable and a dev build starts on Dev; your choice is saved on the device. The app:

1. Compares its `versionCode` with the newest build on the selected channel.
2. Downloads the APK and verifies package name, size, SHA-256 and signing certificate against the manifest and the installed app.
3. Opens Android's package installer for confirmation.

`versionCode` comes from UTC time in minutes, with stable builds offset above dev builds from the same minute. Android does not allow installing an older build over a newer one. If a dev build is newer than the latest stable release, Reelweft waits for the next stable release instead of trying to downgrade. Both channels share the same application ID and signing key, so each installs over the other when the version is newer. Android does not allow normal apps to install updates silently.

## Licensing

Reelweft is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, version 3.

The engine in `rust/core` and portions of the Android port derive from MovieBox-Tui, dual-licensed MIT OR Apache-2.0. Those license texts are retained in [`licenses/`](licenses/), and [`NOTICE.md`](NOTICE.md) lists the main third-party components.

Release APKs bundle an executable built from FFmpeg 7.1 under GPL-3.0-or-later, configured with `--enable-gpl --enable-version3`, together with x264 under GPL-2.0-or-later and libxml2 2.13.5 under MIT. The source URLs and build options are recorded in [`scripts/build-ffmpeg-android.sh`](scripts/build-ffmpeg-android.sh). FFmpeg, x264 and libxml2 source is available from the upstream projects listed there and in [`NOTICE.md`](NOTICE.md).

## Disclaimer

Reelweft hosts and stores no media. It only resolves and plays streams provided by third parties. Users are responsible for complying with the laws and regulations that apply to them.

### Recommendations on Home

After you watch, save or add titles to playlists, Reelweft searches available providers for similar titles and shows them in **Recommended for you** rows on Home. Lists refresh from on-device history, watchlist and playlists, skip titles you already have, and stay hidden until there is enough activity.

### Player layout and controls

In portrait, the player sits below the system status bar at a 16:9 YouTube-style size with the title and source details underneath. For series, the running season's horizontal season and episode chips appear directly below the title, followed by recommendations. Half-screen controls use a compact YouTube-style overlay (back and picture-in-picture above, timestamps, play/pause, episode skip, speed and fullscreen, with a slim progress bar tucked against the bottom edge of the video). Fullscreen keeps the expanded controls and locks the orientation to landscape.

### Player gestures

In the half-screen player, double-tap the left or right side of the video to seek 10 seconds, drag down to minimize playback into the in-app mini-player, and drag up to enter fullscreen. The mini-player shows live video and plays an animated scale/slide entrance when formed and a scale/fade exit when removed; swipe it down to dismiss playback, or tap the video picture or title to expand back to the half-screen player. Settings → Player lets you pick **Video only** (a small floating YouTube-style video with play/pause and close overlays) or **Video with title** (video thumbnail plus title, episode and source). Playback speed opens a dropdown from 0.25× to 4× with a custom option accepting 0.05×–32×.

### Voice search

The Search bar has a Material You tonal circular microphone button with animated vertical wave bars instead of a submit arrow. It is a standalone focus target so TV remotes can reach it with the D-pad. Tapping it opens an in-app Material You listening dialog with large animated vertical waves, live partial speech text, retry and cancel controls; it talks to Android's `SpeechRecognizer` directly so the Google system microphone screen never opens. After permission is granted, a recognised query fills the search field and starts the search. Pressing Search on the keyboard still submits typed queries.
