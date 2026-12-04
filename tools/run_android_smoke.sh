#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-runtime
collect() {
  adb logcat -d -t 3000 > qa-runtime/logcat.txt || true
  for file in reference-parity.csv reference-objects.csv reference-ai.csv reference-frames.csv reference-menus.csv modern-gameplay.txt memory-pressure.csv audio-focus.txt process-restart.txt parity-port-0.png parity-reference-0.png parity-port-45.png parity-reference-45.png parity-port-90.png parity-reference-90.png timing.csv frame-timing.csv; do
    if ! adb exec-out run-as com.dpsmpx.lethalmetal cat "files/qa-session/$file" > "qa-runtime/$file"; then
      rm -f "qa-runtime/$file"
    fi
  done
  # Include paired images at any failed frame, not only selected samples.
  while IFS= read -r file; do
    case "$file" in
      parity-port-*.png|parity-reference-*.png|menu-port-*.png|menu-reference-*.png)
        adb exec-out run-as com.dpsmpx.lethalmetal cat "files/qa-session/$file" > "qa-runtime/$file" || rm -f "qa-runtime/$file";;
    esac
  done < <(adb shell run-as com.dpsmpx.lethalmetal ls files/qa-session 2>/dev/null | tr -d '\r' || true)
}
on_exit() {
  collect
  python3 tools/map_diagnostics.py --output qa-runtime || true
}
trap on_exit EXIT
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
timeout 360 adb shell am instrument -w -r com.dpsmpx.lethalmetal.test/com.dpsmpx.lethalmetal.GraphicsInstrumentation | tee qa-runtime/instrumentation.txt
grep -q 'INSTRUMENTATION_CODE: -1' qa-runtime/instrumentation.txt
grep -q 'PASS: software Canvas' qa-runtime/instrumentation.txt

# Use dedicated test-only modes on the disposable CI installation. Never clear data.
timeout 45 adb shell am instrument -w -r -e qa_mode restart-seed com.dpsmpx.lethalmetal.test/com.dpsmpx.lethalmetal.GraphicsInstrumentation | tee qa-runtime/restart-seed.log
grep -q 'INSTRUMENTATION_CODE: -1' qa-runtime/restart-seed.log
grep -q 'PASS: restart-seed' qa-runtime/restart-seed.log
adb shell am force-stop com.dpsmpx.lethalmetal
timeout 45 adb shell am instrument -w -r -e qa_mode restart-verify com.dpsmpx.lethalmetal.test/com.dpsmpx.lethalmetal.GraphicsInstrumentation | tee qa-runtime/restart-verify.log
grep -q 'INSTRUMENTATION_CODE: -1' qa-runtime/restart-verify.log
grep -q 'PASS: restart-verify' qa-runtime/restart-verify.log

# Collect first, then render the trace. Keep the EXIT handler for failed instrumentation.
collect
test -s qa-runtime/reference-parity.csv
test -s qa-runtime/reference-objects.csv
test -s qa-runtime/reference-ai.csv
test -s qa-runtime/reference-frames.csv
test -s qa-runtime/reference-menus.csv
test -s qa-runtime/memory-pressure.csv
cat qa-runtime/memory-pressure.csv
test -s qa-runtime/audio-focus.txt
cat qa-runtime/audio-focus.txt
test -s qa-runtime/process-restart.txt
cat qa-runtime/process-restart.txt
grep -qx 'result=pass' qa-runtime/process-restart.txt
test -s qa-runtime/modern-gameplay.txt
cat qa-runtime/modern-gameplay.txt
grep -qx 'result=pass' qa-runtime/modern-gameplay.txt
test -s qa-runtime/timing.csv
cat qa-runtime/timing.csv
test -s qa-runtime/frame-timing.csv
cat qa-runtime/frame-timing.csv
python3 tools/map_diagnostics.py --output qa-runtime
trap - EXIT
