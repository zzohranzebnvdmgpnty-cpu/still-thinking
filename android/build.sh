#!/bin/bash
# Builds android/ZOS-Home.apk. On Ubuntu:
#   sudo apt install aapt apksigner zipalign android-sdk-platform-23 dalvik-exchange default-jdk
# The signing key is made on first build and is not in git. Keep it: updates must be signed with the same key.
set -euo pipefail
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
KEY=${ZOS_KEY:-zos.keystore}
B=$(mktemp -d); trap 'rm -rf "$B"' EXIT
mkdir -p "$B/assets" "$B/classes"
cp ../index.html "$B/assets/"
javac -nowarn --release 8 -Xlint:-options -cp "$JAR" -d "$B/classes" src/app/zos/home/*.java
$(command -v dx || command -v dalvik-exchange) --dex --min-sdk-version=24 --output="$B/classes.dex" "$B/classes"
aapt package -f -M AndroidManifest.xml -S res -A "$B/assets" -I "$JAR" -0 arsc -F "$B/a.apk"
(cd "$B" && aapt add a.apk classes.dex >/dev/null)
zipalign -f 4 "$B/a.apk" "$B/b.apk"
[ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass zoshome -alias zos -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=ZOS Home" 2>/dev/null
apksigner sign --ks "$KEY" --ks-pass pass:zoshome --out ZOS-Home.apk "$B/b.apk"
rm -f ZOS-Home.apk.idsig
apksigner verify --verbose ZOS-Home.apk
