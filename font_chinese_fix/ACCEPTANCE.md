[中文](ACCEPTANCE.md) | [English](ACCEPTANCE.en.md)

# Sheep FontFix 验收测试记录

- 记录日期：2026-12-27
- 被测模组：`sheep.fontfix` 0.1.0（`sheep-fontfix-0.1.0.jar`，Java 8 字节码）
- 加载器：`sheep-loader` 0.9.0 / API 0.9.0（`sheep-mod/.sheep/loader/sheep-agent.jar`，含 `OverlayEngine.affects` 修复，SHA-256 `605c4081aabfb7963de918c3f9e9aac01680903cbd444e4b75cfbde1ae5a7077`）
- 并行启用的其他模组：`xuanxing.zh_cn` 2.34.0（玄星汉化 v2.34 转换的数据模组）
- 说明：根据用户要求，**不再以任何方式启动游戏进行测试**。本记录中的运行时数据来自该要求之前已完成的一轮完整运行（2024-10-25 构建，03:06–03:07）及更早的初始化/加载界面验证；之后只进行了不启动游戏的离线构建、单元测试、字节码契约检查与扫描。05:57 的隔离 `Xvfb` 冒烟启动仅显示到加载界面即在收到要求后立即终止，不计入完整运行时验收。

---

## 1. 离线构建与单元测试

命令：

```bash
cd sheep-mods/font_chinese_fix
mvn -q clean test
```

结果：**16 个测试全部通过**（0 失败 / 0 错误 / 0 跳过），`exit=0`。

| 测试类 | 通过数 | 验证内容 |
|---|---:|---|
| `sheep.fontfix.core.TextEncodingTest` | 4 | UTF-8 BOM、严格 UTF-8、GBK/GB18030 中文、ASCII 字节识别 |
| `sheep.fontfix.core.PropertiesScannerTest` | 2 | LF/CRLF/BOM、重复 key、libGDX 续行合并、`#`/`!` 注释、`:` 分隔符 |
| `sheep.fontfix.core.FontCoverageTest` | 5 | 内置字体覆盖全部 BMP CJK Unified + Ext A；汉化包边界字符；GB2312 矩阵抽样（CJK Unified 部分）；拉丁扩展需要游戏 Roboto 回退；内置字体 cmap 条目 >30000（实测 30890–30928） |
| `sheep.fontfix.core.PasteSupportTest` | 4 | 中文粘贴与空白规范化、去除首尾空格；代理对（辅助平面）丢弃；长文本截断到 128 字符；纯控制字符 → 空串；`null` → 空串 |
| `sheep.fontfix.GameContractTest` | 1 | 离线 ASM 字节码契约校验（不加载类、不启动游戏）：`[GameContractTest] verified builds=2, not available=[/home/sheep_mc/CWR历史时代3/aoh3.exe]` |

`GameContractTest` 校验的构建：

| 构建 | 文件 | SHA-256 | 结果 |
|---|---|---|---|
| 2024-10-25 | `/home/sheep_mc/aoh3-system/aoh3.exe` | `7621b2a7874c507d5e1bd86ef0ff3edf017222e94e33fcd0eb37b94bbec5fecc` | 通过 |
| 2026-12-19 Steam | `/home/sheep_mc/aoh3-system/Age_of_History_3_steam/game.jar` | `d27fbd4db0c335be1e3ae532d06f1483984f22a9538c735b2d84f4773b5c496d` | 通过 |
| 2024-10-21 | 本地不存在（可执行文件路径检查 / 可选环境变量 `SHEEP_AOH3_20241021`） | — | **未验证**（本地无此二进制） |

校验覆盖：`Renderer` 的 `fontMain` / `fontMainSize` / `fontArmy_GlyphLayout` / `fontBorder` / `fontBorderSize` 字段与 `loadFont` / `loadFontArmy_GlyphLayout` / `loadFontBorder` / `clearFonts` 方法；`Civilization.setCivName`；`AA_Game.initInput`；`Keyboard` / `Keyboard$Keyboard_Action`；`Game` / `SettingsManager` / `FileManager` 反射桥字段（含 2024 构建的 `FONT_BORDER_WIDTH_OF_BORDER` 与 2026 构建的 `FONT_BORDER_WIDTH_OF_BORDER2` 兼容）；libGDX 1.10.0 的 `FileHandle` / `I18NBundle` / `FreeTypeFontGenerator` / `PixmapPacker` / `BitmapFontCache` 相关字段与方法签名。

