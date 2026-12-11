#!/bin/sh
# Builds and signs the app: app-release-signed.apk (a phone) and app-release-bundle.aab (Play).
# Needs the keystore passwords: set -a; . ~/.instant-wallet-android/keystore.env; set +a
set -e
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
export ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
TOOLS="$ANDROID_HOME/build-tools/36.1.0"
: "${BUBBLEWRAP_KEYSTORE_PASSWORD:?load keystore.env first}" "${BUBBLEWRAP_KEY_PASSWORD:?load keystore.env first}"

./gradlew -q assembleRelease bundleRelease

"$TOOLS/zipalign" -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk app-release-unsigned-aligned.apk
"$TOOLS/apksigner" sign --ks upload.keystore --ks-key-alias upload \
  --ks-pass env:BUBBLEWRAP_KEYSTORE_PASSWORD --key-pass env:BUBBLEWRAP_KEY_PASSWORD \
  --out app-release-signed.apk app-release-unsigned-aligned.apk

cp app/build/outputs/bundle/release/app-release.aab app-release-bundle.aab
"$JAVA_HOME/bin/jarsigner" -keystore upload.keystore -storepass:env BUBBLEWRAP_KEYSTORE_PASSWORD \
  -keypass:env BUBBLEWRAP_KEY_PASSWORD app-release-bundle.aab upload >/dev/null
echo "built: app-release-signed.apk, app-release-bundle.aab"
