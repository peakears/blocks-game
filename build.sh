#!/usr/bin/env bash
# Builds build/Blocks.apk on Ubuntu 24.04 / Debian-based systems, no Android Studio needed.
# Deps: sudo apt install default-jdk aapt apksigner zipalign dalvik-exchange android-framework-res libandroid-23-java
# Set KEYSTORE=/path/to/key.jks to sign with an existing key (alias "key", password via KEYSTORE_PASS, default "android").
set -euo pipefail
cd "$(dirname "$0")"
KEYSTORE="${KEYSTORE:-$PWD/debug.jks}"
export KEYSTORE_PASS="${KEYSTORE_PASS:-android}"
rm -rf build && mkdir -p build/classes build/gen
FW=/usr/share/android-framework-res/framework-res.apk
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$FW"
javac --release 8 -cp /usr/share/java/com.android.android-23.jar -d build/classes src/com/blocks/game/*.java build/gen/com/blocks/game/R.java
dalvik-exchange --dex --min-sdk-version=24 --output="$PWD/build/classes.dex" "$PWD/build/classes"
aapt package -f -0 arsc -0 wav -M AndroidManifest.xml -S res -I /usr/share/android-framework-res/framework-res.apk -F build/unaligned.apk
(cd build && aapt add unaligned.apk classes.dex)
zipalign -f -p 4 build/unaligned.apk build/aligned.apk
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Blocks
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --out build/Blocks.apk build/aligned.apk
echo "Built build/Blocks.apk"
