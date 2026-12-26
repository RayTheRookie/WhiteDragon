#!/usr/bin/env bash
# Optional second packaging pass. Input: original, signed 4.5.8 compact APK.
set -euo pipefail
cd "$(dirname "$0")"
tools=${ANDROID_TOOLS_DIR:-"$PWD/toolchain/android-15"}
src=${1:?provide WhiteDragon458.apk}
"$tools/apksigner" verify --print-certs "$src" >build/compact-source-cert.txt
grep -Fqx 'Signer #1 certificate SHA-256 digest: 11959a9f3c3e06e8246e8e9aea3ca67845439dfe45820c2cece5e883f1ab46dc' build/compact-source-cert.txt
"$tools/aapt" dump badging "$src" >build/compact-source-info.txt
grep -Fq "package: name='com.peachice.whitedragon.next' versionCode='41' versionName='4.5.8'" build/compact-source-info.txt
mkdir -p build/compact
python3 - "$src" <<'PY'
import sys,zipfile as z
charts={'assets/'+name+'.webp' for name in ('poses','animation','activities','peek')}
with z.ZipFile(sys.argv[1]) as small,z.ZipFile('build/unsigned/unaligned.apk') as full,z.ZipFile('build/compact/unaligned.apk','w') as out:
    for info in full.infolist():
        name=info.filename
        out.writestr(info,(small if name in charts else full).read(name))
PY
"$tools/zipalign" -f -p 4 build/compact/unaligned.apk build/compact/aligned.apk
WD_COMPACT=1 bash sign.sh release "$PWD/build/compact/aligned.apk"
