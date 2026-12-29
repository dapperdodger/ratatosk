#!/usr/bin/env bash
# Installs the signed APK over the previous test build, if there is one, and checks that it launches and keeps running.
set -euo pipefail
app=io.github.dapperdodger.ratatosk
launch() {
  adb logcat -c
  adb shell am start -W -n "$app/app.ratatosk.MainActivity"
  sleep 10
  if ! adb shell pidof "$app"; then adb logcat -d -b crash; echo "Ratatosk is not running 10 seconds after launch."; exit 1; fi
}
if [ -f previous/Ratatosk.apk ]; then
  adb install previous/Ratatosk.apk
  launch
fi
adb install -r dist/Ratatosk.apk
launch
