[中文](README.md) | [English](README.en.md)

# Sheep FontFix — Chinese Font / Glyph Fix Mod

**Mod ID:** `sheep.fontfix`　**Version:** `0.1.0`　**Loader API:** `^0.9.0`　**Package:** `sheep-fontfix-0.1.0.jar`

An independently implemented Chinese font and character set repair mod: it lets Age of History 3 correctly display Simplified Chinese under any language pack, on map country names, random names, Chinese naming input, and across different text encodings, and fixes missing glyphs, map label offsets, lazy-loaded atlas pagination, and related issues. It does not modify any game files, does not copy game fonts/classes/assets, and does not use Finality Framework code.

- Acceptance record and limitations: [Acceptance record](ACCEPTANCE.en.md)
- Third-party fonts and licenses: [Third-party notices](THIRD-PARTY-NOTICES.md)
- Character set scan report: [Character set and font coverage report](reports/scan-game-and-translation.en.md)

---

## 1. Feature overview

| Requirement | Implementation |
|---|---|
| Full Chinese coverage (language packs, map names, random names) | At startup `Prewarm` scans the currently displayed text in the current language and in `cn_sp` / `cn_tr` `Bundle*.properties` (excluding `charset` / `charset2` glyph lists) and prewarms unique characters; non-prewarmed characters are still generated lazily on demand. The current translation + map + random-name scan covers 9125 BMP characters, with **0** Chinese-related missing characters. |
| Font contains glyphs but the game misses them / shows tofu boxes | Primary font (the font currently selected by the language/other mod via `Renderer.loadFont*` parameters) → bundled OFL Noto Sans/Serif SC fallback chain → (UI only) game-provided `Roboto-Regular/Bold.ttf` → (map border font only) `EBGaramond-ExtraBold.ttf`. All fallbacks are handled within the same `BitmapFont` atlas, without relying on the game's original incremental FreeType path. |
| Missing map country name glyphs / position offsets | On return from `Civilization.setCivName`, country names are prewarmed character by character to avoid first-frame map stutters and missing glyphs; `loadFontBorder` uses a fixed advance (`fixedAdvance`, matching the border font size) and `FONT_BORDER_SIZE` / color / border width, with Source Han Serif Bold as the Chinese fallback and `EBGaramond-ExtraBold.ttf` as the final fallback for Latin Extended characters. |
| Chinese naming, IME, paste | `PasteSupport` wraps the game's `InputProcessor`: it keeps the original `keyTyped` (so Han characters committed by the IME enter naming boxes normally) and adds `Ctrl+V` paste from the system clipboard into naming boxes (via `Keyboard_Keyboard_Action.actionType`); pasted text is normalized by converting line breaks/control characters to spaces, trimming leading/trailing whitespace, dropping surrogate pairs outside the BMP, and limiting to 128 characters. |
| Encoding compatibility (UTF-8 / GBK) | `TextEncoding` auto-decodes in the order BOM → strict UTF-8 → GB18030 (requiring CJK) → platform default charset. The optional Mixin `FileHandleEncodingMixin` rewrites libGDX `FileHandle.readString()` / `readString(null)`, so the game's own reads of random names and similar text also use auto-detection; each startup writes a GB18030 probe file, reads it back, and reports `ACTIVE` / `INACTIVE` in the log. |
| Lazy-loaded atlas, pagination, and caching | `LazyCompositeFontData` is based on `PixmapPacker.SkylineStrategy` and automatically picks a page size of 512–2048 according to prewarm scale; it reserves `RESERVED_PAGES = 256` `TextureRegion` page slots before constructing `BitmapFont`, so new pages do not invalidate `BitmapFontCache` / font page arrays; CPU-side glyph packing is separated from GPU texture upload — worker threads (city/country name width measurement) only fill CPU pixmaps and obtain final UVs/metrics, while `ManagedBitmapFont` calls `syncGpu()` on the render thread during `draw` / `getCache`; exceeding page capacity logs a warning. |
| Diagnostics and scan tool | Runtime logs record `[fontfix] scan:`, each font's role/primary font/glyph count/page count/page size/time, fallback hit counts, encoding probe, and random-name decoding sample; on exit (and on the first font construction) it writes `<configdir>/report.json` (missing glyphs, fallback hits, font statistics, scan summary, uptime). The offline `FontScan` CLI can scan the game directory, translation zips/directories, and custom fonts, detect missing characters, classify Chinese/non-Chinese characters, count astral code points, and output Markdown + JSON. |
| Compatibility and compliance | Java 8 bytecode (class major 52); offline bytecode contract tests cover `aoh3.exe` 2024-10-25 and `game.jar` 2026-12-19; `mod.json` declares `aoh3-win32-20241021` / `20241025` / `20261219`. The jar contains only its own `sheep/fontfix` classes, 3 OFL Noto fonts and licenses, `mod.json`, and mixin configs, with no game classes/assets/fonts and no Finality Framework code. |

