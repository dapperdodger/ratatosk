#!/usr/bin/env bash
# Refuses an APK that isn't signed with Ratatosk's own key, or that is over 10 MB.
# With any other key, nobody could update without uninstalling and losing their library.
set -euo pipefail
apk=$1
expected=94c12c375f9a97b0236a7b1de5a2251d054948e252919b491c67081b9cdf8869
apksigner=${APKSIGNER:-$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)/apksigner}
certs=$("$apksigner" verify --print-certs "$apk" | tr -d '\r')
# The start of the line depends on the version of apksigner: "Signer #1 certificate" or "V2 Signer: certificate".
actual=$(sed -n 's/^.*Signer.* certificate SHA-256 digest: //p' <<< "$certs" | sort -u)
[ -n "$actual" ] || { echo "::error::Couldn't read the signature from apksigner:"; echo "$certs"; exit 1; }
[ "$actual" = "$expected" ] || { echo "::error::The APK is signed with the wrong key: $actual"; exit 1; }
size=$(wc -c < "$apk")
echo "Signed with Ratatosk's key. APK size: $size bytes"
[ "$size" -lt 10000000 ] || { echo "::error::The APK is over 10 MB."; exit 1; }
