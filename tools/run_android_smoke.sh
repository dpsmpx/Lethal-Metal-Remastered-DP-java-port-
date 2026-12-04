#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-runtime
collect() {
  adb logcat -d -t 3000 > qa-runtime/logcat.txt || true
  for file in reference-parity.csv reference-objects.csv reference-ai.csv reference-frames.csv reference-menus.csv deterministic-route.csv deterministic-attempts.csv deterministic-summary.txt deterministic-end.png continuation-attempts.csv continuation-route.csv continuation-summary.txt continuation-end.png combat-attempts.csv combat-route.csv combat-summary.txt reference-full-route.csv weapon-route-probes.csv milestone-route.csv milestone-summary.txt milestone-end.png keypad-route.csv keypad-summary.txt keypad-end.png memory-pressure.csv audio-focus.txt process-restart.txt parity-port-0.png parity-reference-0.png parity-port-45.png parity-reference-45.png parity-port-90.png parity-reference-90.png timing.csv replay.csv start.png movement.png end.png route.csv route-attempts.csv route-summary.txt route-start.png route-end.png route-step-12.png route-step-24.png route-step-36.png route-step-48.png route-jump-0.png route-jump-1.png route-jump-2.png route-jump-3.png; do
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
  python3 tools/map_diagnostics.py --output qa-runtime --trace qa-runtime/route.csv || true
  if [[ -s qa-runtime/continuation-route.csv && -s qa-runtime/keypad-route.csv ]]; then
    python3 tools/route_compare.py --expected qa-runtime/continuation-route.csv --actual qa-runtime/keypad-route.csv --output qa-runtime/keypad-comparison.json || true
  fi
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
test -s qa-runtime/deterministic-route.csv
test -s qa-runtime/deterministic-attempts.csv
test -s qa-runtime/deterministic-summary.txt
cat qa-runtime/deterministic-summary.txt
test -s qa-runtime/continuation-attempts.csv
test -s qa-runtime/continuation-route.csv
test -s qa-runtime/continuation-summary.txt
cat qa-runtime/continuation-summary.txt
test -s qa-runtime/combat-attempts.csv
test -s qa-runtime/combat-route.csv
test -s qa-runtime/combat-summary.txt
cat qa-runtime/combat-summary.txt
test -s qa-runtime/reference-full-route.csv
test -s qa-runtime/weapon-route-probes.csv
cat qa-runtime/weapon-route-probes.csv
test -s qa-runtime/milestone-route.csv
test -s qa-runtime/milestone-summary.txt
test -s qa-runtime/milestone-end.png
cat qa-runtime/milestone-summary.txt
test -s qa-runtime/keypad-route.csv
test -s qa-runtime/keypad-summary.txt
cat qa-runtime/keypad-summary.txt
python3 tools/route_compare.py --expected qa-runtime/continuation-route.csv --actual qa-runtime/keypad-route.csv --output qa-runtime/keypad-comparison.json
test -s qa-runtime/route.csv
test -s qa-runtime/route-summary.txt
cat qa-runtime/route-summary.txt
cat qa-runtime/route-attempts.csv
python3 tools/map_diagnostics.py --output qa-runtime --trace qa-runtime/route.csv
trap - EXIT
