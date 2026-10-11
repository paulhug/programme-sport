#!/usr/bin/env bash
# Exécuté par android-emulator-runner une fois l'émulateur démarré (boot_completed).
set -uo pipefail
OUT=build/reports/grokbot-pilot; mkdir -p "$OUT"
{ adb devices -l; adb shell getprop ro.build.version.release; adb shell getprop ro.product.model; adb shell uptime; } > "$OUT/emulator-proof.txt" 2>&1
adb exec-out screencap -p > "$OUT/boot.png"
start=$(date +%s)
./gradlew --no-daemon :grokbot-pilot:connectedDebugAndroidTest; rc=$?
echo "instrumented_seconds=$(( $(date +%s) - start )) rc=$rc" >> "$OUT/timings.txt"
start=$(date +%s)
bash tools/grokbot-pilot/host_scenarios.sh grokbot-pilot/build/outputs/apk/debug/grokbot-pilot-debug.apk "$OUT"; hrc=$?
echo "host_seconds=$(( $(date +%s) - start ))" >> "$OUT/timings.txt"
adb logcat -d > "$OUT/logcat.txt" 2>&1
grep -q "fail=0" "$OUT/host-scenarios.txt" || hrc=1
exit $(( rc || hrc ))
