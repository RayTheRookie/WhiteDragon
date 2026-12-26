#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p dependencies
curl -fLS --retry 2 https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar -o dependencies/ecj.jar
curl -fLS --retry 2 https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o dependencies/json.jar
printf '%s\n' '01f5a92ac19bb2b3bf85e295a68f2c73c264369109158b566ce9b490af982948  dependencies/ecj.jar' '3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  dependencies/json.jar' | sha256sum -c
