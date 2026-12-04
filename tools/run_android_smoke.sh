#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-runtime
trap 'adb logcat -d -t 3000 > qa-runtime/logcat.txt || true' EXIT
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
timeout 180 adb shell am instrument -w -r com.dpsmpx.lethalmetal.test/com.dpsmpx.lethalmetal.GraphicsInstrumentation | tee qa-runtime/instrumentation.txt
grep -q 'INSTRUMENTATION_CODE: -1' qa-runtime/instrumentation.txt
grep -q 'PASS: software Canvas' qa-runtime/instrumentation.txt
