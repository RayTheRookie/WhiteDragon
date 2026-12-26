#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p classes/assets
python - <<'PY'
from pathlib import Path
from PIL import Image
import shutil
for p in Path("assets").glob("*.webp"): Image.open(p).convert("RGBA").save(Path("classes/assets")/(p.stem+".png"),optimize=True)
for p in Path("assets").glob("*.json"): shutil.copy2(p,Path("classes/assets")/p.name)
for p in Path("assets").glob("*.b64"): shutil.copy2(p,Path("classes/assets")/p.name)
shutil.copytree("assets/fonts","classes/assets/fonts",dirs_exist_ok=True)
for p in Path("assets").glob("*.png"): shutil.copy2(p,Path("classes/assets")/p.name)
PY
java -jar dependencies/ecj.jar -17 -encoding UTF-8 -proc:none -cp dependencies/json.jar -d classes $(find src platform -name '*.java' ! -name 'DesktopBridgeTest.java')
python - <<'PY'
import zipfile
from pathlib import Path
with zipfile.ZipFile("dragon.jar","w",zipfile.ZIP_DEFLATED) as o:
 for p in Path("classes").rglob("*"):
  if p.is_file():o.write(p,p.relative_to("classes"))
 with zipfile.ZipFile("dependencies/json.jar") as i:
  for n in i.namelist():
   if n.startswith("org/json/") and not n.endswith("/"):o.writestr(n,i.read(n))
PY
