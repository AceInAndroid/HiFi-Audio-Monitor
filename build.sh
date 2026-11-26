#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
BT=$SDK/build-tools/35.0.0
ANDROID_JAR=$SDK/platforms/android-35/android.jar
KEYSTORE=${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}
BUILD=$ROOT/.build
DIST=$ROOT/dist
mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/generated" "$DIST"
"$BT/aapt" package -f -m -M "$ROOT/app/AndroidManifest.xml" -S "$ROOT/app/res" -I "$ANDROID_JAR" -J "$BUILD/generated" -F "$BUILD/unsigned.apk"
find "$BUILD/classes" -name '*.class' -delete
javac --release 8 -encoding UTF-8 -cp "$ANDROID_JAR" -d "$BUILD/classes" "$ROOT"/app/src/com/aceinandroid/rakutenbigs/audiomonitor/*.java "$BUILD/generated/com/aceinandroid/rakutenbigs/audiomonitor/R.java"
find "$BUILD/classes" -name '*.class' > "$BUILD/classes.list"
"$BT/d8" --min-api 29 --lib "$ANDROID_JAR" --output "$BUILD/dex" @"$BUILD/classes.list"
(cd "$BUILD/dex" && "$BT/aapt" add "$BUILD/unsigned.apk" classes.dex)
"$BT/zipalign" -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --out "$DIST/3917jr-audio-monitor.apk" "$BUILD/aligned.apk"
"$BT/apksigner" verify "$DIST/3917jr-audio-monitor.apk"
printf 'APK: %s\n' "$DIST/3917jr-audio-monitor.apk"
