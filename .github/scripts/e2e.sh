#!/usr/bin/env bash
# Runs SirajJourneyTest on the booted emulator and collects evidence in e2e-out/:
# screenshots, a screen recording, full logcat, the app's own log and its error lines.
# Fails if the tests fail, or if logcat shows a crash (FATAL EXCEPTION) or ANR in app.siraj.
set -u
APP=app.siraj
OUT=e2e-out
mkdir -p "$OUT"
rm -f "$OUT/.stop"

adb logcat -c
adb shell 'mkdir -p /sdcard/Download/siraj-e2e /sdcard/siraj-video'

# screenrecord stops at 180 s, so record back-to-back segments until the tests finish.
(
  i=0
  while [ ! -f "$OUT/.stop" ]; do
    i=$((i + 1))
    adb shell screenrecord --time-limit 170 --bit-rate 4000000 "/sdcard/siraj-video/part$(printf %02d "$i").mp4" || sleep 2
  done
) &
REC=$!

./gradlew connectedDebugAndroidTest --no-daemon
TESTS=$?

touch "$OUT/.stop"
adb shell pkill -INT screenrecord || true
sleep 4
wait "$REC" 2>/dev/null || true

adb logcat -d -v threadtime > "$OUT/logcat.txt"
UID_APP=$(adb shell pm list packages -U "$APP" | sed -n 's/.*uid:\([0-9]*\).*/\1/p' | head -n1 | tr -d '\r')
if [ -n "$UID_APP" ]; then
  adb logcat -d -v threadtime --uid="$UID_APP" > "$OUT/logcat-app.txt" || true
fi
# Error lines (level E) from the app's own process.
awk '$5 == "E"' "$OUT/logcat-app.txt" 2>/dev/null > "$OUT/app-errors.txt" || true

adb pull /sdcard/Download/siraj-e2e "$OUT/screenshots" || true
adb pull /sdcard/siraj-video "$OUT/video" || true

CRASH=0
if grep -A3 "FATAL EXCEPTION" "$OUT/logcat.txt" | grep -q "Process: $APP"; then
  echo "::error::app.siraj crashed (FATAL EXCEPTION) - see logcat.txt"
  grep -B2 -A40 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -n 120
  CRASH=1
fi
if grep -q "ANR in $APP" "$OUT/logcat.txt"; then
  echo "::error::app.siraj stopped responding (ANR) - see logcat.txt"
  grep -A20 "ANR in $APP" "$OUT/logcat.txt" | head -n 60
  CRASH=1
fi

{
  echo "## SIRAJ emulator journey"
  echo "- Tests: $([ "$TESTS" -eq 0 ] && echo passed || echo FAILED)"
  echo "- Crash or ANR in logcat: $([ "$CRASH" -eq 0 ] && echo none || echo YES)"
  echo "- Error lines from app.siraj: $(wc -l < "$OUT/app-errors.txt" 2>/dev/null || echo 0)"
  echo "- Screenshots: $(ls "$OUT/screenshots" 2>/dev/null | wc -l)"
} >> "${GITHUB_STEP_SUMMARY:-/dev/null}"

[ "$TESTS" -eq 0 ] && [ "$CRASH" -eq 0 ]
