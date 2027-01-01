[中文](ACCEPTANCE.md) | [English](ACCEPTANCE.en.md)

# Sheep FontFix Acceptance Test Record

- Record date: 2026-12-27
- Mod under test: `sheep.fontfix` 0.1.0 (`sheep-fontfix-0.1.0.jar`, Java 8 bytecode)
- Loader: `sheep-loader` 0.9.0 / API 0.9.0 (`sheep-mod/.sheep/loader/sheep-agent.jar`, including the `OverlayEngine.affects` fix, SHA-256 `605c4081aabfb7963de918c3f9e9aac01680903cbd444e4b75cfbde1ae5a7077`)
- Other mod enabled in parallel: `xuanxing.zh_cn` 2.34.0 (data mod converted from Xuanxing Chinese Translation v2.34)
- Note: Per user request, **the game is no longer launched for testing in any way**. Runtime data in this record comes from a full run completed before that request (2024-10-25 build, 03:06–03:07) and earlier initialization/loading-screen verification; afterwards only non-launch offline builds, unit tests, bytecode contract checks, and scans were performed. The isolated `Xvfb` smoke launch at 05:57 only reached the loading screen and was terminated immediately after receiving the request; it is not counted as full runtime acceptance.

---

## 1. Offline build and unit tests

Command:

```bash
cd sheep-mods/font_chinese_fix
mvn -q clean test
```

Result: **all 16 tests passed** (0 failures / 0 errors / 0 skipped), `exit=0`.

| Test class | Passed | Verification content |
|---|---:|---|
| `sheep.fontfix.core.TextEncodingTest` | 4 | UTF-8 BOM, strict UTF-8, GBK/GB18030 Chinese, ASCII byte detection |
| `sheep.fontfix.core.PropertiesScannerTest` | 2 | LF/CRLF/BOM, duplicate keys, libGDX continuation merging, `#`/`!` comments, `:` separator |
| `sheep.fontfix.core.FontCoverageTest` | 5 | Bundled fonts cover all BMP CJK Unified + Ext A; translation pack boundary characters; GB2312 matrix sampling (CJK Unified portion); Latin Extended requires game Roboto fallback; bundled font cmap entries >30000 (measured 30890–30928) |
| `sheep.fontfix.core.PasteSupportTest` | 4 | Chinese paste and whitespace normalization, trimming leading/trailing spaces; surrogate pairs (supplementary plane) dropped; long text truncated to 128 characters; control characters only → empty string; `null` → empty string |
| `sheep.fontfix.GameContractTest` | 1 | Offline ASM bytecode contract verification (no class loading, no game launch): `[GameContractTest] verified builds=2, not available=[/home/sheep_mc/CWR历史时代3/aoh3.exe]` |

Builds verified by `GameContractTest`:

| Build | File | SHA-256 | Result |
|---|---|---|---|
| 2024-10-25 | `/home/sheep_mc/aoh3-system/aoh3.exe` | `7621b2a7874c507d5e1bd86ef0ff3edf017222e94e33fcd0eb37b94bbec5fecc` | Passed |
| 2026-12-19 Steam | `/home/sheep_mc/aoh3-system/Age_of_History_3_steam/game.jar` | `d27fbd4db0c335be1e3ae532d06f1483984f22a9538c735b2d84f4773b5c496d` | Passed |
| 2024-10-21 | Not present locally (executable path check / optional environment variable `SHEEP_AOH3_20241021`) | — | **Not verified** (binary not available locally) |

Verification coverage: `Renderer` fields `fontMain` / `fontMainSize` / `fontArmy_GlyphLayout` / `fontBorder` / `fontBorderSize` and methods `loadFont` / `loadFontArmy_GlyphLayout` / `loadFontBorder` / `clearFonts`; `Civilization.setCivName`; `AA_Game.initInput`; `Keyboard` / `Keyboard$Keyboard_Action`; `Game` / `SettingsManager` / `FileManager` reflection bridge fields (including compatibility between `FONT_BORDER_WIDTH_OF_BORDER` in the 2024 build and `FONT_BORDER_WIDTH_OF_BORDER2` in the 2026 build); libGDX 1.10.0 `FileHandle` / `I18NBundle` / `FreeTypeFontGenerator` / `PixmapPacker` / `BitmapFontCache` related fields and method signatures.

