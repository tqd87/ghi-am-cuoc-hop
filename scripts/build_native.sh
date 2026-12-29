#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export PATH="$HOME/.cargo/bin:/opt/homebrew/opt/rustup/bin:$PATH"
NDK_HOME="${ANDROID_NDK_HOME:-/Users/tqd/Library/Android/sdk/ndk/28.2.13676358}"

if [[ ! -d "$NDK_HOME" ]]; then
  echo "ERROR: Android NDK not found at $NDK_HOME" >&2
  exit 1
fi

cd "$ROOT/rust/tinyasr-android"
ANDROID_NDK_HOME="$NDK_HOME" \
RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384" \
cargo ndk -t arm64-v8a --platform 26 -o "$ROOT/app/src/main/jniLibs" build --release

ls -lh "$ROOT/app/src/main/jniLibs/arm64-v8a/libtinyasr_android.so"
