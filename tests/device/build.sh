#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
BT=$SDK/build-tools/35.0.0
JAR=$SDK/platforms/android-35/android.jar
BUILD=$ROOT/.build/qa
mkdir -p "$BUILD/classes" "$BUILD/dex"
javac --release 8 -cp "$JAR" -d "$BUILD/classes" "$ROOT/tests/device/WindowProbe.java"
"$BT/d8" --min-api 29 --lib "$JAR" --output "$BUILD/dex" "$BUILD/classes/com/aceinandroid/rakutenbigs/audiomonitor/qa/WindowProbe.class"
"$BT/aapt" package -f -M "$ROOT/tests/device/AndroidManifest.xml" -I "$JAR" -F "$BUILD/unsigned.apk"
(cd "$BUILD/dex" && "$BT/aapt" add "$BUILD/unsigned.apk" classes.dex)
"$BT/zipalign" -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android --out "$BUILD/qa.apk" "$BUILD/aligned.apk"