Java 8 兼容：`sheep/fontfix/FontFix.class` 字节码版本 `major=52, minor=0`；在游戏自带 JRE 1.8.0_191 中完成运行时验证（见第 4 节）。

---

## 2. 字符集与字体覆盖扫描（离线）

命令（最终报告）：

```bash
java -jar sheep-mods/font_chinese_fix/target/sheep-fontfix-0.1.0.jar scan \
  --game-dir /home/sheep_mc/aoh3-system \
  --extra "/home/sheep_mc/Downloads/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip" \
  --lang cn_sp,cn_tr --include-map \
  --out sheep-mods/font_chinese_fix/reports/scan-game-and-translation.md \
  --json sheep-mods/font_chinese_fix/reports/scan-game-and-translation.json
```

结果摘要（`reports/scan-game-and-translation.md` / `.en.md` / `.json`）：

| 指标 | 数值 |
|---|---:|
| 扫描来源数 | 9856（语言 Bundle 7 个、游戏数据 5148 个、汉化 zip 内 4701 个左右） |
| 目标语言 | `cn_sp`, `cn_tr` |
| 必需 BMP 字符数（去重） | 9125 |
| 内置回退链缺字数（总计） | 53 |
| 其中中文相关（CJK / Ext A / 全角 / 中文标点） | **0** |
| 其中其他文字（拉丁扩展、西里尔、组合符号、零宽控制符） | 53 |
| 辅助平面（Ext B+，libGDX `char` 不支持）码点数 | 0 |

53 个非中文缺失码点（由运行时游戏自带 `Roboto-*.ttf` / `EBGaramond-ExtraBold.ttf` 末级回退兜底）：

```
ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹźŻżŽžȘșțə̦̱Ӏ‌‎
```

对应码点：`U+0104 U+0105 U+0106 U+0107 U+010B U+010C U+010D U+010F U+0116 U+0117 U+0118 U+0119 U+011F U+0121 U+0130 U+0131 U+0139 U+013A U+013E U+0141 U+0142 U+0150 U+0151 U+0154 U+0155 U+0158 U+0159 U+015A U+015B U+015E U+015F U+0160 U+0161 U+0162 U+0163 U+0165 U+016E U+016F U+0179 U+017A U+017B U+017C U+017D U+017E U+0218 U+0219 U+021B U+0259 U+0326 U+0331 U+04C0 U+200C U+200E`。

内置字体逐项：`NotoSansSC-Regular.otf` cmap 30890 条，缺 53；`NotoSansSC-Bold.otf` 30890 条，缺 53；`NotoSerifSC-Bold.otf` 30928 条，缺 53。

> 与此前未含 `--include-map` 的扫描对比：来源数 6072 → 9856，必需 BMP 字符仍为 9125，中文缺失仍为 0，说明新增地图文本没有引入新的缺字。

---

## 3. 静态 / 合规检查

