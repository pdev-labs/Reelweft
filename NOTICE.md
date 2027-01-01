# Notices

Reelweft is licensed under GPL-3.0-only (see `LICENSE`).

Portions of `rust/core` are derived from MovieBox-Tui
(https://github.com/mesamirh/MovieBox-Tui), Copyright the MovieBox-Tui
contributors, licensed under MIT OR Apache-2.0. Copies of those licenses are in
`licenses/LICENSE-MIT` and `licenses/LICENSE-APACHE`.

The Android UI, JNI bridge, update client and GPLv3 modifications are Copyright
the Reelweft contributors.

## Key third-party components

- AndroidX / Jetpack Compose / Media3 — Apache-2.0
- Kotlin and kotlinx.coroutines — Apache-2.0
- Coil — Apache-2.0
- Tokio, reqwest, serde and the Rust crates in `rust/Cargo.lock` — MIT / Apache-2.0 (see Cargo metadata)
- JNI crate — MIT / Apache-2.0
- Hickory DNS — MIT / Apache-2.0
- FFmpeg 7.1 (bundled executable) — GPL-3.0-or-later, built with `--enable-gpl --enable-version3` (https://ffmpeg.org/)
- x264 (bundled inside the FFmpeg executable) — GPL-2.0-or-later (https://code.videolan.org/videolan/x264)
- libxml2 2.13.5 (bundled inside the FFmpeg executable) — MIT (https://gitlab.gnome.org/GNOME/libxml2)

The FFmpeg, x264 and libxml2 sources used by the build are downloaded from the
upstream URLs recorded in `scripts/build-ffmpeg-android.sh`.

Full dependency license texts are distributed by their respective projects and
are available in the source repositories referenced by `Cargo.lock` and the
Gradle dependency graph.
