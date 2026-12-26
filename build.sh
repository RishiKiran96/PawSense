#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
TOOLS="${BUILD_TOOLS:-${SDK:+$SDK/build-tools/35.0.0}}"
PLATFORM="${ANDROID_JAR:-${SDK:+$SDK/platforms/android-35/android.jar}}"
TOOLS="${TOOLS:?Set ANDROID_SDK_ROOT or BUILD_TOOLS}"
PLATFORM="${PLATFORM:?Set ANDROID_SDK_ROOT or ANDROID_JAR}"
OUT="$PWD/out"; rm -rf "$OUT"; mkdir -p "$OUT"/{gen,classes,dex,pkg}
bash fetch.sh
unzip -p deps/litert.aar classes.jar > "$OUT/lite.jar"
unzip -p deps/litert-api.aar classes.jar > "$OUT/api.jar"
unzip -oq deps/litert.aar 'jni/arm64-v8a/*' 'jni/x86_64/*' -d "$OUT"
mv "$OUT/jni" "$OUT/pkg/lib"
"$TOOLS/aapt2" compile --dir res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$PLATFORM" --manifest AndroidManifest.xml -A assets -0 tflite --java "$OUT/gen" -o "$OUT/raw.apk" "$OUT/res.zip"
find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
if command -v javac >/dev/null; then javac --release 11 -cp "$PLATFORM:$OUT/lite.jar:$OUT/api.jar" -d "$OUT/classes" @"$OUT/sources.txt"
else java -jar "${ECJ_JAR:-$PWD/../glyph-studio/toolchain/ecj-3.42.0.jar}" -1.8 -proc:none -bootclasspath "$PLATFORM:$TOOLS/core-lambda-stubs.jar" -cp "$OUT/lite.jar:$OUT/api.jar" -d "$OUT/classes" @"$OUT/sources.txt"; fi
(cd "$OUT/classes"; zip -qr "$OUT/own.jar" .)
"$TOOLS/d8" --release --min-api 31 --lib "$PLATFORM" --output "$OUT/dex" "$OUT/own.jar" "$OUT/lite.jar" "$OUT/api.jar"
cp "$OUT/dex/"classes*.dex "$OUT/pkg/"
(cd "$OUT/pkg"; zip -qr "$OUT/raw.apk" classes*.dex lib)
"$TOOLS/zipalign" -f -p 4 "$OUT/raw.apk" "$OUT/aligned.apk"
KEY="${SIGNING_KEYSTORE:-$PWD/signing-local.p12}"
if [ ! -f "$KEY" ]; then
  [ -z "${SIGNING_KEYSTORE:-}" ] || { echo "Specified signing key is missing" >&2; exit 1; }
  umask 077; keytool -genkeypair -noprompt -storetype PKCS12 -keystore "$KEY" -storepass changeit -alias bonnielyser -keyalg RSA -keysize 3072 -validity 9125 -dname 'CN=PawSense personal build'
fi
"$TOOLS/apksigner" sign --v2-signing-enabled true --ks "$KEY" --ks-pass "pass:${SIGNING_PASSWORD:-changeit}" --ks-key-alias "${SIGNING_ALIAS:-bonnielyser}" --out "$OUT/PawSense.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" verify --verbose --print-certs "$OUT/PawSense.apk"
"$TOOLS/aapt" dump badging "$OUT/PawSense.apk" | head -20
"$TOOLS/zipalign" -c -p 4 "$OUT/PawSense.apk"
