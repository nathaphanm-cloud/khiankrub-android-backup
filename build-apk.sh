#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export JAVA_HOME="${JAVA_HOME:-$HOME/toolchains/jdk-17}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/toolchains/android-sdk}"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/27.3.13750724}"
export PATH="$HOME/.cargo/bin:$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"

echo "[1/5] Running Rust unit tests..."
cargo test --manifest-path "$ROOT_DIR/engine/Cargo.toml" -p khiankrub-ffi
cargo test --manifest-path "$ROOT_DIR/engine/Cargo.toml" -p wordcraft-fonts fontdb::tests

echo "[2/5] Building host library and regenerating UniFFI Kotlin bindings..."
cargo build --manifest-path "$ROOT_DIR/engine/Cargo.toml" --release -p khiankrub-ffi --lib
cargo run --manifest-path "$ROOT_DIR/engine/Cargo.toml" -p khiankrub-ffi --features cli --bin uniffi-bindgen -- generate \
  --library "$ROOT_DIR/engine/target/release/libkhiankrub_ffi.so" \
  --language kotlin \
  --out-dir "$ROOT_DIR/android/app/src/main/kotlin"

echo "[3/5] Cross-compiling native Android libraries (API 30 / Android 11+)..."
(
  cd "$ROOT_DIR/engine"
  cargo ndk \
    -t arm64-v8a \
    -t armeabi-v7a \
    -t x86_64 \
    -P 30 \
    -o "$ROOT_DIR/android/app/src/main/jniLibs" \
    build --release -p khiankrub-ffi --lib
)

echo "[4/5] Building Android Release & Debug APKs..."
(
  cd "$ROOT_DIR/android"
  ./gradlew assembleRelease assembleDebug --console=plain
)

echo "[5/5] Packaging APKs into dist/ and verifying APK signatures..."
mkdir -p "$ROOT_DIR/dist"
stage_apk() {
  cp -f "$1" "${2}.tmp"
  sync "${2}.tmp"
  mv -f "${2}.tmp" "$2"
}
stage_apk "$ROOT_DIR/android/app/build/outputs/apk/release/app-arm64-v8a-release.apk" \
  "$ROOT_DIR/dist/KhianKrub-0.21.1-v16-arm64-v8a.apk"
stage_apk "$ROOT_DIR/android/app/build/outputs/apk/release/app-universal-release.apk" \
  "$ROOT_DIR/dist/KhianKrub-0.21.1-android11-universal.apk"
stage_apk "$ROOT_DIR/android/app/build/outputs/apk/release/app-arm64-v8a-release.apk" \
  "$ROOT_DIR/dist/KhianKrub-0.21.1-android11-arm64-v8a.apk"
stage_apk "$ROOT_DIR/android/app/build/outputs/apk/release/app-armeabi-v7a-release.apk" \
  "$ROOT_DIR/dist/KhianKrub-0.21.1-android11-armeabi-v7a.apk"
stage_apk "$ROOT_DIR/android/app/build/outputs/apk/release/app-x86_64-release.apk" \
  "$ROOT_DIR/dist/KhianKrub-0.21.1-android11-x86_64.apk"

(
  cd "$ROOT_DIR/dist"
  sha256sum KhianKrub-0.21.1-*.apk > SHA256SUMS.txt
)

APKSIGNER="$ANDROID_HOME/build-tools/35.0.0/apksigner"
if [ -x "$APKSIGNER" ]; then
  for apk in "$ROOT_DIR/dist"/KhianKrub-0.21.1-android11-*.apk; do
    echo "Verifying $apk ..."
    "$APKSIGNER" verify --verbose "$apk" | grep -E "Verifies|Verified using v2 scheme"
  done
fi

ls -lh "$ROOT_DIR/dist"/
