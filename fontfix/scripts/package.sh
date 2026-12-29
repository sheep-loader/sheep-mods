#!/usr/bin/env bash
# Build the mod and create all distributable artifacts in sheep-mods/release.
# Usage: scripts/package.sh [--install] [--skip-tests]
set -euo pipefail
HERE="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
ROOT="$(cd -- "$HERE/../.." && pwd)"
VERSION="0.1.0"
RELEASE_DIR="$(cd -- "$HERE/.." && pwd)/release"

"$HERE/scripts/build.sh" "$@"

mkdir -p "$RELEASE_DIR"
SRC_ZIP="$RELEASE_DIR/sheep-fontfix-$VERSION-src.zip"

python3 - "$HERE" "$SRC_ZIP" "$VERSION" <<'PY'
import os
import sys
import zipfile

src_root, out_zip, version = sys.argv[1], sys.argv[2], sys.argv[3]
prefix = "sheep-fontfix-" + version
skip_dirs = {"target", ".git", "__pycache__"}
count = 0
with zipfile.ZipFile(out_zip, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
    for dirpath, dirnames, filenames in os.walk(src_root):
        dirnames[:] = sorted(d for d in dirnames if d not in skip_dirs)
        for name in sorted(filenames):
            full = os.path.join(dirpath, name)
            if os.path.islink(full) or not os.path.isfile(full):
                continue
            rel = os.path.relpath(full, src_root).replace(os.sep, "/")
            zf.write(full, prefix + "/" + rel)
            count += 1
print("source archive files:", count)
PY
( cd "$RELEASE_DIR" && sha256sum "sheep-fontfix-$VERSION-src.zip" > "sheep-fontfix-$VERSION-src.zip.sha256" )

# Legacy patched loader 0.9.0: only copied when an existing local loader is present.
# New installations should use sheep-loader 0.9.3+, which already contains the fix.
AGENT="$ROOT/sheep-mod/.sheep/loader/sheep-agent.jar"
if [[ -f "$AGENT" ]]; then
  cp "$AGENT" "$RELEASE_DIR/sheep-agent-0.9.0-overlay-fix.jar"
  ( cd "$RELEASE_DIR" && sha256sum "sheep-agent-0.9.0-overlay-fix.jar" > "sheep-agent-0.9.0-overlay-fix.jar.sha256" )
fi

echo "Release artifacts in $RELEASE_DIR:"
( cd "$RELEASE_DIR" && ls -lh sheep-fontfix-"$VERSION".jar sheep-fontfix-"$VERSION".jar.sha256 \
    sheep-fontfix-"$VERSION"-src.zip sheep-fontfix-"$VERSION"-src.zip.sha256 )
( cd "$RELEASE_DIR" && cat sheep-fontfix-"$VERSION".jar.sha256 sheep-fontfix-"$VERSION"-src.zip.sha256 )
if [[ -f "$RELEASE_DIR/sheep-agent-0.9.0-overlay-fix.jar.sha256" ]]; then
  cat "$RELEASE_DIR/sheep-agent-0.9.0-overlay-fix.jar.sha256"
fi
