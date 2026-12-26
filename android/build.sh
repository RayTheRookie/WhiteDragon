#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_TOOLS_DIR:=$PWD/toolchain/android-15}"
: "${ANDROID_JAR:=$PWD/toolchain/android-35/android.jar}"
: "${ECJ_JAR:=$PWD/toolchain/ecj.jar}"
tools="$ANDROID_TOOLS_DIR"
mode=${1:-release}
manifest=app/src/main/AndroidManifest.xml
out="$PWD/build/$mode"
case "$mode" in
  preview|unsigned|release) ;;
  *) echo "Use bash build.sh [preview|unsigned|release]" >&2; exit 1 ;;
esac
flags=()
rm -rf "$out"/{generated,classes,dex}
mkdir -p "$out"/{generated,classes,dex}
rm -f "$out"/{compiled.zip,base.apk,unaligned.apk,aligned.apk,WhiteDragon-4.14.20.apk,classes.jar}
"$tools/aapt2" compile --dir app/src/main/res -o "$out/compiled.zip"
if [[ $mode == preview ]]; then
  flags=(--rename-manifest-package com.peachice.whitedragon.lite)
fi
"$tools/aapt2" link -I "$ANDROID_JAR" --manifest "$manifest" "${flags[@]}" --java "$out/generated" -A app/src/main/assets --min-sdk-version 26 --target-sdk-version 35 --version-code 75 --version-name 4.14.20 -o "$out/base.apk" "$out/compiled.zip"
find app/src/main/java "$out/generated" -name '*.java' | sort > "$out/sources.txt"
java -jar "$ECJ_JAR" -1.8 -encoding UTF-8 -bootclasspath "$ANDROID_JAR:$tools/core-lambda-stubs.jar" -d "$out/classes" @"$out/sources.txt"
(cd "$out/classes" && zip -qr "$out/classes.jar" .)
"$tools/d8" --release --min-api 26 --lib "$ANDROID_JAR" --output "$out/dex" "$out/classes.jar"
cp "$out/base.apk" "$out/unaligned.apk"
(cd "$out/dex" && zip -q "$out/unaligned.apk" classes.dex)
"$tools/zipalign" -f -p 4 "$out/unaligned.apk" "$out/aligned.apk"
if [[ $mode == unsigned ]]; then
  "$tools/zipalign" -c -p 4 "$out/aligned.apk"
  sha256sum "$out/aligned.apk"
  exit 0
fi
bash sign.sh "$mode" "$out/aligned.apk"
