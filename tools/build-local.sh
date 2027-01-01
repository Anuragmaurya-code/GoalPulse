#!/usr/bin/env bash
# Offline counterpart of the Android Studio build. Requires JDK 17, Android SDK 35 and zip.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK directory}"
bt="$sdk/build-tools/35.0.0"
android="$sdk/platforms/android-35/android.jar"
main=app/src/main
out="$PWD/app/build/standalone"
mkdir -p "$out"
work=$(mktemp -d "$out/work.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
mkdir "$work"/{java,classes,dex}
sed 's/<manifest /<manifest package="dev.goalpulse" /' "$main/AndroidManifest.xml" > "$work/AndroidManifest.xml"
"$bt/aapt2" compile --dir "$main/res" -o "$work/resources.zip"
"$bt/aapt2" link -I "$android" --min-sdk-version 26 --target-sdk-version 35 \
    --version-code 19 --version-name 2.10.0 --manifest "$work/AndroidManifest.xml" \
    --java "$work/java" -o "$work/app.apk" "$work/resources.zip"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$bt/core-lambda-stubs.jar:$android" -d "$work/classes" \
    "$main"/java/dev/goalpulse/*.java "$work"/java/dev/goalpulse/R.java
jar cf "$work/classes.jar" -C "$work/classes" .
"$bt/d8" --release --min-api 26 --lib "$android" --output "$work/dex" "$work/classes.jar"
(cd "$work/dex" && zip -q -0 "$work/app.apk" classes*.dex)
"$bt/zipalign" -f 4 "$work/app.apk" "$out/GoalPulse-unsigned.apk"
echo "Built $out/GoalPulse-unsigned.apk"
