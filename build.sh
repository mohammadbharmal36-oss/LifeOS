#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
export PATH="${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/35.0.0:$PATH"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
compiler="${ECJ_JAR:?Set ECJ_JAR to the absolute path of ecj-3.33.0.jar}"
mkdir -p build
out=$(mktemp -d build/run.XXXXXX)
mkdir "$out/classes" "$out/dex"
java -jar "$compiler" -1.8 -classpath "$platform" -d "$out/classes" Main.java Cloud.java ReminderPlan.java Reminders.java
d8 --lib "$platform" --min-api 26 --output "$out/dex" "$out"/classes/com/lifeos/daily/*.class
aapt2 compile --dir res -o "$out/resources.zip"
aapt2 link -I "$platform" --manifest AndroidManifest.xml -A assets -o "$out/base.apk" "$out/resources.zip"
zip -j "$out/base.apk" "$out/dex/classes.dex"
zipalign 4 "$out/base.apk" "$out/aligned.apk"
if [ ! -f build/dev.jks ]; then
  keytool -genkeypair -keystore build/dev.jks -alias dev -keyalg RSA -validity 3650 -dname CN=LifeOSDev -storepass android -keypass android
fi
apksigner sign --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --ks build/dev.jks --ks-pass pass:android --out build/LifeOS-2.3.1.apk "$out/aligned.apk"
apksigner verify --verbose build/LifeOS-2.3.1.apk