Java 8 compatibility: `sheep/fontfix/FontFix.class` bytecode version `major=52, minor=0`; runtime verification completed in the game's bundled JRE 1.8.0_191 (see section 4).

---

## 2. Character set and font coverage scan (offline)

Command (final report):

```bash
java -jar sheep-mods/font_chinese_fix/target/sheep-fontfix-0.1.0.jar scan \
  --game-dir /home/sheep_mc/aoh3-system \
  --extra "/home/sheep_mc/Downloads/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip" \
  --lang cn_sp,cn_tr --include-map \
  --out sheep-mods/font_chinese_fix/reports/scan-game-and-translation.md \
  --json sheep-mods/font_chinese_fix/reports/scan-game-and-translation.json
```

Result summary (`reports/scan-game-and-translation.md` / `.en.md` / `.json`):

| Metric | Value |
|---|---:|
| Scan sources | 9856 (7 language Bundles, 5148 game data files, about 4701 inside the translation zip) |
| Target languages | `cn_sp`, `cn_tr` |
| Required BMP characters (deduplicated) | 9125 |
| Missing from bundled fallback chain (total) | 53 |
| Of which Chinese-related (CJK / Ext A / fullwidth / Chinese punctuation) | **0** |
| Of which other scripts (Latin Extended, Cyrillic, combining marks, zero-width controls) | 53 |
| Supplementary-plane code points (Ext B+, unsupported by libGDX `char`) | 0 |

