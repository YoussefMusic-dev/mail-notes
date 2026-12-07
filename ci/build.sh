#!/bin/bash
# Build the signed release APK and reject it if the signing key or the permission set is not what
# the app documents. Runs on the CI runner; secrets arrive as environment variables.
set -euo pipefail

: "${OM_KEYSTORE_BASE64:?missing OM_KEYSTORE_BASE64}"
: "${OM_KEYSTORE_PASSWORD:?missing OM_KEYSTORE_PASSWORD}"
: "${OM_KEY_ALIAS:?missing OM_KEY_ALIAS}"
: "${OM_KEY_PASSWORD:?missing OM_KEY_PASSWORD}"
: "${OM_CERT_SHA256:?missing OM_CERT_SHA256}"

printf '%s' "$OM_KEYSTORE_BASE64" | base64 -d > "$RUNNER_TEMP/om-release.jks"
test -s "$RUNNER_TEMP/om-release.jks"

cat > keystore.properties <<EOF
storeFile=$RUNNER_TEMP/om-release.jks
storePassword=$OM_KEYSTORE_PASSWORD
keyAlias=$OM_KEY_ALIAS
keyPassword=$OM_KEY_PASSWORD
EOF

./gradlew --no-daemon --console=plain --stacktrace assembleRelease

APK=app/build/outputs/apk/release/app-release.apk
AAPT2="$ANDROID_HOME/build-tools/35.0.0/aapt2"
"$AAPT2" dump permissions "$APK"
GOT=$("$AAPT2" dump permissions "$APK" | sed -n "s/^uses-permission: name='\([^']*\)'.*/\1/p" | sort)

for need in android.permission.CAMERA android.permission.POST_NOTIFICATIONS \
            android.permission.USE_BIOMETRIC android.permission.WRITE_EXTERNAL_STORAGE; do
  echo "$GOT" | grep -qx "$need" || { echo "missing permission $need - build rejected"; exit 1; }
done
ALLOW="android.permission.CAMERA
android.permission.POST_NOTIFICATIONS
android.permission.USE_BIOMETRIC
android.permission.WRITE_EXTERNAL_STORAGE
android.permission.WAKE_LOCK
android.permission.RECEIVE_BOOT_COMPLETED
android.permission.ACCESS_NETWORK_STATE
android.permission.FOREGROUND_SERVICE
android.permission.FOREGROUND_SERVICE_DATA_SYNC
android.permission.USE_FINGERPRINT
com.registry.mail.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
for p in $GOT; do
  echo "$ALLOW" | grep -qx "$p" || { echo "unexpected permission $p - build rejected"; exit 1; }
done

OUT=$("$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs "$APK")
echo "$OUT"
echo "$OUT" | grep -qi "$OM_CERT_SHA256" || { echo "APK is not signed with the stable key - build rejected"; exit 1; }

V=$("$AAPT2" dump badging "$APK" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p" | head -1)
cp "$APK" "outlook-mail-$V.apk"
echo "version=$V" > version.txt
ls -l "outlook-mail-$V.apk"
