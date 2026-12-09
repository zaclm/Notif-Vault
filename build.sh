#!/bin/bash
# Builds Notif Vault without Gradle: aapt -> javac -> dx -> zipalign -> apksigner
set -e
cd "$(dirname "$0")"
SDK=/usr/lib/android-sdk
BT=$SDK/build-tools/debian
JAR=$SDK/platforms/android-23/android.jar

rm -rf build && mkdir -p build/gen build/classes build/apk

"$BT/aapt" package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$JAR" \
    -F build/apk/unaligned.apk

javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 \
    -bootclasspath "$JAR" -d build/classes \
    $(find build/gen src -name '*.java')

"$BT/dx" --dex --min-sdk-version=23 --output=build/apk/classes.dex build/classes

(cd build/apk && "$BT/aapt" add unaligned.apk classes.dex >/dev/null)

"$BT/zipalign" -f 4 build/apk/unaligned.apk build/apk/aligned.apk

if [ ! -f release.keystore ]; then
  keytool -genkeypair -keystore release.keystore -alias notifvault -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass notifvault -keypass notifvault \
    -dname "CN=Notif Vault, O=Zac, C=MA" >/dev/null 2>&1
fi

"$BT/apksigner" sign --ks release.keystore --ks-pass pass:notifvault --key-pass pass:notifvault \
    --out NotifVault.apk build/apk/aligned.apk
"$BT/apksigner" verify --verbose NotifVault.apk | head -5
ls -la NotifVault.apk