---

## 2. Installation and uninstallation

Release artifacts are distributed through [GitHub Releases](https://github.com/sheep-loader/sheep-mods/releases/latest) (`sheep-fontfix-0.1.0.jar` and `.sha256`); local packaging output is in `sheep-mods/release/` (not committed to git).

### Installing into sheep-mod

First download `sheep-fontfix-0.1.0.jar` (and `.sha256`) from Releases to any directory (denoted `downloads/` below). Choose either method (run from the game root directory and adjust paths as needed):

```bash
# Method A: use the sheep installer (recommended)
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod \
  downloads/sheep-fontfix-0.1.0.jar --game-dir /path/to/aoh3

# Method B: copy directly (file name sheep-fontfix.jar or any .jar)
cp downloads/sheep-fontfix-0.1.0.jar sheep-mod/sheep-fontfix.jar
```

Verify:

```bash
java -jar sheep-mod/.sheep/bin/sheep-cli.jar check-mod sheep-mod/sheep-fontfix.jar --game-dir /path/to/aoh3
java -jar sheep-mod/.sheep/bin/sheep-cli.jar preflight --game-dir /path/to/aoh3
bash sheep-mod/.sheep/bin/sheep-doctor.sh
```

You should see: `context: active in current sheep-mod load order`, `Result: OK`, and `Mods enabled: 3` (including at least `sheep.api` and `sheep.fontfix`).

### Using together with the translation pack

The repository's translation mod `zh-cn-xuanxing-v2.34` installs 3 translation files through the `lang/` merge channel. libGDX `I18NBundle` first opens the extensionless `game/languages/Bundle` and then checks sibling `Bundle_cn_sp.properties`, so a loader 0.9.0 that already includes the `OverlayEngine.affects()` fix is used:

- Deployed loader: `sheep-mod/.sheep/loader/sheep-agent.jar`, SHA-256 `605c4081aabfb7963de918c3f9e9aac01680903cbd444e4b75cfbde1ae5a7077`;
- Patch source: `sheep-loader/sheep-core/src/main/java/sheep/loader/fs/OverlayEngine.java` (an extensionless base path is wrapped when overlay targets `rel + "."` or `rel + "_"` exist);
- Legacy compatibility asset: `sheep-agent-0.9.0-overlay-fix.jar` (published with the [v2026.12.27 release](https://github.com/sheep-loader/sheep-mods/releases/tag/v2026.12.27); new environments should use loader 0.9.3+ directly, which already includes the fix).

Recommended load order (the loader sorts automatically by dependencies):

```
sheep.api@0.9.0 [init] -> sheep.fontfix@0.1.0 [init] -> xuanxing.zh_cn@2.34.0 [data]
```

### Uninstallation

Delete `sheep-mod/sheep-fontfix.jar`; optionally delete its runtime config/cache directory:

```
sheep-mod/.sheep/config/sheep.fontfix/
```

No original files in `aoh3.exe`, `game.jar`, `jre/`, `game/`, `gfx/`, `ui/`, `audio/`, `map/`, or `mods/` are modified.

---

## 3. Compatibility

| Item | Status |
|---|---|
| Java runtime | Tested with the game's bundled JRE 1.8.0_191 (Windows / Wine); class file version 52 (Java 8 target) |
| Game build 2024-10-25 (`aoh3.exe`, SHA-256 `7621b2a7874c507d5e1bd86ef0ff3edf017222e94e33fcd0eb37b94bbec5fecc`) | Runtime tested (run on 2026-12-27 03:06; see [acceptance record](ACCEPTANCE.en.md) and `reports/runtime-2024-10-25/`) |
| Game build 2026-12-19 (Steam `game.jar`, SHA-256 `d27fbd4db0c335be1e3ae532d06f1483984f22a9538c735b2d84f4773b5c496d`) | Offline bytecode contract tests passed; no further game launch testing per user request |
| Game build 2024-10-21 | Declared supported in `mod.json`; no local binary of this build, not offline/runtime tested; shares the same class/field/method contract as 2024-10-25 (`GameContractTest` passes on 2024-10-25 and 2026-12-19) |
| libGDX | 1.10.0 (`gdx` / `gdx-freetype`, matching the game; `provided` at compile time) |
| sheep-loader | 0.9.0 / API 0.9.0 (including the `OverlayEngine` overlay fix described above) |
| Other language / translation / map mods | Captured as the primary font source by the `Renderer` hook; files are not overwritten by this mod; integration tested with `xuanxing.zh_cn` 2.34.0 |
| Incompatibilities / limitations | No support for UTF-16 supplementary-plane characters (see section 7); no 32-bit or mobile loader testing |

---

## 4. Configuration

Config file location (the directory is created automatically on first run):

```
sheep-mod/.sheep/config/sheep.fontfix/config.properties
```

All fields are optional; defaults are:

```properties
# Scan the current language pack and prewarm displayed characters at startup (default true).
# Set to false to shorten startup, but new glyphs are generated on demand when first seen and may cause brief stutters.
prewarm=true

# Print font statistics and missing glyph warnings to the log (default true).
verbose=true
```

Other generated files:

| Path | Contents |
|---|---|
| `sheep-mod/.sheep/config/sheep.fontfix/fonts/*.otf` | Bundled Noto fonts extracted from the mod jar (verified by SHA-256 and replaced automatically on mismatch) |
| `sheep-mod/.sheep/config/sheep.fontfix/report.json` | Runtime diagnostic report (font statistics, missing glyph list, fallback hits, scan summary) |
| `sheep-mod/.sheep/config/sheep.fontfix/encoding-probe.txt` | Encoding Mixin self-check probe (GB18030-encoded `中文编码探测`) |
| `sheep-mod/.sheep/config/sheep.fontfix/stress-report.json` | Generated by `AtlasRepro` only when `SHEEP_FONTFIX_STRESS=1` or `-Dsheep.fontfix.stress=1` is set |

---

## 5. Diagnostics and offline scanning

### Runtime log keywords

```
[fontfix] init v0.1.0 ... defaultCharset=windows-1252, prewarm=true, loadedMods=[sheep.api@0.9.0, sheep.fontfix@0.1.0]
[fontfix] scan: language=cn_sp, files=7, uniqueChars=2821, duplicateKeys=418, continuations=6, encodings={UTF-8=7}
[fontfix] font ui 'SourceHanSerifSC-SemiBold.otf' size=18 primary=game:SourceHanSerifSC-SemiBold.otf glyphs=2821 pages=1 pageSize=2048 fallback=3 timeMs=284
[fontfix] font border '方正粗楷简体.ttf' size=128 primary=game:方正粗楷简体.ttf glyphs=133 pages=1 pageSize=2048 fallback=0 timeMs=36
[fontfix] input wrapper installed (Ctrl+V paste for naming boxes)
[fontfix] FileHandle.readString auto-encoding probe: ACTIVE (defaultCharset=windows-1252)
[fontfix] random-name encoding sample: hasCjk=true sample="迈松;拉贾布;穆德里克;"
[fontfix] missing glyph U+XXXX '…' (tried: game:…, bundled:NotoSansSC-Regular.otf, …)
[fontfix] shutdown: fonts=9, missing=0, fallbacks={game:Roboto-Bold.ttf=46, bundled:NotoSerifSC-Bold.otf=36, game:EBGaramond-ExtraBold.ttf=19}
```

Log location: `sheep-mod/.sheep/logs/latest.log`.

### `FontScan` offline scan tool

`sheep-fontfix-0.1.0.jar` is also an executable jar (`Main-Class: sheep.fontfix.tools.FontScan`):

```bash
java -jar downloads/sheep-fontfix-0.1.0.jar scan \
  --game-dir /path/to/aoh3 \
  --extra "/path/to/translation.zip" \
  --lang cn_sp,cn_tr --include-map \
  --out scan.md --json scan.json
```

Or use the wrapper script: `bash sheep-mods/font_chinese_fix/scripts/font-scan.sh --help` (Windows: `scripts\font-scan.bat`).

| Option | Description |
|---|---|
| `--game-dir <dir>` | Game root directory (scans language packs such as `game/languages/` and text data such as `game/randomNames/`; also scans `map/` with `--include-map`) |
| `--extra <dir\|zip>` | Additionally scan a translation pack zip or directory; repeatable; tolerates legacy GBK file names in community zips |
| `--lang cn_sp,cn_tr` | Target language Bundle suffixes (default `cn_sp,cn_tr`); `--all-langs` scans all languages |
| `--no-data` | Do not scan data text such as `game/randomNames/` |
| `--include-map` | Additionally scan text under `map/` (map/scenario names) |
| `--fonts a.otf,b.otf` | Use specified fonts instead of the bundled fallback chain for coverage checks (defaults to the 3 Noto fonts in the jar) |
| `--out <md>` / `--json <json>` | Write Markdown / JSON reports |
| `--quiet` | Only output the final report paths |

Current repository reports (`reports/scan-game-and-translation.md` / `.en.md` / `.json`, using the standalone Xuanxing v2.34 translation zip):

- Scan sources: 9856
- Required BMP characters: 9125
- Missing from bundled fallback chain: 53 (**0 Chinese-related**, 53 other scripts: Latin Extended/Cyrillic/combining marks/zero-width controls)
- Supplementary-plane code points: 0

These 53 non-Chinese characters are covered at runtime by the game's own `Roboto` / `EBGaramond` final fallback (see `reports/runtime-2024-10-25/report.json`: `missingCount: 0`, with `fallbackHits` including `game:Roboto-Bold.ttf: 46` and `game:EBGaramond-ExtraBold.ttf: 19`).

---

## 6. Build and test

### Requirements

- Maven 3.9+, JDK 8+ (`maven-compiler-plugin` uses `--release 8` to cross-compile to Java 8 bytecode on the local JDK);
- Local Maven repository contains `com.badlogicgames.gdx:gdx:1.10.0` and `com.badlogicgames.gdx:gdx-freetype:1.10.0` (`provided`);
- Loader dependency jars:
  - `sheep-mod/.sheep/loader/sheep-agent.jar` (defaults to `../../sheep-mod/...` relative to `sheep-mods/font_chinese_fix`, i.e. `sheep-mod` in the game root)
  - `sheep-mod/.sheep/lib/sponge-mixin-0.15.5.jar`
  - Paths can be overridden with environment variables `SHEEP_AGENT_JAR` and `SHEEP_MIXIN_JAR`.

### Commands

```bash
cd sheep-mods/font_chinese_fix

# Compile + run all unit tests (16 tests)
mvn test

# Full build (clean + tests + jar), and copy jar/.sha256 to sheep-mods/release/
bash scripts/build.sh

# Also install to ../../sheep-mod/sheep-fontfix.jar
bash scripts/build.sh --install

# Build only, skip tests
bash scripts/build.sh --skip-tests

# Package source archive + checksums (includes README / tests / reports / scripts, excluding target)
bash scripts/package.sh

# From the sheep-mods root, build all reproducible release artifacts (FontFix + translation zip + 8218)
bash ../scripts/package.sh
```

Unit tests (`src/test/java`, 16 total):

| Test class | Count | Coverage |
|---|---:|---|
| `TextEncodingTest` | 4 | UTF-8 BOM, strict UTF-8, GBK/GB18030 Chinese, ASCII detection |
| `PropertiesScannerTest` | 2 | LF/CRLF/BOM, duplicate keys, libGDX continuations, `#`/`!` comments, `:` separator |
| `FontCoverageTest` | 5 | Bundled fonts cover CJK Unified + Ext A, translation pack boundary characters, GB2312 matrix sampling, Latin Extended requires fallback, cmap entry counts |
| `PasteSupportTest` | 4 | Chinese paste and whitespace normalization, surrogate pair dropping, 128-character limit, control-character-only input |
| `GameContractTest` | 1 | Offline bytecode contract verification for available game builds (2024-10-25 `aoh3.exe`, 2026-12-19 `game.jar`); paths can be overridden with `SHEEP_AOH3_20241025`, `SHEEP_AOH3_20261219`, `SHEEP_AOH3_20241021` |

`GameContractTest` only reads `.class` bytecode from the jar (ASM `ClassReader`) and never loads or launches the game. It checks common paths for `aoh3.exe` / `game.jar` and under `~/aoh3-system/` by default; the environment variables above can specify them explicitly. Environments without local game builds (such as CI) are automatically marked skipped; if the 2024-10-21 binary is absent locally it is listed as `not available` in the output.

### Packaging artifacts

`bash scripts/package.sh` generates the following in `sheep-mods/release/` (ignored by git; official assets are distributed via GitHub Releases):

- `sheep-fontfix-0.1.0.jar` + `.sha256` (executable mod jar)
- `sheep-fontfix-0.1.0-src.zip` + `.sha256` (source/tests/scripts/docs/reports/fonts, independently rebuildable)
- `sheep-agent-0.9.0-overlay-fix.jar` + `.sha256` when an old local loader is detected (legacy compatibility asset)

---

## 7. Known limitations

1. **No support for supplementary-plane characters (CJK Ext B+, emoji, etc.)**: libGDX 1.10's `BitmapFont` / `GlyphLayout` are indexed by UTF-16 `char`. The paste path drops surrogate pairs and logs a warning once; `FontScan` separately counts `astral` code points, currently 0.
2. **The bundled Noto SC subset covers 30890–30928 BMP code points and does not include 53 non-Chinese extended characters** (Latin Extended such as Polish/Lithuanian, Cyrillic `Ӏ`, combining marks, zero-width directional controls). At runtime these use the game's own `Roboto-Regular/Bold.ttf` (UI) and `EBGaramond-ExtraBold.ttf` (map border) as final fallbacks; if a trimmed/modified game build removes these fonts, those 53 characters will log missing-glyph warnings and display replacement glyphs. Chinese-related characters have 0 missing in the scan.
3. **Lazy glyph generation and texture memory**: each size/role (ui, army, border) builds its own atlas. Page sizes are 512–2048, about 1–16 MiB per page; the map border font (128 px) uses the most memory. Each font reserves 256 page slots; if an extreme number of distinct characters/extreme size combinations exceeds 256 pages, it warns and skips adding new glyphs. With `prewarm=false`, the first frame showing new glyphs may stutter.
4. **Map label style**: the map border font uses a fixed advance, and the Chinese fallback uses `NotoSerifSC-Bold.otf`, which differs in glyphs from the original Western fonts/translation calligraphic fonts; the fixed advance uniformly determines the width occupied by wider Western characters, consistent with the game's original map label layout conventions.
5. **Encoding Mixin is optional**: `sheep.fontfix.encoding.mixins.json` uses `required:false` and `defaultRequire:0`. If some loader loads libGDX `FileHandle` before the transformer is installed, the probe records `INACTIVE`; in that case this mod's own reads (prewarm scanning, font reading) still use `TextEncoding` auto-decoding, but `readString()` on other game paths still uses the JVM default charset (`windows-1252` in the local test environment). Check the probe result in the log.
6. **Runtime acceptance scope**: the 2024-10-25 build completed full runtime acceptance (0 missing glyphs, encoding probe `ACTIVE`, fonts/fallback chain working normally); the 2026-12-19 Steam build passed offline bytecode contract checks, but no real-game run was performed per user request; the 2024-10-21 binary is unavailable locally and was not tested; actual UI interaction for naming box IME / `Ctrl+V` and visual inspection of map country names have not completed manual acceptance (see [acceptance record](ACCEPTANCE.en.md)). These items do not affect the completed offline/unit test conclusions, but corresponding manual acceptance should be completed before claiming full-platform real-game verification.
7. **`AtlasRepro` stress experiment conclusion**: libGDX 1.10.0's `BitmapFontCache.addToCache` expands its page arrays itself when new pages appear, so the original incremental cache crash **did not reproduce** in stress testing (`cacheAddAfterNewPage=ok`); this mod's 256 reserved page slots + render-thread `syncGpu` are intended to keep cache and texture consistency when custom/lazy fonts directly change `regions` and in worker-thread scenarios. See `reports/runtime-2024-10-25/stress-report.json` for stress data.

---

## 8. Troubleshooting

| Symptom | Check and resolution |
|---|---|
| Chinese still shows tofu boxes / original fonts in game | Check whether `latest.log` has `[fontfix] init`, `Game ready (mods active=..., mixin configs=...)`, and `font ...` lines; confirm `check-mod` shows `context: active` and `preflight` `Mods enabled` includes `sheep.fontfix`; confirm the loader version (0.9.0, or 0.9.3+ which already includes the fix); if you see `initialization failed` or `hook failed`, fix according to the stack trace or remove other conflicting font mods and retry. |
| Log shows `missing glyph U+XXXX` | For Chinese code points, first run `FontScan` to check whether source characters are covered by bundled fonts, and confirm the 3 fonts under `config/sheep.fontfix/fonts/` are intact (auto-verified and replaced); for non-Chinese Latin Extended and similar characters, check whether the game has `game/fonts/Roboto-*.ttf` / `EBGaramond-ExtraBold.ttf`. Missing glyphs are written to the `missing` list in `report.json`. |
| Random names/text garbled | Check the log line `FileHandle.readString auto-encoding probe:`: `ACTIVE` is normal; `INACTIVE` means the optional encoding Mixin did not take effect (check `Registered Mixin config sheep.fontfix.encoding.mixins.json`), or the JVM default charset is not UTF-8/GBK and the game's own reads do not use auto-detection. `random-name encoding sample` showing `hasCjk=true` indicates sample reading is normal. |
| Translation text not taking effect / missing keys | Confirm a loader with the `OverlayEngine.affects` fix is deployed: `sha256sum sheep-mod/.sheep/loader/sheep-agent.jar` should be `605c4081…`; `preflight` should show `language=3`. If an old loader's `sha256` differs, use `java -jar sheep-mod/.sheep/bin/sheep-cli.jar install --game-dir <dir>` or copy `sheep-agent-0.9.0-overlay-fix.jar` to `sheep-mod/.sheep/loader/sheep-agent.jar` and synchronize `manifest.sha256`. |
| Slow startup | First startup/first font load must prewarm about 2800 unique characters and pack atlases (visible as `timeMs` in the log); keep `prewarm=true` if acceptable; if startup speed matters more, set `prewarm=false`, at the cost of lazy generation when dynamic text first appears. |
| `Ctrl+V` paste does not work | Only works in naming input boxes (`keyboardMode=true`) while `Ctrl` is held; if the clipboard is empty, contains only control characters, or contains only characters outside the BMP (such as CJK Ext B), it is cleared/skipped; pasted content is limited to 128 characters. |
| Config directory not writable / font extraction failure | Confirm `sheep-mod/.sheep/config/sheep.fontfix/` is writable; check the log for `initialization failed` / `unable to open font face`; ensure `sheep-mod` is not in a read-only directory. |
| Want to collect diagnostics again | After exiting the game, inspect `sheep-mod/.sheep/config/sheep.fontfix/report.json`; for a stress experiment, launch once with `SHEEP_FONTFIX_STRESS=1` and read `stress-report.json` afterward. |

---

## 9. Directory structure

```
sheep-mods/font_chinese_fix/
├── pom.xml                     Maven build (Java 8 bytecode, gdx 1.10.0 provided, JUnit 5)
├── README.md / README.en.md    This file (Chinese / English)
├── ACCEPTANCE.md / ACCEPTANCE.en.md  Acceptance record (including outstanding items)
├── THIRD-PARTY-NOTICES.md      OFL fonts and third-party notices
├── scripts/
│   ├── build.sh                Build + test + copy release/sheep-fontfix-<ver>.jar + sha256 (optional --install)
│   ├── package.sh              Package release/ (jar, source zip, legacy compatibility jar if present, and sha256)
│   ├── font-scan.sh/.bat       FontScan offline scan wrapper scripts
├── src/main/resources/
│   ├── mod.json                Mod manifest (id sheep.fontfix, game list, entrypoint, mixins)
│   ├── sheep.fontfix.mixins.json           Required Mixins (Renderer/Civilization/AA_Game)
│   ├── sheep.fontfix.encoding.mixins.json  Optional Mixin (FileHandleEncoding, required=false)
│   └── META-INF/sheep-fontfix/
│       ├── fonts/              3 OFL Noto fonts (see THIRD-PARTY-NOTICES.md)
│       └── licenses/           Full OFL 1.1 text
├── src/main/java/sheep/fontfix/
│   ├── FontFix.java / FontFixMod.java      Entry point and facade, configuration, encoding probe
│   ├── core/                   FontEngine, LazyCompositeFontData, ManagedBitmapFont, FaceSource,
│   │                           GlyphMaker, Prewarm, TextEncoding, PropertiesScanner, Diagnostics,
│   │                           GameBridge, PasteSupport, AtlasRepro, CmapCoverage
│   ├── mixin/                  RendererMixin, CivilizationMixin, AA_GameInputMixin, FileHandleEncodingMixin
│   └── tools/FontScan.java     Offline character set/coverage scan CLI
├── src/test/java/              16 unit/contract tests
└── reports/
    ├── scan-game-and-translation.md/.en.md/.json   Offline scan reports
    └── runtime-2024-10-25/                  2024-10-25 build runtime reports and log evidence
```

---

## 10. Licenses and notices

- This mod's code is an independent implementation and does not copy or depend on Finality Framework (Team Rainfall) code or APIs.
- Bundled fonts are Noto Sans SC / Noto Serif SC (SIL OFL 1.1); see [third-party notices](THIRD-PARTY-NOTICES.md) and `META-INF/sheep-fontfix/licenses/`.
- Contains no game classes, libGDX classes, Sponge Mixin/ASM classes, or game-provided fonts/assets.
- The translation pack used in examples and compatibility tests is copyright Xuanxing Translation Group (CC BY-NC-SA 4.0); see `sheep-mods/zh-cn-xuanxing-v2.34/.meta/NOTICE.md`.
