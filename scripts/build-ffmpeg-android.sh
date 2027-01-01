#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 1 ]]; then
  echo "usage: $0 <output-dir>" >&2
  exit 2
fi

OUT_DIR="$1"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -z "$NDK" || ! -d "$NDK" ]]; then
  echo "ANDROID_NDK_HOME is not set or does not point to an NDK" >&2
  exit 1
fi

TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
if [[ ! -d "$TOOLCHAIN" ]]; then
  echo "LLVM toolchain not found at $TOOLCHAIN" >&2
  exit 1
fi

API="${ANDROID_API:-26}"
ROOT="$(pwd)"
CACHE_DIR="${FFMPEG_CACHE_DIR:-$ROOT/.ffmpeg-cache}"
BUILD_DIR="${FFMPEG_BUILD_DIR:-$ROOT/.ffmpeg-build}"
JOBS="${JOBS:-$(nproc)}"

FFMPEG_VERSION="7.1"
FFMPEG_TARBALL="ffmpeg-${FFMPEG_VERSION}.tar.xz"
FFMPEG_URL="https://ffmpeg.org/releases/${FFMPEG_TARBALL}"
LIBXML2_VERSION="2.13.5"
LIBXML2_TARBALL="libxml2-${LIBXML2_VERSION}.tar.xz"
LIBXML2_URL="https://download.gnome.org/sources/libxml2/2.13/${LIBXML2_TARBALL}"
X264_URL="https://code.videolan.org/videolan/x264.git"
X264_FALLBACK_URL="https://github.com/mirror/x264.git"

mkdir -p "$CACHE_DIR" "$BUILD_DIR" "$OUT_DIR"
OUT_DIR="$(cd "$OUT_DIR" && pwd)"

fetch() {
  local url="$1"
  local dest="$2"
  if [[ ! -s "$dest" ]]; then
    echo "Downloading $url"
    curl -fL --retry 4 --retry-delay 3 --connect-timeout 20 "$url" -o "$dest.tmp"
    mv "$dest.tmp" "$dest"
  fi
}

extract_once() {
  local archive="$1"
  local dest="$2"
  if [[ ! -d "$dest" ]]; then
    mkdir -p "$dest"
    tar -xf "$archive" --strip-components=1 -C "$dest"
  fi
}

fetch "$FFMPEG_URL" "$CACHE_DIR/$FFMPEG_TARBALL"
fetch "$LIBXML2_URL" "$CACHE_DIR/$LIBXML2_TARBALL"
extract_once "$CACHE_DIR/$FFMPEG_TARBALL" "$BUILD_DIR/ffmpeg-src"
extract_once "$CACHE_DIR/$LIBXML2_TARBALL" "$BUILD_DIR/libxml2-src"

if [[ ! -d "$BUILD_DIR/x264-src/.git" ]]; then
  rm -rf "$BUILD_DIR/x264-src"
  if ! git clone --depth 1 --branch stable "$X264_URL" "$BUILD_DIR/x264-src"; then
    rm -rf "$BUILD_DIR/x264-src"
    git clone --depth 1 --branch stable "$X264_FALLBACK_URL" "$BUILD_DIR/x264-src"
  fi
fi

