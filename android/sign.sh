#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tools=${ANDROID_TOOLS_DIR:-"$PWD/toolchain/android-15"}
mode=${1:-release}
input=${2:-"$PWD/upgrade/WhiteDragon-4.14.20-aligned.apk"}
[[ $mode == release || $mode == preview ]] || exit 2
badging=$("$tools/aapt" dump badging "$input")
pkg=com.peachice.whitedragon.next
keydir=${DRAGON_SIGNING_DIR:-"$PWD/signing"}
name=WhiteDragon-4.14.20
if [[ ${WD_COMPACT:-0} == 1 ]]; then name=WhiteDragon4120; fi
if [[ $mode == preview ]]; then
  pkg=com.peachice.whitedragon.lite
  name=WhiteDragon-Android-4.14.20-Preview
  keydir="$PWD/preview-signing"
  mkdir -p "$keydir"; chmod 700 "$keydir"
  if [[ ! -f "$keydir/pet.p12" ]]; then
    umask 077
    python3 -c 'import secrets; print(secrets.token_urlsafe(24))' > "$keydir/password"
    keytool -genkeypair -alias white-dragon -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=White Dragon Performance Preview" -keystore "$keydir/pet.p12" -storetype PKCS12 -storepass:file "$keydir/password" -keypass:file "$keydir/password" -noprompt
  fi
fi
[[ $badging == "package: name='$pkg' versionCode='75' versionName='4.14.20'"* ]] || { echo "Unexpected input APK";exit 1; }
[[ -f "$keydir/pet.p12" && -f "$keydir/password" ]] || { echo '需要 4.1.3 原签名目录。仅体验版请执行 bash build.sh preview。' >&2; exit 1; }
mkdir -p build
out="$PWD/build/$name.apk"
stage=$(mktemp -d "$PWD/build/sign.XXXXXXXX")
trap 'rm -rf "$stage"' EXIT
"$tools/apksigner" sign --ks "$keydir/pet.p12" --ks-key-alias white-dragon --ks-pass "file:$keydir/password" --out "$stage/app.apk" "$input"
"$tools/apksigner" verify --verbose --print-certs "$stage/app.apk" | tee "$stage/certs"
if [[ $mode == release ]]; then
  grep -Fqx 'Signer #1 certificate SHA-256 digest: 11959a9f3c3e06e8246e8e9aea3ca67845439dfe45820c2cece5e883f1ab46dc' "$stage/certs" || { echo '与原版签名不匹配，未输出升级包。' >&2;exit 1; }
fi
"$tools/zipalign" -c -p 4 "$stage/app.apk"
mv "$stage/app.apk" "$out"
sha256sum "$out"
