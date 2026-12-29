#!/usr/bin/env python3
"""Build the sheep-loader data mod from the Xuanxing Simplified Chinese v2.34 zip.

Usage:
  python3 build_translation_mod.py [--source ZIP] [--out DIR] [--zip OUT_ZIP]

The source archive is treated as read-only. Only game/ files are exposed to the
loader; stock language files that contain no translation are omitted and the
three translated bundles are installed through sheep-loader's lang/ key-merge
channel so missing keys fall back to the base game instead of disappearing.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import shutil
import sys
import zipfile
from pathlib import Path

DEFAULT_SOURCE = Path("/home/sheep_mc/Downloads/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip")
ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUT = ROOT / "sheep-mods" / "zh-cn-xuanxing-v2.34"
DEFAULT_DIST = ROOT / "sheep-mods" / "release" / "xuanxing.zh_cn-2.34.0.zip"

MOD_ID = "xuanxing.zh_cn"
MOD_NAME = "中文汉化补全 v2.34（玄星汉化）"
MOD_VERSION = "2.34.0"

# Original zip entries under game/languages/ that are real translations. They are
# installed through lang/ (key-level merge) rather than as whole-file overlays.
LANG_MAP = {
    "game/languages/Bundle_cn_sp.properties": "lang/cn_sp.properties",
    "game/languages/civilizations/Bundle_cn_sp.properties": "lang/civilizations/cn_sp.properties",
    "game/languages/loading/Bundle.properties": "lang/loading/default.properties",
}

# Stock / newer-vanilla language files bundled by the original author. They do
# not contain translations (only added or renamed keys) and must not clobber the
# language files of another game build or another translation mod.
STOCK_LANG = {
    "game/languages/Bundle.properties",
    "game/languages/Bundle_cn_tr.properties",
    "game/languages/civilizations/Bundle.properties",
    "game/languages/civilizations/Bundle_cn_tr.properties",
}

# Zero-byte directory placeholders that the source zip stored without a trailing
# slash. They are not game files and would otherwise become overlay targets.
PSEUDO_ENTRIES = {
    "game/languages/Bundle",
    "game/languages/civilizations/Bundle",
    "game/languages/loading/Bundle",
}

ROOT_METADATA = {
    "mod.txt": ".meta/original-mod.txt",
    "id.txt": ".meta/workshop-id.txt",
    "logo.png": ".meta/logo.png",
    "使用方法v233.txt": ".meta/使用方法v233.txt",
    "使用方法v233（繁中）.txt": ".meta/使用方法v233（繁中）.txt",
}

NOTICE = """中文汉化补全 v2.34（玄星汉化）— sheep-loader 数据 mod
=====================================================

原作者 / 汉化组：玄星汉化组（Workshop ID 3353860830）
许可：CC BY-NC-SA 4.0（https://creativecommons.org/licenses/by-nc-sa/4.0/）
原包说明：如单独装载使用请勿删除玄星汉化标识，如需修改请注明基于玄星汉化修改。

本目录是原 Steam Workshop / 游戏原生 mod 包到 sheep-loader 目录 mod 格式的转换版本：
- 未修改翻译文本、字体、图标及姓名数据的内容；
- 原包 game/ 下的文件按原字节复制，game/languages/ 的三个翻译文件改用 sheep-loader
  的 lang/ 合并通道安装，缺少的 key 会回退到游戏原语言文件；
- 原包中随附的更新版原版语言文件（不含翻译）未覆盖，以免破坏其他游戏版本或汉化包；
- 原包根目录的 mod.txt、id.txt、logo.png 和使用说明保存在 .meta/ 中，不参与覆盖层。