build_abi() {
  local abi="$1"
  local ff_arch="$2"
  local cpu="$3"
  local host="$4"
  local clang="$5"
  local clangxx="$6"
  local extra_cflags="$7"
  local extra_configure="$8"

  local cc="$TOOLCHAIN/bin/${clang}${API}-clang"
  local cxx="$TOOLCHAIN/bin/${clangxx}${API}-clang++"
  if [[ ! -x "$cc" || ! -x "$cxx" ]]; then
    echo "Compiler missing for $abi: $cc" >&2
    exit 1
  fi

  local wrap="$BUILD_DIR/wrappers-$abi"
  rm -rf "$wrap"
  mkdir -p "$wrap"
  make_wrapper() {
    local name="$1"
    local target="$2"
    cat > "$wrap/$name" <<EOF
#!/bin/sh
exec "$target" "\$@"
EOF
    chmod +x "$wrap/$name"
  }
  make_wrapper "$host-gcc" "$cc"
  make_wrapper "$host-cc" "$cc"
  make_wrapper "$host-g++" "$cxx"
  make_wrapper "$host-c++" "$cxx"
  make_wrapper "$host-as" "$cc"
  make_wrapper "$host-ar" "$TOOLCHAIN/bin/llvm-ar"
  make_wrapper "$host-ranlib" "$TOOLCHAIN/bin/llvm-ranlib"
  make_wrapper "$host-nm" "$TOOLCHAIN/bin/llvm-nm"
  make_wrapper "$host-strip" "$TOOLCHAIN/bin/llvm-strip"
  make_wrapper "$host-ld" "$TOOLCHAIN/bin/ld.lld"
  make_wrapper "$host-strings" "/usr/bin/strings"
  make_wrapper "$host-pkg-config" "/usr/bin/pkg-config"

  local prefix="$BUILD_DIR/prefix-$abi"
  rm -rf "$prefix"
  mkdir -p "$prefix"
  local prefix_x264="$prefix/x264"
  local prefix_xml="$prefix/libxml2"
  local prefix_ff="$prefix/ffmpeg"

  echo "== Building x264 for $abi =="
  rm -rf "$BUILD_DIR/x264-$abi"
  cp -a "$BUILD_DIR/x264-src" "$BUILD_DIR/x264-$abi"
  (
    cd "$BUILD_DIR/x264-$abi"
    ./configure \
      --prefix="$prefix_x264" \
      --host="$host" \
      --cross-prefix="$wrap/$host-" \
      --enable-static \
      --enable-pic \
      --disable-cli \
      --disable-asm \
      --extra-cflags="-O2 -fPIC -fPIE" \
      --extra-ldflags="-pie -Wl,-z,max-page-size=16384"
    make -j"$JOBS"
    make install
  )

  echo "== Building libxml2 for $abi =="
  rm -rf "$BUILD_DIR/libxml2-$abi"
  cp -a "$BUILD_DIR/libxml2-src" "$BUILD_DIR/libxml2-$abi"
  (
    cd "$BUILD_DIR/libxml2-$abi"
    CC="$cc" \
    CXX="$cxx" \
    AR="$TOOLCHAIN/bin/llvm-ar" \
    RANLIB="$TOOLCHAIN/bin/llvm-ranlib" \
    NM="$TOOLCHAIN/bin/llvm-nm" \
    STRIP="$TOOLCHAIN/bin/llvm-strip" \
    CFLAGS="-O2 -fPIC -fPIE" \
    LDFLAGS="-pie -Wl,-z,max-page-size=16384" \
    ./configure \
      --host="$host" \
      --prefix="$prefix_xml" \
      --enable-static \
      --disable-shared \
      --without-python \
      --without-icu \
      --without-zlib \
      --without-lzma \
      --without-iconv \
      --without-http \
      --without-ftp
    make -j"$JOBS"
    make install
  )

  echo "== Building FFmpeg for $abi =="
  rm -rf "$BUILD_DIR/ffmpeg-$abi"
  cp -a "$BUILD_DIR/ffmpeg-src" "$BUILD_DIR/ffmpeg-$abi"
  (
    cd "$BUILD_DIR/ffmpeg-$abi"
    export PKG_CONFIG_PATH="$prefix_x264/lib/pkgconfig:$prefix_xml/lib/pkgconfig"
    export PKG_CONFIG_LIBDIR="$PKG_CONFIG_PATH"
    unset PKG_CONFIG_SYSROOT_DIR || true

    # shellcheck disable=SC2086
    if ! ./configure \
      --prefix="$prefix_ff" \
      --target-os=android \
      --arch="$ff_arch" \
      --cpu="$cpu" \
      --enable-cross-compile \
      --sysroot="$TOOLCHAIN/sysroot" \
      --cc="$cc" \
      --cxx="$cxx" \
      --ar="$TOOLCHAIN/bin/llvm-ar" \
      --ranlib="$TOOLCHAIN/bin/llvm-ranlib" \
      --nm="$TOOLCHAIN/bin/llvm-nm" \
      --strip="$TOOLCHAIN/bin/llvm-strip" \
      --disable-everything \
      --disable-doc \
      --disable-debug \
      --disable-symver \
      --disable-autodetect \
      --disable-ffplay \
      --disable-ffprobe \
      --enable-ffmpeg \
      --disable-shared \
      --enable-static \
      --enable-pic \
      --enable-gpl \
      --enable-version3 \
      --enable-libx264 \
      --enable-libxml2 \
      --pkg-config-flags="--static" \
      --enable-network \
      --enable-protocol=file,http,tcp,pipe,data,crypto \
      --enable-demuxer=dash,hls,mov,mpegts,matroska \
      --enable-muxer=mp4,mov \
      --enable-decoder=h264,hevc,mpeg4,mpeg2video,av1,vp8,vp9,aac,aac_latm,mp3,mp2,ac3,eac3,dca,truehd,opus,vorbis,flac,alac,pcm_s16le,pcm_s16be \
      --enable-encoder=libx264,aac \
      --enable-parser=h264,hevc,mpeg4video,av1,aac,aac_latm,ac3,dca,mpegaudio,flac,opus,vorbis,vp8,vp9 \
      --enable-filter=aresample,aformat,format,scale,null,anull,setpts,asetpts,buffer,buffersink,abuffer,abuffersink \
      --enable-bsfs \
      --extra-cflags="-O2 -fPIC -fPIE -I$prefix_xml/include $extra_cflags" \
      --extra-ldflags="-pie -Wl,-z,max-page-size=16384" \
      --extra-libs="-lm -ldl -llog" \
      $extra_configure; then
      echo "FFmpeg configure failed for $abi" >&2
      tail -120 ffbuild/config.log >&2 || true
      exit 1
    fi
    make -j"$JOBS" ffmpeg
    mkdir -p "$OUT_DIR/$abi"
    cp ffmpeg "$OUT_DIR/$abi/libffmpeg.so"
    "$TOOLCHAIN/bin/llvm-strip" --strip-all "$OUT_DIR/$abi/libffmpeg.so"
  )

  local elf_header
  elf_header="$("$TOOLCHAIN/bin/llvm-readelf" -h "$OUT_DIR/$abi/libffmpeg.so")"
  echo "$elf_header" | grep -E 'Class:|Type:|Machine:'
  if ! echo "$elf_header" | grep -q 'Type:.*DYN'; then
    echo "FFmpeg output for $abi is not a PIE executable" >&2
    exit 1
  fi

  rm -rf "$BUILD_DIR/x264-$abi" "$BUILD_DIR/libxml2-$abi" "$BUILD_DIR/ffmpeg-$abi" "$wrap" "$prefix"
}

build_abi "arm64-v8a" "aarch64" "armv8-a" "aarch64-linux-android" "aarch64-linux-android" "aarch64-linux-android" "" ""
build_abi "armeabi-v7a" "arm" "armv7-a" "armv7a-linux-androideabi" "armv7a-linux-androideabi" "armv7a-linux-androideabi" "-march=armv7-a -mfloat-abi=softfp -mfpu=neon" ""
build_abi "x86_64" "x86_64" "x86-64" "x86_64-linux-android" "x86_64-linux-android" "x86_64-linux-android" "" "--disable-x86asm"

echo "FFmpeg binaries written to $OUT_DIR"
