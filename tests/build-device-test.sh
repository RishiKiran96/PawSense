#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
TOOLS="${BUILD_TOOLS:-${SDK:+$SDK/build-tools/35.0.0}}"
PLATFORM="${ANDROID_JAR:-${SDK:+$SDK/platforms/android-35/android.jar}}"
TOOLS="${TOOLS:-$PWD/../glyph-studio/toolchain/android-15}"
PLATFORM="${PLATFORM:-$PWD/../glyph-studio/toolchain/android-35/android.jar}"
OUT="$PWD/outtests"; mkdir -p "$OUT"/{test-assets,test-classes,test-dex}
if [ ! -f "$OUT/fixture.mp4" ]; then
ffmpeg -hide_banner -loglevel error -y -f lavfi -i 'testsrc2=size=240x320:rate=15' -f lavfi -i 'sine=frequency=530:sample_rate=48000' -t 4 -c:v libx264 -pix_fmt yuv420p -c:a aac -movflags +faststart "$OUT/fixture.mp4"
fi
cp "$OUT/fixture.mp4" "$OUT/test-assets/"
cat > "$OUT/TestManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.bonnielyser.test"><uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35"/><application android:label="PawSense Tests"/><instrumentation android:name="io.bonnielyser.DeviceTest" android:targetPackage="io.bonnielyser"/></manifest>
XML
"$TOOLS/aapt2" link -I "$PLATFORM" --manifest "$OUT/TestManifest.xml" -A "$OUT/test-assets" -o "$OUT/testraw.apk"
if command -v javac >/dev/null; then
 javac --release 11 -cp "$PLATFORM:$PWD/out/classes" -d "$OUT/test-classes" tests/DeviceTest.java
else
 java -jar "${ECJ_JAR:-$PWD/../glyph-studio/toolchain/ecj-3.42.0.jar}" -1.8 -proc:none -bootclasspath "$PLATFORM:$TOOLS/core-lambda-stubs.jar" -cp "$PWD/out/classes" -d "$OUT/test-classes" tests/DeviceTest.java
fi
(cd "$OUT/test-classes"; zip -qr "$OUT/test.jar" .)
"$TOOLS/d8" --min-api 31 --lib "$PLATFORM" --classpath "$PWD/out/own.jar" --output "$OUT/test-dex" "$OUT/test.jar"
(cd "$OUT/test-dex"; zip -q "$OUT/testraw.apk" classes.dex)
"$TOOLS/zipalign" -f 4 "$OUT/testraw.apk" "$OUT/testaligned.apk"
"$TOOLS/apksigner" sign --ks "${SIGNING_KEYSTORE:-$PWD/signing-local.p12}" --ks-pass "pass:${SIGNING_PASSWORD:-changeit}" --ks-key-alias "${SIGNING_ALIAS:-bonnielyser}" --out "$OUT/PawSense-test.apk" "$OUT/testaligned.apk"