本转换版本不是玄星汉化组的官方发布；如遇转换相关问题请勿归责于原汉化组。
"""


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def fail(msg: str) -> None:
    print("ERROR: " + msg, file=sys.stderr)
    raise SystemExit(1)


def validate_name(name: str) -> None:
    if name.startswith("/") or "\\" in name or ":" in name:
        fail("unsafe zip entry: " + name)
    parts = name.split("/")
    if ".." in parts or "" in parts[:-1]:
        fail("unsafe zip entry: " + name)


def build(source: Path, out: Path, dist_zip: Path | None) -> None:
    if not source.is_file():
        fail("source zip not found: %s" % source)
    with zipfile.ZipFile(source) as zf:
        bad = zf.testzip()
        if bad:
            fail("corrupt zip entry: " + bad)
        infos = [i for i in zf.infolist() if not i.is_dir()]
        for info in infos:
            validate_name(info.filename)

        if out.exists():
            shutil.rmtree(out)
        out.mkdir(parents=True)
        (out / ".meta").mkdir()

        copied: list[tuple[str, str]] = []
        lang_count = 0
        overlay_count = 0
        overlay_bytes = 0
        for info in infos:
            name = info.filename
            data = zf.read(info)
            if name in ROOT_METADATA:
                dst = out / ROOT_METADATA[name]
                dst.parent.mkdir(parents=True, exist_ok=True)
                dst.write_bytes(data)
                continue
            if name in LANG_MAP:
                dst = out / LANG_MAP[name]
                dst.parent.mkdir(parents=True, exist_ok=True)
                dst.write_bytes(data)
                copied.append((name, LANG_MAP[name]))
                lang_count += 1
                continue
            if name in STOCK_LANG or name in PSEUDO_ENTRIES:
                continue
            if not name.startswith("game/"):
                fail("unexpected non-game entry in archive: " + name)
            dst = out / name
            dst.parent.mkdir(parents=True, exist_ok=True)
            dst.write_bytes(data)
            copied.append((name, name))
            overlay_count += 1
            overlay_bytes += len(data)

        manifest = {
            "schema": 2,
            "id": MOD_ID,
            "name": MOD_NAME,
            "version": MOD_VERSION,
            "loaderApi": "^0.9.0",
        }
        (out / "mod.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        (out / ".meta" / "NOTICE.md").write_text(NOTICE, encoding="utf-8")

        # Verify byte-for-byte fidelity of every mapped file.
        for src, dst in copied:
            if zf.read(src) != (out / dst).read_bytes():
                fail("hash mismatch after copy: " + dst)

        print("Built %s" % out)
        print("  overlay files: %d (%.2f MiB)" % (overlay_count, overlay_bytes / 1048576.0))
        print("  lang files:    %d" % lang_count)
        print("  metadata:      %d" % len(ROOT_METADATA))

    if dist_zip is not None:
        dist_zip.parent.mkdir(parents=True, exist_ok=True)
        if dist_zip.exists():
            dist_zip.unlink()
        with zipfile.ZipFile(dist_zip, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zout:
            for path in sorted(out.rglob("*")):
                if path.is_file():
                    arc = Path(out.name) / path.relative_to(out)
                    zi = zipfile.ZipInfo(str(arc), date_time=(2025, 1, 1, 0, 0, 0))
                    zi.compress_type = zipfile.ZIP_DEFLATED
                    zi.external_attr = (0o644 & 0xFFFF) << 16
                    zout.writestr(zi, path.read_bytes())
        digest = sha256_bytes(dist_zip.read_bytes())
        dist_zip.with_suffix(dist_zip.suffix + ".sha256").write_text(
            "%s  %s\n" % (digest, dist_zip.name), encoding="utf-8"
        )
        print("Distribution zip: %s" % dist_zip)
        print("  sha256: %s" % digest)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--source", default=str(DEFAULT_SOURCE))
    ap.add_argument("--out", default=str(DEFAULT_OUT))
    ap.add_argument("--zip", dest="dist", default=str(DEFAULT_DIST))
    ap.add_argument("--no-zip", action="store_true")
    args = ap.parse_args()
    build(Path(args.source), Path(args.out), None if args.no_zip else Path(args.dist))


if __name__ == "__main__":
    main()