| 检查 | 结果 |
|---|---|
| jar 内容审计 | 共 54 个条目：仅 `sheep/fontfix/**` 自有类、3 个 Noto 字体、2 个 OFL 许可证、`mod.json`、2 个 mixin 配置与 `META-INF/MANIFEST.MF`；`aoc/` 游戏类 0 个、`com/badlogic/` 类 0 个、`org/spongepowered/` 类 0 个、非 `sheep/` 类 0 个 |
| Finality Framework | 无任何代码/API 引用（全源码独立实现，仅依赖 sheep-loader API、libGDX 与 Sponge Mixin 注解） |
| `class` 文件版本 | `major=52`（Java 8） |
| `check-mod sheep-fontfix.jar --game-dir …` | `package: jar, code=true, mixins=2`；`resources: 0 overlay candidate(s)`；`context: active in current sheep-mod load order`；`Result: OK` |
| `preflight --game-dir …` | `Adapter: aoh3-win32-20241025`；`Mods enabled: 3`；`Overlay targets: 915 (patch=0, language=3)`；`Result: OK` |
| `sheep-doctor.sh` | `loader 0.9.0`；`verified 19 installed file(s)`；`mods discovered (direct children): 3`；`mod resolver: 3 enabled, 0 problem(s)`；`Result: OK` |
| 游戏原始文件 | 未修改：`aoh3.exe` SHA-256 `7621b2a7…` 与安装时记录的哈希一致；Steam `game.jar` SHA-256 `d27fbd4d…` 与 `Age_of_History_3_steam/sheep-mod/.sheep/state.json` 一致 |
| 内置字体/许可证 | 3 个字体与 2 个 OFL 1.1 全文（SHA-256 见 `THIRD-PARTY-NOTICES.md`） |
| 翻译模组覆盖修复 | `OverlayEngineTest` 单测通过（覆盖无扩展名基础句柄 `rel + "."` / `rel + "_"` 的判断）；加载器代理 jar 已部署至 `sheep-mod/.sheep/loader/` 并由 `manifest.sha256` 校验通过 |

---

## 4. 运行时验收记录 — 2024-10-25 构建（`aoh3.exe`）

> 该轮运行发生在 2026-12-27 03:06:42–03:07:24（用户停止启动游戏之前），启用 `SHEEP_FONTFIX_STRESS=1`，加载 `sheep.api` + `sheep.fontfix` + `xuanxing.zh_cn` 三个模组。原始证据保存于 `reports/runtime-2024-10-25/`：
> - `game-2024-10-25-stress.log`（完整游戏日志）
> - `report.json`（运行期诊断报告，退出时由关闭钩子写入）
> - `stress-report.json`（`AtlasRepro` 压力实验）

环境：Wine 下 Windows JRE `1.8.0_191`，`defaultCharset=windows-1252`；加载器 0.9.0；3 个模组启用、3 个 Mixin 配置。

