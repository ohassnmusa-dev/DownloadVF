#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 <ANDROID_NDK_DIRECTORY>" >&2
  exit 2
fi

NDK_DIR="$1"
TOOLCHAIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib"
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_DIR="$PROJECT_DIR/app/src/main/jniLibs"

copy_runtime() {
  local abi="$1"
  local triple="$2"
  local source="$TOOLCHAIN/$triple/libc++_shared.so"
  local destination="$JNI_DIR/$abi/libc++_shared.so"
  if [[ ! -f "$source" ]]; then
    echo "Missing NDK C++ runtime: $source" >&2
    exit 1
  fi
  mkdir -p "$(dirname "$destination")"
  cp "$source" "$destination"
}

copy_runtime "arm64-v8a" "aarch64-linux-android"
rm -rf "$JNI_DIR/armeabi-v7a" "$JNI_DIR/x86" "$JNI_DIR/x86_64"
echo "Packaged libc++_shared.so for arm64-v8a only."
