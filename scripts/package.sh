#!/usr/bin/env bash
# Build all reproducible sheep-mods release assets into release/.
# Usage: scripts/package.sh [--skip-tests]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${ROOT}"

rm -rf release
mkdir -p release

# FontFix jar + source zip (+ sha256 sidecars); forwards --skip-tests.
bash font_chinese_fix/scripts/package.sh "$@"

# Data mods are zipped deterministically from the committed mod directories.
python3 tools/package_release.py 8218 release/8218.jar
python3 tools/package_release.py zh-cn-xuanxing-v2.34 release/xuanxing.zh_cn-2.34.0.zip

echo "[package] verifying checksums"
( cd release && sha256sum -c *.sha256 )

shopt -s nullglob
artifacts=(release/*.jar release/*.zip release/*.jar.sha256 release/*.zip.sha256)
echo "[package] release assets:"
printf '  %s\n' "${artifacts[@]}"
