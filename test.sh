#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
mkdir -p "$ROOT/.build/tests"
javac --release 8 -encoding UTF-8 -d "$ROOT/.build/tests" "$ROOT/app/src/com/aceinandroid/rakutenbigs/audiomonitor/AudioSnapshot.java" "$ROOT/app/src/com/aceinandroid/rakutenbigs/audiomonitor/DisplayOptions.java" "$ROOT/app/src/com/aceinandroid/rakutenbigs/audiomonitor/NotificationGate.java" "$ROOT/app/src/com/aceinandroid/rakutenbigs/audiomonitor/AudioPresentation.java" "$ROOT/tests/AudioSnapshotTest.java" "$ROOT/tests/DisplayTest.java"
java -cp "$ROOT/.build/tests" com.aceinandroid.rakutenbigs.audiomonitor.AudioSnapshotTest "$@"

java -cp "$ROOT/.build/tests" com.aceinandroid.rakutenbigs.audiomonitor.DisplayTest
