#!/usr/bin/env bash
# Installs the signed APK over the previous test build, if there is one, and checks that it launches, stays open and doesn't crash.
set -euo pipefail
app=io.github.dapperdodger.ratatosk
launch() {
  adb logcat -c
  adb shell am start -W -n "$app/app.ratatosk.MainActivity"
  sleep 10
  # Android may restart an app that crashed, so a running app isn't enough.
  crashes=$(adb logcat -d -b crash)
  if grep -q "$app" <<< "$crashes"; then echo "$crashes"; echo "Ratatosk crashed after launch."; exit 1; fi
  screen=$(adb shell dumpsys activity activities)
  if ! grep -iE '(top|m)ResumedActivity' <<< "$screen" | grep -q "$app"; then echo "Ratatosk is not on screen 10 seconds after launch."; exit 1; fi
}
if [ -f previous/Ratatosk.apk ]; then
  adb install previous/Ratatosk.apk
  launch
fi
adb install -r dist/Ratatosk.apk
launch
