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

# Signing key. release.keystore + keystore.properties are private (git-ignored).
# Google Play only accepts updates signed with the same key, so back both files up.
if [ ! -f release.keystore ]; then
  echo "No release.keystore found - creating a new signing key."
  PW=$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)
  keytool -genkeypair -keystore release.keystore -storetype PKCS12 -alias notifvault \
    -keyalg RSA -keysize 2048 -validity 10000 -storepass "$PW" -keypass "$PW" \
    -dname "CN=Notif Vault, O=Zac, C=MA" >/dev/null 2>&1
  printf 'storePassword=%s\nkeyAlias=notifvault\n' "$PW" > keystore.properties
  chmod 600 release.keystore keystore.properties
  echo "Created release.keystore + keystore.properties. BACK THEM UP somewhere safe."
fi
[ -f keystore.properties ] || { echo "keystore.properties is missing (it holds the keystore password)."; exit 1; }
STORE_PASS=$(grep '^storePassword=' keystore.properties | cut -d= -f2-)
KEY_ALIAS=$(grep '^keyAlias=' keystore.properties | cut -d= -f2-)

"$BT/apksigner" sign --ks release.keystore --ks-key-alias "${KEY_ALIAS:-notifvault}" \
    --ks-pass "pass:$STORE_PASS" --key-pass "pass:$STORE_PASS" \
    --out NotifVault.apk build/apk/aligned.apk
"$BT/apksigner" verify --verbose NotifVault.apk | head -5
ls -la NotifVault.apk
