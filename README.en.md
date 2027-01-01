[中文](README.md) | [English](README.en.md)

# sheep-mods — Age of History 3 mods and tools based on sheep-loader

[![CI](https://github.com/sheep-loader/sheep-mods/actions/workflows/ci.yml/badge.svg)](https://github.com/sheep-loader/sheep-mods/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/sheep-loader/sheep-mods)](https://github.com/sheep-loader/sheep-mods/releases/latest)

This repository contains three independently installable sheep-loader mods, conversion/build scripts, and an offline font scan tool. **Release artifacts are distributed exclusively through [GitHub Releases](https://github.com/sheep-loader/sheep-mods/releases/latest) and are no longer committed to the git repository**; the local `release/` directory is only for development and verification and is ignored by `.gitignore`.

> **Notice regarding 团协会:** This repository and its Chinese font fix mod FontFix (located in `font_chinese_fix/`) have nothing whatsoever to do with 团协会 (Tuan Association). They are not a 团协会 project and are not maintained, funded, or endorsed by it.

| Directory / file | Description |
|---|---|
| `zh-cn-xuanxing-v2.34/` | Data mod converted from Xuanxing Chinese Translation v2.34 (`xuanxing.zh_cn` 2.34.0): 912 `game/` overlay files (copied byte-for-byte) + 3 `lang/` merged-channel language files + `.meta/` original package metadata and `NOTICE.md` |
| `8218/` | 8218 easter egg trigger data mod (`easter.8218` 1.0.0, `mod.json` only; requires loader 0.9.2) |
| `font_chinese_fix/` | Independently implemented Chinese font/glyph fix mod (`sheep.fontfix` 0.1.0): source, tests, build scripts, documentation, and scan reports; see [FontFix documentation](font_chinese_fix/README.en.md) and [acceptance record](font_chinese_fix/ACCEPTANCE.en.md) |
| `tools/build_translation_mod.py` | Script that regenerates the translation mod directory and release zip from the original translation zip (read-only for the source package; contents are not modified) |
| `scripts/package.sh` | One-step local build of all reproducible release artifacts into `release/` and verification of `.sha256` files |
| `release/` | Local packaging output directory (ignored, not committed); official assets are on GitHub Releases |

## Release artifacts (GitHub Releases)

Download link: [latest release](https://github.com/sheep-loader/sheep-mods/releases/latest) (current initial version: [v2026.12.27](https://github.com/sheep-loader/sheep-mods/releases/tag/v2026.12.27)).

| File | Description |
|---|---|
| `8218.jar` | 8218 easter egg trigger mod (`name=8218` + `rainfall=true`; requires loader 0.9.2) |
| `sheep-fontfix-0.1.0.jar` | FontFix mod jar (also the executable `FontScan` jar; includes the input chain keep-alive fix) |
| `sheep-fontfix-0.1.0-src.zip` | FontFix source/tests/scripts/docs/reports/fonts archive (excluding `target/`) |
| `sheep-agent-0.9.0-overlay-fix.jar` | Legacy compatibility asset: loader 0.9.0 agent jar with the `OverlayEngine.affects` fix; new environments should use loader 0.9.3+ directly and do not need this separate update |
| `xuanxing.zh_cn-2.34.0.zip` | Translation data mod release zip |

Each artifact has a matching `.sha256` file alongside it; after downloading, verify it in the same directory with `sha256sum -c <file>.sha256`.

## Installing into sheep-mod

First download the required assets and `.sha256` files from Releases to any directory (denoted `downloads/` below). Run the following from the game root directory (containing `aoh3.exe` or the Steam `game.jar`, `jre/`, and `sheep-mod/`):

```bash
# 1. FontFix font repair (required, recommended)
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod downloads/sheep-fontfix-0.1.0.jar --game-dir .

# 2. Chinese translation pack (used together with FontFix)
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod downloads/xuanxing.zh_cn-2.34.0.zip --game-dir .

# 3. Verify
java -jar sheep-mod/.sheep/bin/sheep-cli.jar check-mod sheep-mod/sheep-fontfix.jar --game-dir .
java -jar sheep-mod/.sheep/bin/sheep-cli.jar preflight --game-dir .
bash sheep-mod/.sheep/bin/sheep-doctor.sh
```

The load order should be: `sheep.api@0.9.0 [init] -> sheep.fontfix@0.1.0 [init] -> xuanxing.zh_cn@2.34.0 [data]`. The FontFix `Renderer` hook reads the font selected by the current language/translation mod as the primary font, so the two are used together rather than overwriting each other.

> **Requires a loader with the overlay fix**: The translation pack's `lang/` merged channel depends on the `OverlayEngine.affects()` fix for extensionless `I18NBundle` base handles. Use loader 0.9.3+; legacy environments still on loader 0.9.0 can obtain the legacy compatibility asset `sheep-agent-0.9.0-overlay-fix.jar` from the [v2026.12.27 release](https://github.com/sheep-loader/sheep-mods/releases/tag/v2026.12.27), or rebuild from `sheep-loader/`:
> ```bash
> cd sheep-loader && mvn -q -pl sheep-loader -am -DskipTests package   # -> sheep-loader/sheep-loader/target/sheep-agent.jar
> ```
> The fix source is at `sheep-loader/sheep-core/src/main/java/sheep/loader/fs/OverlayEngine.java`, with the corresponding test at `sheep-loader/sheep-loader/src/test/java/sheep/loader/OverlayEngineTest.java` (verified by `mvn -q -pl sheep-loader -am -Dtest=OverlayEngineTest -Dsurefire.failIfNoSpecifiedTests=false test`).

## Rebuilding

### Translation mod

```bash
python3 sheep-mods/tools/build_translation_mod.py \
  --source "/path/to/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip" \
  --out sheep-mods/zh-cn-xuanxing-v2.34 \
  --zip sheep-mods/release/xuanxing.zh_cn-2.34.0.zip
```

Script behavior:

- The 912 files under `game/` in the original package are copied byte-for-byte as an overlay layer;
- The 3 translation language files (`Bundle_cn_sp.properties`, `civilizations/Bundle_cn_sp.properties`, `loading/Bundle.properties`) use the `lang/` key-level merge channel instead, and missing keys fall back to the game's original language files;
- Updated vanilla language files bundled with the original package (`Bundle.properties`, `Bundle_cn_tr.properties`, etc.) and zero-byte placeholder directory entries are not installed, to avoid overwriting other game builds or translation packs;
- Original package root files `mod.txt`, `id.txt`, `logo.png`, and usage notes are moved into `.meta/`, and `mod.json` and `NOTICE.md` are generated;
- If used standalone, do not remove the Xuanxing attribution; this converted version is not an official release by the Xuanxing Translation Group. See `zh-cn-xuanxing-v2.34/.meta/NOTICE.md` for licensing.

### FontFix

```bash
cd sheep-mods/font_chinese_fix
mvn test                         # 16 unit/contract tests
bash scripts/build.sh --install  # clean + test + build + copy to release/ and sheep-mod/sheep-fontfix.jar
bash scripts/package.sh --install  # additionally generates source zip (all in release/; legacy compatibility jar is included when an old local loader is present)

cd sheep-mods
bash scripts/package.sh          # build FontFix, translation zip, and 8218 jar into release/ and verify .sha256
bash font_chinese_fix/scripts/font-scan.sh --help # offline character set/font coverage scan CLI
```

### Release

Pushing a `v*` tag (e.g. `v2026.12.27`) or manually triggering `.github/workflows/release.yml` runs tests, rebuilds reproducible assets, and uploads them to GitHub Release; local `release/` never enters git. Each tag corresponds to an immutable release version, and the `.sha256` files next to assets are generated and uploaded by CI.

Repository policy files: see [contributing guidelines](CONTRIBUTING.en.md), [security policy](SECURITY.en.md), [support channels](SUPPORT.en.md), and [code of conduct](CODE_OF_CONDUCT.en.md).

For full FontFix features, configuration, compatibility, known limitations, and troubleshooting, see [FontFix documentation](font_chinese_fix/README.en.md); for third-party OFL font notices, see [third-party notices](font_chinese_fix/THIRD-PARTY-NOTICES.md).

## Compatibility and acceptance status (summary)

| Item | Status |
|---|---|
| Game build 2024-10-25 (`aoh3.exe`, SHA-256 `7621b2a7…`) | Full runtime acceptance completed for FontFix + translation mod (logs, `report.json`, `stress-report.json` stored in `font_chinese_fix/reports/runtime-2024-10-25/`) |
| Game build 2026-12-19 (Steam `game.jar`, SHA-256 `d27fbd4d…`) | Offline bytecode contract verification passed; no further game launch testing per user request |
| Game build 2024-10-21 | Declared in `mod.json`; no local binary, not verified |
| Java runtime | Tested with the game's bundled JRE 1.8.0_191; mod targets Java 8 bytecode (`major 52`) |
| No game file modifications | `aoh3.exe`, `game.jar`, `jre/`, and other original files are untouched; mods and configuration are loaded only through the `sheep-mod` directory |
| Compliance | FontFix is an independent implementation with no Finality Framework code, bundling only OFL 1.1 Noto fonts and licenses; translation text/fonts are redistributed as-is under CC BY-NC-SA 4.0 |

Detailed records, outstanding items (Steam real-game run, 2024-10-21, manual visual acceptance of naming box IME/`Ctrl+V` and map country names), and the follow-up manual acceptance checklist are in the [acceptance record](font_chinese_fix/ACCEPTANCE.en.md).
