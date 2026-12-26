#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p toolchain
cd toolchain
curl -fLS --retry 2 https://dl.google.com/android/repository/platform-35_r02.zip -o platform.zip
curl -fLS --retry 2 https://dl.google.com/android/repository/build-tools_r35_linux.zip -o buildtools.zip
curl -fLS --retry 2 https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar -o ecj.jar
echo '0bb560a90a7a2cbd0dd8348224d518b638fe7949  platform.zip' | sha1sum -c
echo '2cfaa0bbb2336e9ec18ed3ecea84fa2e2af607bc  buildtools.zip' | sha1sum -c
echo '01f5a92ac19bb2b3bf85e295a68f2c73c264369109158b566ce9b490af982948  ecj.jar' | sha256sum -c
unzip -qo platform.zip
unzip -qo buildtools.zip
