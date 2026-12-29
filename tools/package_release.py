#!/usr/bin/env python3
"""Create a deterministic release zip/jar and its .sha256 sidecar for a mod directory.

Usage:
  python3 tools/package_release.py <mod-dir> <output.jar|zip>

The mod directory is placed at the archive root when it contains a single file
(e.g. 8218/mod.json -> 8218.jar), otherwise under a top-level folder named after
the mod directory (e.g. zh-cn-xuanxing-v2.34/...). Timestamps are fixed so the
same source tree produces byte-identical release assets.
"""
from __future__ import annotations

import hashlib
import sys
import zipfile
from pathlib import Path

FIXED_TIME = (2025, 1, 1, 0, 0, 0)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main() -> None:
    if len(sys.argv) != 3:
        raise SystemExit("usage: package_release.py <mod-dir> <output.jar|zip>")
    src = Path(sys.argv[1]).resolve()
    out = Path(sys.argv[2]).resolve()
    if not src.is_dir():
        raise SystemExit(f"mod directory not found: {src}")
    files = sorted(path for path in src.rglob("*") if path.is_file())
    if not files:
        raise SystemExit(f"mod directory is empty: {src}")

    files_at_root = len(files) == 1 and files[0].parent == src
    prefix = "" if files_at_root else src.name + "/"
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in files:
            rel = path.relative_to(src).as_posix()
            info = zipfile.ZipInfo(prefix + rel, date_time=FIXED_TIME)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = (0o644 & 0xFFFF) << 16
            archive.writestr(info, path.read_bytes(), compresslevel=9)

    digest = sha256(out)
    sidecar = out.with_suffix(out.suffix + ".sha256")
    sidecar.write_text(f"{digest}  {out.name}\n", encoding="utf-8")
    print(f"[package] {out} ({out.stat().st_size} bytes, sha256 {digest})")


if __name__ == "__main__":
    main()
