#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-runtime
collect() {
  adb logcat -d -t 3000 > qa-runtime/logcat.txt || true
  for file in reference-parity.csv reference-objects.csv timing.csv replay.csv start.png movement.png end.png route.csv route-attempts.csv route-summary.txt route-start.png route-end.png route-step-12.png route-step-24.png route-step-36.png route-step-48.png route-jump-0.png route-jump-1.png route-jump-2.png route-jump-3.png; do
    if ! adb exec-out run-as com.dpsmpx.lethalmetal cat "files/qa-session/$file" > "qa-runtime/$file"; then
      rm -f "qa-runtime/$file"
    fi
  done
}
on_exit() {
  collect
  python3 tools/map_diagnostics.py --output qa-runtime --trace qa-runtime/route.csv || true
}
trap on_exit EXIT
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
timeout 360 adb shell am instrument -w -r com.dpsmpx.lethalmetal.test/com.dpsmpx.lethalmetal.GraphicsInstrumentation | tee qa-runtime/instrumentation.txt
grep -q 'INSTRUMENTATION_CODE: -1' qa-runtime/instrumentation.txt
grep -q 'PASS: software Canvas' qa-runtime/instrumentation.txt

# Collect first, then render the trace. Keep the EXIT handler for failed instrumentation.
collect
test -s qa-runtime/reference-parity.csv
test -s qa-runtime/reference-objects.csv
test -s qa-runtime/route.csv
test -s qa-runtime/route-summary.txt
cat qa-runtime/route-summary.txt
cat qa-runtime/route-attempts.csv
python3 tools/map_diagnostics.py --output qa-runtime --trace qa-runtime/route.csv
trap - EXIT
