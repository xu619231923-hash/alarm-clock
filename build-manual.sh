#!/usr/bin/env bash
# 可选：不用 Gradle、直接用 SDK 工具链打包（aapt2 + javac + d8 + apksigner）。
# 正常开发请用 Android Studio 或 ./gradlew assembleDebug，这个脚本只是备用。
#
# 用法:
#   ANDROID_SDK_ROOT=~/Android/Sdk JAVA_HOME=/path/to/jdk17 \
#     ./build-manual.sh [输出APK路径]
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
OUT_APK="${1:-$PROJ/alarm-debug.apk}"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$PATH"
KEYSTORE="${KEYSTORE:-$HOME/.android/debug.keystore}"
MIN_SDK=26
TARGET_SDK=34
VERSION_CODE=1
VERSION_NAME=1.0

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK/res" "$WORK/gen" "$WORK/classes" "$WORK/dex"

"$BT/aapt2" compile --dir "$PROJ/app/src/main/res" -o "$WORK/res/res.zip"

# --min-sdk-version / --target-sdk-version 必须显式传，漏传会导致
# APK 无 uses-sdk、系统加 implied permission，覆盖安装报错。
"$BT/aapt2" link \
  -o "$WORK/unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$PROJ/app/src/main/AndroidManifest.xml" \
  --min-sdk-version "$MIN_SDK" \
  --target-sdk-version "$TARGET_SDK" \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  --java "$WORK/gen" \
  "$WORK/res/res.zip"

find "$PROJ/app/src/main/java" "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
"$JAVAC" -source 17 -target 17 -encoding UTF-8 \
  -classpath "$ANDROID_JAR" -d "$WORK/classes" @"$WORK/sources.txt"

"$BT/d8" --lib "$ANDROID_JAR" --min-api "$MIN_SDK" \
  --output "$WORK/dex" $(find "$WORK/classes" -name '*.class')

cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
(cd "$WORK/dex" && zip -q "$WORK/with-dex.apk" classes.dex)
"$BT/zipalign" -f 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"

mkdir -p "$(dirname "$OUT_APK")"
"$BT/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass pass:android \
  --ks-key-alias androiddebugkey --key-pass pass:android \
  --out "$OUT_APK" "$WORK/aligned.apk"

"$BT/apksigner" verify --verbose "$OUT_APK" | head -5
"$BT/aapt" dump badging "$OUT_APK" | grep -E "^(package|sdkVersion|targetSdkVersion|uses-permission|application-label:)"
echo "OK: $OUT_APK"