### 4.1 关键日志（已保存日志原文摘录）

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
…（共 9 个字体，含 4 个 size=18 UI、1 个 size=17 UI、1 个 size=15 UI、1 个 army size=17、1 个 border）
[03:07:09.982] [fontfix] font border '方正粗楷简体.ttf' size=128 primary=game:方正粗楷简体.ttf glyphs=133 pages=1 pageSize=2048 fallback=0 timeMs=36
[03:07:24.044] Game dispose: loader shutting down
```

日志中无 `Exception`、无 `ERROR`、无 `missing glyph` 警告。

### 4.2 诊断报告 `report.json`

| 指标 | 结果 |
|---|---:|
| `missingCount` | **0**（运行期无缺失字形） |
| `fallbackHits` | `game:Roboto-Bold.ttf: 46`，`bundled:NotoSerifSC-Bold.otf: 36`，`game:EBGaramond-ExtraBold.ttf: 19` |
| 字体实例数 | 9 |
| UI/军队字体（8 个） | 主字体均为 `game:SourceHanSerifSC-SemiBold.otf`；`glyphs=2821`（预热后创建时快照）；页数均为 1；页大小：`size 6` 为 1024，其余 15–18 为 2048；单字体创建耗时 237–2140 ms（`size 6` 首次 2140 ms，其余 237–284 ms） |
| 地图描边字体（1 个） | `requested=方正粗楷简体.ttf`，`primary=game:方正粗楷简体.ttf`，size 128，`glyphs=133`，`pages=1`，`pageSize=2048`，`fixedWidth=true`，`fixedAdvance=128`，`timeMs=36` |
| 扫描摘要 | `language=cn_sp, filesRead=7, missingFiles=2, uniqueChars=2821, duplicateKeys=418, continuations=6, encodings={UTF-8=7}` |
| `uptimeMs` | 27688 |

验收要点对应：

- **中文全量覆盖**：本轮汉化语言包唯一字符 2821 全部预热；运行期缺字 0。
- **内置字库缺字回退**：日志标明 `fallback=3`，`report.json` 的 `fallbackHits` 证明内置 Noto Serif 与游戏自带 Roboto/EBGaramond 回退路径均有实际命中。
- **地图国名/边框字体**：`loadFontBorder` 钩子成功创建固定字宽（`fixedAdvance=128`）的描边字体，133 个预热字形（含 ASCII 可打印、中文标点、全角空格与固定宽度参考字“国”），36 ms 完成。
- **输入与编码**：输入处理器包装成功；编码探针 `ACTIVE`；游戏自带的随机名文件 `game/randomNames/names/abbr.txt` 在 `windows-1252` 默认字符集下仍读出 `迈松;拉贾布;穆德里克;`（`hasCjk=true`）。

### 4.3 压力诊断 `stress-report.json`（`SHEEP_FONTFIX_STRESS=1`）

| 场景 | 字符数 | 字号/描边 | 页数（1024²） | 图集 MiB | 耗时 ms | 结果 |
|---|---:|---|---:|---:|---:|---|
| `vanilla-eager-1024-size20` | 500 | 20 / 0 | 1 | 4 | 45 | 正常（`missing=0`） |
| `vanilla-eager-1024-size20` | 2000 | 20 / 0 | 1 | 4 | 182 | 正常（`missing=0`） |
| `vanilla-eager-1024-size20` | 5000 | 20 / 0 | 3 | 12 | 507 | 正常（`missing=0`） |
| `vanilla-eager-1024-size20` | 9000 | 20 / 0 | 4 | 16 | 916 | 正常（`missing=0`） |
| `vanilla-eager-1024-size20` | 20000 | 20 / 0 | 9 | 36 | 2252 | 正常（`missing=0`） |
| `vanilla-eager-1024-size128-border2` | 200 | 128 / 2 | 3 | 12 | 262 | 正常（`missing=0`） |
| `vanilla-eager-1024-size128-border2` | 600 | 128 / 2 | 10 | 40 | 610 | 正常（`missing=0`） |
| `vanilla-eager-1024-size128-border2` | 1200 | 128 / 2 | 19 | 76 | 1168 | 正常（`missing=0`） |
| `vanilla-incremental-size40-cache-created-before-new-page` | 先缓存后新页（动态 CJK） | 40 / 0 | 1 → 2 | — | 178 | `result=reached`，`cacheAddAfterNewPage=ok` |
| `sheep-fontfix-composite-lazy-after-cache-created` | 在已创建的缓存上请求 2000 个 CJK 字形 | 实际游戏 UI 字体 | 1 → 1（预留 256 页槽） | — | 180 | `cacheAfterNewPages=ok` |

说明：libGDX 1.10.0 的 `BitmapFontCache.addToCache` 在 `regions.size` 增长时会自动重建 `pageVertices` / `pageIdx` / `pageGlyphIndices` 数组，因此**原版增量缓存崩溃未在该版本复现**（`cacheAddAfterNewPage=ok`）。本模组仍通过构造 `BitmapFont` 前预留 256 个页槽 + 渲染线程 `syncGpu()` 保证工作线程字形请求和后续新页不会造成缓存/纹理不一致；压测中 2000 个 CJK 请求全部命中已有预热页（页数 1 → 1），缓存写入正常。高字号（128 + 描边 2）下 1200 字需 19 页（76 MiB 图集），是主要内存风险点。

### 4.4 隔离 Xvfb 冒烟（不干扰用户桌面；已终止）

在用户提出“不要用任何启动游戏的方式测试”之前，曾用隔离 `Xvfb :77`（`LIBGL_ALWAYS_SOFTWARE=1`）启动过一次，仅进行到加载界面：

- 日志显示初始化、3 个模组、字体预热、输入包装、编码探针（`ACTIVE`）、`Game ready (mods active=3, mixin configs=3)` 及后续 8 个 UI/军队/边框字体创建均正常（日志无 `ERROR`）；
- 截图（`Loading Cities` 界面）中中文加载提示“咕咕叫的不一定是鸽子..”正常渲染，无豆腐块；
- 收到用户要求后立即终止全部相关进程（游戏、Wine、Xvfb），未进入主菜单/地图，也未计入完整验收结论。

---

## 5. 未完成 / 受限项与原因

| 项目 | 状态 | 说明 |
|---|---|---|
| 2026-12-19 Steam 构建（`game.jar`）实机运行 | **未运行** | 离线字节码契约测试通过（全部目标类/字段/方法存在且描述符一致），`mod.json` 声明支持；因用户禁止任何方式的游戏启动测试，未做运行时验收。旧版 `Age_of_History_3_steam/sheep-mod` 中的加载器为更早哈希（`1b0783…`），且未安装本模组；如将来实机测试，需先更新加载器与模组。 |
| 2024-10-21 构建 | **未验证** | 本地不存在该二进制（`/home/sheep_mc/CWR历史时代3/aoh3.exe` 不存在；`CWR_AoH3/aoh3.exe` 与 2024-10-25 为同一 SHA-256）。`GameContractTest` 的契约检查覆盖另外两个可用构建。 |
| 命名框输入法实际输入 + `Ctrl+V` 界面交互 | **未完成人工验收** | 代码路径已实现，粘贴清洗逻辑有 4 个单元测试，`AA_Game.initInput` / `Keyboard$Keyboard_Action` 已通过字节码契约；隔离 Xvfb 冒烟只到加载界面。 |
| 地图国名实际渲染目视检查（缺字/偏移） | **未完成人工验收** | 地图描边字体成功创建（`fixedAdvance=128`、133 个预热字形、36 ms），`Civilization.setCivName` 钩子与 `prewarmMapName` 逻辑通过字节码契约；未进入实际对局截图确认。 |
| 原版增量缓存缺陷复现 | **未复现** | libGDX 1.10.0 `BitmapFontCache.addToCache` 已包含页数组扩容逻辑，见 4.3 节；本模组的预留页/GPU 同步设计不依赖复现该缺陷。 |

---

## 6. 后续人工验收清单（用户自行运行游戏时）

1. 启动前确认 `check-mod`/`preflight`/`doctor` 全部 `OK`，`latest.log` 中应出现 `Game ready (mods active=3, mixin configs=3)`、`input wrapper installed`、`FileHandle.readString auto-encoding probe: ACTIVE`。
2. 进入主菜单/选择剧本，确认界面中文无方块、无错位。
3. 进入地图，观察各国国名：中文国名完整、居中无横向偏移；同时检查带有波兰语/立陶宛语等拉丁扩展字母的国名。
4. 新建/重命名国家或城市时：切换中文输入法输入汉字（如“大汉”）、并尝试 `Ctrl+V` 粘贴 `大汉 帝国` / 含换行文本 / 超长文本（应规范化并截断到 128 字符）；确认命名框与地图标签显示正确。
5. 退出后查看 `sheep-mod/.sheep/config/sheep.fontfix/report.json`：`missingCount` 应为 0（若出现中文缺字请附 `missing` 列表与日志）；对比 `fallbackHits`。
6. 在 2026-12-19 Steam 构建上先更新加载器（旧环境使用 `sheep-agent-0.9.0-overlay-fix.jar`；新环境使用 0.9.3 及以上）并安装 `sheep-fontfix-0.1.0.jar` + `zh-cn-xuanxing-v2.34`，重复步骤 1–5。

---

## 7. 证据文件

| 文件 | 说明 |
|---|---|
| `reports/scan-game-and-translation.md` / `.en.md` / `.json` | FontScan 最新离线扫描报告（9856 来源，9125 必需 BMP，缺失中文 0，非中文 53，辅助平面 0） |
| `reports/runtime-2024-10-25/game-2024-10-25-stress.log` | 2024-10-25 构建完整运行日志（含压力实验、字体加载、探针、关闭） |
| `reports/runtime-2024-10-25/report.json` | 同轮运行退出时写出的诊断报告（`missingCount: 0` 等） |
| `reports/runtime-2024-10-25/stress-report.json` | 同轮 `AtlasRepro` 压力实验 JSON |
| `ACCEPTANCE.md`（本文件） | 验收记录与限制 |
| `target/surefire-reports/`（构建产物，不随源码 zip 打包） | 16 个单元测试结果（重新构建可复现） |