53 missing non-Chinese code points (covered as last-resort fallback at runtime by the game's own `Roboto-*.ttf` / `EBGaramond-ExtraBold.ttf`):

```
ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹźŻżŽžȘșțə̦̱Ӏ‌‎
```

Corresponding code points: `U+0104 U+0105 U+0106 U+0107 U+010B U+010C U+010D U+010F U+0116 U+0117 U+0118 U+0119 U+011F U+0121 U+0130 U+0131 U+0139 U+013A U+013E U+0141 U+0142 U+0150 U+0151 U+0154 U+0155 U+0158 U+0159 U+015A U+015B U+015E U+015F U+0160 U+0161 U+0162 U+0163 U+0165 U+016E U+016F U+0179 U+017A U+017B U+017C U+017D U+017E U+0218 U+0219 U+021B U+0259 U+0326 U+0331 U+04C0 U+200C U+200E`.

Per bundled font: `NotoSansSC-Regular.otf` cmap 30890 entries, missing 53; `NotoSansSC-Bold.otf` 30890 entries, missing 53; `NotoSerifSC-Bold.otf` 30928 entries, missing 53.

> Compared with the earlier scan without `--include-map`: source count 6072 → 9856, required BMP characters remain 9125, and missing Chinese remains 0, showing that the added map text introduced no new missing characters.

---

## 3. Static / compliance checks

| Check | Result |
|---|---|
| Jar content audit | 54 entries total: only `sheep/fontfix/**` own classes, 3 Noto fonts, 2 OFL licenses, `mod.json`, 2 mixin configs, and `META-INF/MANIFEST.MF`; 0 `aoc/` game classes, 0 `com/badlogic/` classes, 0 `org/spongepowered/` classes, 0 non-`sheep/` classes |
| Finality Framework | No code/API references (fully independent implementation, relying only on sheep-loader API, libGDX, and Sponge Mixin annotations) |
| `class` file version | `major=52` (Java 8) |
| `check-mod sheep-fontfix.jar --game-dir …` | `package: jar, code=true, mixins=2`; `resources: 0 overlay candidate(s)`; `context: active in current sheep-mod load order`; `Result: OK` |
| `preflight --game-dir …` | `Adapter: aoh3-win32-20241025`; `Mods enabled: 3`; `Overlay targets: 915 (patch=0, language=3)`; `Result: OK` |
| `sheep-doctor.sh` | `loader 0.9.0`; `verified 19 installed file(s)`; `mods discovered (direct children): 3`; `mod resolver: 3 enabled, 0 problem(s)`; `Result: OK` |
| Original game files | Unmodified: `aoh3.exe` SHA-256 `7621b2a7…` matches the hash recorded at installation; Steam `game.jar` SHA-256 `d27fbd4d…` matches `Age_of_History_3_steam/sheep-mod/.sheep/state.json` |
| Bundled fonts/licenses | 3 fonts and 2 full OFL 1.1 texts (SHA-256 in `THIRD-PARTY-NOTICES.md`) |
| Translation mod overlay fix | `OverlayEngineTest` unit test passed (covers extensionless base handle detection for `rel + "."` / `rel + "_"`); loader agent jar deployed to `sheep-mod/.sheep/loader/` and verified by `manifest.sha256` |

---

## 4. Runtime acceptance record — 2024-10-25 build (`aoh3.exe`)

> This run took place on 2026-12-27 03:06:42–03:07:24 (before the user stopped game launches), with `SHEEP_FONTFIX_STRESS=1` enabled and the three mods `sheep.api` + `sheep.fontfix` + `xuanxing.zh_cn` loaded. Raw evidence is stored in `reports/runtime-2024-10-25/`:
> - `game-2024-10-25-stress.log` (full game log)
> - `report.json` (runtime diagnostic report, written by the shutdown hook on exit)
> - `stress-report.json` (`AtlasRepro` stress experiment)

Environment: Windows JRE `1.8.0_191` under Wine, `defaultCharset=windows-1252`; loader 0.9.0; 3 mods active, 3 mixin configs.

### 4.1 Key log lines (excerpts from the saved original log)

```text
[03:06:56.021] Adapter: aoh3-win32-20241025 (Age of History 3 (Windows x86, 2024-10-25 build))
[03:06:56.021] aoh3.exe sha256: 7621b2a7874c507d5e1bd86ef0ff3edf017222e94e33fcd0eb37b94bbec5fecc
[03:06:56.559] [fontfix] init v0.1.0 (independent implementation; no Finality Framework code); defaultCharset=windows-1252, prewarm=true, loadedMods=[sheep.api@0.9.0, sheep.fontfix@0.1.0]
[03:06:57.036] Overlay index: 912 file path(s), 0 patch target(s), 3 language target(s)
[03:06:59.016] [fontfix] scan: language=cn_sp, files=7, uniqueChars=2821, duplicateKeys=418, continuations=6, encodings={UTF-8=7}
[03:07:01.157] [fontfix] font ui 'SourceHanSerifSC-SemiBold.otf' size=6 primary=game:SourceHanSerifSC-SemiBold.otf glyphs=2821 pages=1 pageSize=1024 fallback=3 timeMs=2140
[03:07:01.352] [fontfix] input wrapper installed (Ctrl+V paste for naming boxes)
[03:07:01.364] [fontfix] FileHandle.readString auto-encoding probe: ACTIVE (defaultCharset=windows-1252)
[03:07:01.364] [fontfix] random-name encoding sample: hasCjk=true sample="迈松;拉贾布;穆德里克;"
[03:07:07.737] Game ready (mods active=3, mixin configs=3)
[03:07:08.140] [fontfix] font ui 'SourceHanSerifSC-SemiBold.otf' size=18 primary=game:SourceHanSerifSC-SemiBold.otf glyphs=2821 pages=1 pageSize=2048 fallback=3 timeMs=284
... (9 fonts total: 4 size=18 UI, 1 size=17 UI, 1 size=15 UI, 1 army size=17, 1 border)
[03:07:09.982] [fontfix] font border '方正粗楷简体.ttf' size=128 primary=game:方正粗楷简体.ttf glyphs=133 pages=1 pageSize=2048 fallback=0 timeMs=36
[03:07:24.044] Game dispose: loader shutting down
```

The log contains no `Exception`, no `ERROR`, and no `missing glyph` warnings.

### 4.2 Diagnostic report `report.json`

| Metric | Result |
|---|---:|
| `missingCount` | **0** (no missing glyphs at runtime) |
| `fallbackHits` | `game:Roboto-Bold.ttf: 46`, `bundled:NotoSerifSC-Bold.otf: 36`, `game:EBGaramond-ExtraBold.ttf: 19` |
| Font instance count | 9 |
| UI/army fonts (8) | Primary font is `game:SourceHanSerifSC-SemiBold.otf` for all; `glyphs=2821` (snapshot when created after prewarming); page count is 1 for all; page size: 1024 for `size 6`, 2048 for the other sizes 15–18; single-font creation time 237–2140 ms (2140 ms for the first `size 6`, 237–284 ms for the rest) |
| Map border font (1) | `requested=方正粗楷简体.ttf`, `primary=game:方正粗楷简体.ttf`, size 128, `glyphs=133`, `pages=1`, `pageSize=2048`, `fixedWidth=true`, `fixedAdvance=128`, `timeMs=36` |
| Scan summary | `language=cn_sp, filesRead=7, missingFiles=2, uniqueChars=2821, duplicateKeys=418, continuations=6, encodings={UTF-8=7}` |
| `uptimeMs` | 27688 |

Acceptance points:

- **Full Chinese coverage**: all 2821 unique characters in this translation language pack were prewarmed; runtime missing glyphs: 0.
- **Bundled font missing-glyph fallback**: the log shows `fallback=3`, and `fallbackHits` in `report.json` proves actual hits on both the bundled Noto Serif and the game's Roboto/EBGaramond fallback paths.
- **Map country name/border font**: the `loadFontBorder` hook successfully created the fixed-advance (`fixedAdvance=128`) border font, with 133 prewarmed glyphs (including printable ASCII, Chinese punctuation, fullwidth space, and the fixed-width reference character `国`), completed in 36 ms.
- **Input and encoding**: the input processor wrapper was installed; the encoding probe reported `ACTIVE`; the game's random-name file `game/randomNames/names/abbr.txt` still decoded to `迈松;拉贾布;穆德里克;` (`hasCjk=true`) under the `windows-1252` default charset.

### 4.3 Stress diagnostics `stress-report.json` (`SHEEP_FONTFIX_STRESS=1`)

| Scenario | Characters | Size / border | Pages (1024²) | Atlas MiB | Time ms | Result |
|---|---:|---|---:|---:|---:|---|
| `vanilla-eager-1024-size20` | 500 | 20 / 0 | 1 | 4 | 45 | `ok`, `missing=0` |
| `vanilla-eager-1024-size20` | 2000 | 20 / 0 | 1 | 4 | 182 | `ok`, `missing=0` |
| `vanilla-eager-1024-size20` | 5000 | 20 / 0 | 3 | 12 | 507 | `ok`, `missing=0` |
| `vanilla-eager-1024-size20` | 9000 | 20 / 0 | 4 | 16 | 916 | `ok`, `missing=0` |
| `vanilla-eager-1024-size20` | 20000 | 20 / 0 | 9 | 36 | 2252 | `ok`, `missing=0` |
| `vanilla-eager-1024-size128-border2` | 200 | 128 / 2 | 3 | 12 | 262 | `ok`, `missing=0` |
| `vanilla-eager-1024-size128-border2` | 600 | 128 / 2 | 10 | 40 | 610 | `ok`, `missing=0` |
| `vanilla-eager-1024-size128-border2` | 1200 | 128 / 2 | 19 | 76 | 1168 | `ok`, `missing=0` |
| `vanilla-incremental-size40-cache-created-before-new-page` | Cache first, then new page (dynamic CJK) | 40 / 0 | 1 → 2 | — | 178 | `result=reached`, `cacheAddAfterNewPage=ok` |
| `sheep-fontfix-composite-lazy-after-cache-created` | Request 2000 CJK glyphs on an already created cache | Actual game UI font | 1 → 1 (256 page slots reserved) | — | 180 | `cacheAfterNewPages=ok` |

Note: libGDX 1.10.0's `BitmapFontCache.addToCache` automatically rebuilds the `pageVertices` / `pageIdx` / `pageGlyphIndices` arrays when `regions.size` grows, so **the original incremental cache crash did not reproduce in this version** (`cacheAddAfterNewPage=ok`). This mod still reserves 256 page slots before constructing `BitmapFont` + uses render-thread `syncGpu()` to ensure worker-thread glyph requests and subsequent new pages do not cause cache/texture inconsistency; in the stress test all 2000 CJK requests hit existing prewarmed pages (page count 1 → 1), and cache writes worked normally. At high font size (128 + border 2), 1200 characters require 19 pages (76 MiB atlas), which is the main memory risk.

### 4.4 Isolated Xvfb smoke test (did not disturb the user desktop; terminated)

Before the user requested "do not test by launching the game in any way", the game was launched once under isolated `Xvfb :77` (`LIBGL_ALWAYS_SOFTWARE=1`), reaching only the loading screen:

- The log showed normal initialization, 3 mods, font prewarming, input wrapper, encoding probe (`ACTIVE`), `Game ready (mods active=3, mixin configs=3)`, and subsequent creation of 8 UI/army/border fonts (no `ERROR` in the log);
- In the screenshot (`Loading Cities` screen), the Chinese loading tip `咕咕叫的不一定是鸽子..` rendered normally with no tofu boxes;
- After receiving the user's request, all related processes (game, Wine, Xvfb) were terminated immediately; the main menu/map was not entered, and this was not counted in the full acceptance conclusion.

---

## 5. Outstanding / limited items and reasons

| Item | Status | Notes |
|---|---|---|
| Real-game run on 2026-12-19 Steam build (`game.jar`) | **Not run** | Offline bytecode contract tests passed (all target classes/fields/methods exist with matching descriptors), and `mod.json` declares support; because the user prohibited game launch testing in any form, no runtime acceptance was performed. The loader in the older `Age_of_History_3_steam/sheep-mod` has an earlier hash (`1b0783…`), and this mod is not installed there; for future real-game testing, update the loader and mod first. |
| 2024-10-21 build | **Not verified** | Binary not present locally (`/home/sheep_mc/CWR历史时代3/aoh3.exe` does not exist; `CWR_AoH3/aoh3.exe` has the same SHA-256 as 2024-10-25). `GameContractTest` contract checks cover the other two available builds. |
| Actual naming box IME input + `Ctrl+V` UI interaction | **Manual acceptance not completed** | Code paths implemented, paste sanitization has 4 unit tests, and `AA_Game.initInput` / `Keyboard$Keyboard_Action` passed bytecode contracts; the isolated Xvfb smoke test only reached the loading screen. |
| Visual inspection of actual map country name rendering (missing glyphs/offset) | **Manual acceptance not completed** | Map border font was created successfully (`fixedAdvance=128`, 133 prewarmed glyphs, 36 ms), and the `Civilization.setCivName` hook and `prewarmMapName` logic passed bytecode contracts; no actual in-match screenshot confirmation was performed. |
| Reproduction of original incremental cache bug | **Not reproduced** | libGDX 1.10.0 `BitmapFontCache.addToCache` already includes page array expansion logic, see section 4.3; this mod's reserved-page/GPU-sync design does not depend on reproducing that bug. |

---

## 6. Follow-up manual acceptance checklist (when the user runs the game)

1. Before launching, confirm `check-mod`/`preflight`/`doctor` all report `OK`; `latest.log` should contain `Game ready (mods active=3, mixin configs=3)`, `input wrapper installed`, and `FileHandle.readString auto-encoding probe: ACTIVE`.
2. Enter the main menu/scenario selection and confirm Chinese UI text has no boxes or misalignment.
3. Enter the map and observe country names: Chinese country names should be complete and centered without horizontal offsets; also check country names containing Polish/Lithuanian and other Latin Extended letters.
4. When creating/renaming a country or city: switch to a Chinese IME and type Han characters (such as `大汉`), and try `Ctrl+V` pasting `大汉 帝国` / text with line breaks / very long text (should be normalized and truncated to 128 characters); confirm the naming box and map labels display correctly.
5. After exiting, inspect `sheep-mod/.sheep/config/sheep.fontfix/report.json`: `missingCount` should be 0 (if Chinese glyphs are missing, attach the `missing` list and logs); compare `fallbackHits`.
6. On the 2026-12-19 Steam build, first update the loader (legacy environments use `sheep-agent-0.9.0-overlay-fix.jar`; new environments use 0.9.3+) and install `sheep-fontfix-0.1.0.jar` + `zh-cn-xuanxing-v2.34`, then repeat steps 1–5.

---

## 7. Evidence files

| File | Description |
|---|---|
| `reports/scan-game-and-translation.md` / `.en.md` / `.json` | Latest FontScan offline scan report (9856 sources, 9125 required BMP, 0 missing Chinese, 53 non-Chinese, 0 astral) |
| `reports/runtime-2024-10-25/game-2024-10-25-stress.log` | Full run log for the 2024-10-25 build (including stress experiment, font loading, probes, shutdown) |
| `reports/runtime-2024-10-25/report.json` | Diagnostic report written on exit of the same run (`missingCount: 0`, etc.) |
| `reports/runtime-2024-10-25/stress-report.json` | `AtlasRepro` stress experiment JSON from the same run |
| `ACCEPTANCE.en.md` (this file) | Acceptance record and limitations |
| `target/surefire-reports/` (build output, not packaged in source zip) | Results of the 16 unit tests (reproducible by rebuilding) |
