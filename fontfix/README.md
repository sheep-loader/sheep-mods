# Sheep FontFix — 中文字体 / 字库修复 mod

**mod id：** `sheep.fontfix`　**版本：** `0.1.0`　**loader API：** `^0.9.0`　**包：** `sheep-fontfix-0.1.0.jar`

独立实现的中文字体与字符集修复 mod：让《Age of History 3》在任意语言包、地图国名、随机人名、中文命名输入与不同文本编码下都能正确显示简体中文，并修复字库缺字、地图标签偏移、懒加载图集分页等问题。不修改任何游戏文件，不复制游戏字体/类/资源，不使用 Finality Framework 代码。

- 验收记录与限制：[`ACCEPTANCE.md`](ACCEPTANCE.md)
- 第三方字体与许可：[`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md)
- 字符集扫描报告：[`reports/scan-game-and-translation.md`](reports/scan-game-and-translation.md)

---

## 1. 功能概览

| 需求 | 实现 |
|---|---|
| 中文全量覆盖（语言包、地图名、随机人名） | 启动时 `Prewarm` 扫描当前语言及 `cn_sp` / `cn_tr` 的 `Bundle*.properties` 中实际显示的文本（排除 `charset` / `charset2` 字形清单），预热唯一字符；未预热的字符仍可按需懒生成。当前汉化+地图+随机名扫描共 9125 个 BMP 字符，中文相关缺失 **0**。 |
| 字体有字但游戏缺字 / 豆腐块 | 主字体（游戏当前为语言/其他 mod 选择的字体，按 `Renderer.loadFont*` 参数）→ 内置 OFL Noto Sans/Serif SC 回退链 →（仅 UI）游戏自带 `Roboto-Regular/Bold.ttf` →（仅地图描边字体）`EBGaramond-ExtraBold.ttf`。所有回退都在同一 `BitmapFont` 图集内完成，不依赖游戏原版增量 FreeType 路径。 |
| 地图国名缺字 / 位置偏移 | `Civilization.setCivName` 返回时对国名逐字符预热，避免地图首帧卡顿与漏字；`loadFontBorder` 使用固定字宽（`fixedAdvance`，与描边字号匹配）和 `FONT_BORDER_SIZE` / 颜色 / 描边宽度，思源宋体 Bold 作为中文回退，`EBGaramond-ExtraBold.ttf` 兜底拉丁扩展字符。 |
| 中文命名、IME、粘贴 | `PasteSupport` 包装游戏 `InputProcessor`：保留原有 `keyTyped`（IME 提交的汉字可正常进入命名框），新增 `Ctrl+V` 从系统剪贴板粘贴到命名框（调用 `Keyboard_Keyboard_Action.actionType`）；粘贴文本会规范化换行/控制字符为空格、去掉首尾空白、丢弃 BMP 之外的代理对、上限 128 字符。 |
| 编码兼容（UTF-8 / GBK） | `TextEncoding` 按 BOM → 严格 UTF-8 → GB18030（要求含 CJK）→ 平台默认字符集 的顺序自动解码。可选 Mixin `FileHandleEncodingMixin` 重写 libGDX `FileHandle.readString()` / `readString(null)`，让游戏自身读取随机人名等文本也走自动检测；每次启动写入 GB18030 探针文件回读并在日志报告 `ACTIVE` / `INACTIVE`。 |
| 懒加载图集、分页与缓存 | `LazyCompositeFontData` 基于 `PixmapPacker.SkylineStrategy`，页大小按预热规模自动选 512–2048；预留 `RESERVED_PAGES = 256` 个 `TextureRegion` 页槽后才构造 `BitmapFont`，新页不会使 `BitmapFontCache` / 字体页数组失效；CPU 侧字形打包与 GPU 纹理上传分离——工作线程（城市/国名宽度测量）只填 CPU pixmap 并得到最终 UV/度量，`ManagedBitmapFont` 在 `draw` / `getCache` 时于渲染线程 `syncGpu()`；超出页容量会记录警告。 |
| 诊断与扫描工具 | 运行日志记录 `[fontfix] scan:`、每个字体的角色/主字体/字形数/页数/页大小/耗时、回退命中计数、编码探针、随机名解码样例；退出时（及首次字体构建时）写 `<configdir>/report.json`（缺失字形、回退命中、字体统计、扫描摘要、运行时长）。离线 `FontScan` CLI 可扫描游戏目录、汉化 zip/目录、自定义字体，检测缺失字符、中文/非中文分类、辅助平面码点，输出 Markdown + JSON。 |
| 兼容性与合规 | Java 8 字节码（class major 52）；针对 `aoh3.exe` 2024-10-25、`game.jar` 2026-12-19 做了离线字节码契约测试；`mod.json` 同时声明 `aoh3-win32-20241021` / `20241025` / `20261219`。jar 仅含自身 `sheep/fontfix` 类、3 个 OFL Noto 字体及许可证、`mod.json` 与混入配置，无游戏类/资源/字体，无 Finality Framework 代码。 |

---

## 2. 安装与卸载

发布产物通过 [GitHub Releases](https://github.com/sheep-loader/sheep-mods/releases/latest) 分发（`sheep-fontfix-0.1.0.jar` 及 `.sha256`）；本地打包输出位于 `sheep-mods/release/`（不提交到 git）。

### 安装到 sheep-mod

先从 Releases 下载 `sheep-fontfix-0.1.0.jar`（及 `.sha256`）到任意目录（下文用 `downloads/` 表示）。任选其一（在游戏根目录执行，路径按实际调整）：

```bash
# 方式 A：用 sheep 安装器（推荐）
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod \
  downloads/sheep-fontfix-0.1.0.jar --game-dir /path/to/aoh3

# 方式 B：直接复制（文件名为 sheep-fontfix.jar 或任意 .jar）
cp downloads/sheep-fontfix-0.1.0.jar sheep-mod/sheep-fontfix.jar
```

校验：

```bash
java -jar sheep-mod/.sheep/bin/sheep-cli.jar check-mod sheep-mod/sheep-fontfix.jar --game-dir /path/to/aoh3
java -jar sheep-mod/.sheep/bin/sheep-cli.jar preflight --game-dir /path/to/aoh3
bash sheep-mod/.sheep/bin/sheep-doctor.sh
```

期望看到：`context: active in current sheep-mod load order`、`Result: OK`、`Mods enabled: 3`（至少含 `sheep.api`、`sheep.fontfix`）。

### 与汉化包一起使用

本仓库的汉化 mod `zh-cn-xuanxing-v2.34` 使用 `lang/` 合并通道安装 3 个翻译文件。libGDX `I18NBundle` 会先打开无扩展名的 `game/languages/Bundle` 再查同级 `Bundle_cn_sp.properties`，因此使用了一个已包含 `OverlayEngine.affects()` 修复的 loader 0.9.0：

- 部署中的 loader：`sheep-mod/.sheep/loader/sheep-agent.jar`，SHA-256 `605c4081aabfb7963de918c3f9e9aac01680903cbd444e4b75cfbde1ae5a7077`；
- 补丁源码：`sheep-loader/sheep-core/src/main/java/sheep/loader/fs/OverlayEngine.java`（扩展名缺失的基础路径若存在 `rel + "."` 或 `rel + "_"` 的覆盖目标，则包装该句柄）；
- 历史兼容资产：`sheep-agent-0.9.0-overlay-fix.jar`（已随 [v2026.12.27 Release](https://github.com/sheep-loader/sheep-mods/releases/tag/v2026.12.27) 发布；新环境请直接使用 loader 0.9.3+，已包含该修复）。

推荐加载顺序（loader 自动按依赖排序）：

```
sheep.api@0.9.0 [init] -> sheep.fontfix@0.1.0 [init] -> xuanxing.zh_cn@2.34.0 [data]
```

### 卸载

删除 `sheep-mod/sheep-fontfix.jar` 即可；可选删除其运行期配置/缓存目录：

```
sheep-mod/.sheep/config/sheep.fontfix/
```

不会改动 `aoh3.exe`、`game.jar`、`jre/`、`game/`、`gfx/`、`ui/`、`audio/`、`map/`、`mods/` 中的任何原始文件。

---

## 3. 兼容性

| 项目 | 状态 |
|---|---|
| Java 运行时 | 游戏自带 JRE 1.8.0_191（Windows / Wine）实测；class 文件版本 52（Java 8 目标） |
| 游戏构建 2024-10-25（`aoh3.exe`，SHA-256 `7621b2a7874c507d5e1bd86ef0ff3edf017222e94e33fcd0eb37b94bbec5fecc`） | 运行时已实测（2026-12-27 03:06 运行，见 [`ACCEPTANCE.md`](ACCEPTANCE.md) 与 `reports/runtime-2024-10-25/`） |
| 游戏构建 2026-12-19（Steam `game.jar`，SHA-256 `d27fbd4db0c335be1e3ae532d06f1483984f22a9538c735b2d84f4773b5c496d`） | 离线字节码契约测试通过；按用户要求未再进行游戏启动实测 |
| 游戏构建 2024-10-21 | `mod.json` 声明支持；本地无该版本二进制，未离线/运行时实测；与 2024-10-25 共用同一组类/字段/方法契约（`GameContractTest` 在 2024-10-25 与 2026-12-19 上校验通过） |
| libGDX | 1.10.0（`gdx` / `gdx-freetype`，与游戏一致；编译期 `provided`） |
| sheep-loader | 0.9.0 / API 0.9.0（含上文 `OverlayEngine` 覆盖修复） |
| 其他语言 / 汉化 / 地图 mod | 作为主字体来源被 `Renderer` 钩子捕获，不会被本 mod 覆盖文件；`xuanxing.zh_cn` 2.34.0 联调通过 |
| 不兼容/限制 | 不支持 UTF-16 辅助平面字符（见第 7 节）；无 32 位或移动端加载器实测 |

---

## 4. 配置

配置文件位置（首次运行自动创建目录）：

```
sheep-mod/.sheep/config/sheep.fontfix/config.properties
```

所有字段均可省略，默认值如下：

```properties
# 启动时扫描当前语言包并预热显示字符（默认 true）。
# 设为 false 可缩短启动，但首次出现新字形时会按需生成，可能带来瞬时卡顿。
prewarm=true

# 在日志中打印字体统计与缺字警告（默认 true）。
verbose=true
```

其他生成文件：

| 路径 | 内容 |
|---|---|
| `sheep-mod/.sheep/config/sheep.fontfix/fonts/*.otf` | 从 mod jar 解压的内置 Noto 字体（按 SHA-256 校验，不一致时自动替换） |
| `sheep-mod/.sheep/config/sheep.fontfix/report.json` | 运行期诊断报告（字体统计、缺字列表、回退命中、扫描摘要） |
| `sheep-mod/.sheep/config/sheep.fontfix/encoding-probe.txt` | 编码 Mixin 自检探针（GB18030 编码的“中文编码探测”） |
| `sheep-mod/.sheep/config/sheep.fontfix/stress-report.json` | 仅设置 `SHEEP_FONTFIX_STRESS=1` 或 `-Dsheep.fontfix.stress=1` 时由 `AtlasRepro` 生成 |

---

## 5. 诊断与离线扫描

### 运行日志关键字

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

日志位置：`sheep-mod/.sheep/logs/latest.log`。

### `FontScan` 离线扫描工具

`sheep-fontfix-0.1.0.jar` 同时是可执行 jar（`Main-Class: sheep.fontfix.tools.FontScan`）：

```bash
java -jar downloads/sheep-fontfix-0.1.0.jar scan \
  --game-dir /path/to/aoh3 \
  --extra "/path/to/translation.zip" \
  --lang cn_sp,cn_tr --include-map \
  --out scan.md --json scan.json
```

或使用包装脚本：`bash sheep-mods/fontfix/scripts/font-scan.sh --help`（Windows：`scripts\font-scan.bat`）。

| 参数 | 说明 |
|---|---|
| `--game-dir <dir>` | 游戏根目录（扫描 `game/languages/` 等语言包、`game/randomNames/` 等文本数据；`--include-map` 时也扫 `map/`） |
| `--extra <dir\|zip>` | 追加扫描汉化包 zip 或目录，可重复；能容错社区 zip 中旧式 GBK 文件名 |
| `--lang cn_sp,cn_tr` | 目标语言 Bundle 后缀（默认 `cn_sp,cn_tr`）；`--all-langs` 扫描全部语言 |
| `--no-data` | 不扫描 `game/randomNames/` 等数据文本 |
| `--include-map` | 额外扫描 `map/` 下文本（地图/剧本名称） |
| `--fonts a.otf,b.otf` | 用指定字体替代内置回退链做覆盖判定（默认使用 jar 内 3 个 Noto 字体） |
| `--out <md>` / `--json <json>` | 输出 Markdown / JSON 报告 |
| `--quiet` | 只输出最终报告路径 |

当前仓库报告（`reports/scan-game-and-translation.md` / `.json`，使用独立 Xuanxing v2.34 汉化 zip）：

- 扫描来源：9856
- 必需 BMP 字符：9125
- 内置回退链缺失：53（其中**中文相关 0**，其他文字 53：拉丁扩展/西里尔/组合符号/零宽控制符）
- 辅助平面码点：0

这 53 个非中文字符在运行时由游戏自带 `Roboto` / `EBGaramond` 末级回退覆盖（见 `reports/runtime-2024-10-25/report.json`：`missingCount: 0`，`fallbackHits` 中 `game:Roboto-Bold.ttf: 46`、`game:EBGaramond-ExtraBold.ttf: 19`）。

---

## 6. 构建与测试

### 环境要求

- Maven 3.9+，JDK 8+（`maven-compiler-plugin` 使用 `--release 8`，在本机 JDK 上交叉编译为 Java 8 字节码）；
- 本地 Maven 仓库包含 `com.badlogicgames.gdx:gdx:1.10.0`、`com.badlogicgames.gdx:gdx-freetype:1.10.0`（`provided`）；
- loader 依赖 jar：
  - `sheep-mod/.sheep/loader/sheep-agent.jar`（默认相对 `sheep-mods/fontfix` 的 `../../sheep-mod/...`，即游戏根目录下的 `sheep-mod`）
  - `sheep-mod/.sheep/lib/sponge-mixin-0.15.5.jar`
  - 可通过环境变量 `SHEEP_AGENT_JAR`、`SHEEP_MIXIN_JAR` 覆盖路径。

### 命令

```bash
cd sheep-mods/fontfix

# 编译 + 运行全部单元测试（16 个测试）
mvn test

# 完整构建（clean + 测试 + jar），并复制 jar/.sha256 到 sheep-mods/release/
bash scripts/build.sh

# 同时安装到 ../../sheep-mod/sheep-fontfix.jar
bash scripts/build.sh --install

# 只构建，不跑测试
bash scripts/build.sh --skip-tests

# 打包源码归档 + 校验和（包含 README / 测试 / 报告 / 脚本，不含 target）
bash scripts/package.sh

# 在 sheep-mods 根目录构建全部可复现发布产物（FontFix + 汉化 zip + 8218）
bash ../scripts/package.sh
```

单元测试（`src/test/java`，共 16 个）：

| 测试类 | 数量 | 覆盖 |
|---|---:|---|
| `TextEncodingTest` | 4 | UTF-8 BOM、严格 UTF-8、GBK/GB18030 中文、ASCII 识别 |
| `PropertiesScannerTest` | 2 | LF/CRLF/BOM、重复 key、libGDX 续行、`#`/`!` 注释、`:` 分隔符 |
| `FontCoverageTest` | 5 | 内置字体覆盖 CJK Unified + Ext A、汉化包边界字符、GB2312 矩阵抽样、拉丁扩展需回退、cmap 条目数 |
| `PasteSupportTest` | 4 | 中文粘贴与空白规范化、代理对丢弃、128 字符上限、纯控制字符输入 |
| `GameContractTest` | 1 | 对存在的游戏构建（2024-10-25 `aoh3.exe`、2026-12-19 `game.jar`）做离线字节码契约校验；路径可用 `SHEEP_AOH3_20241025`、`SHEEP_AOH3_20261219`、`SHEEP_AOH3_20241021` 覆盖 |

`GameContractTest` 只读取 jar 的 `.class` 字节码（ASM `ClassReader`），不加载、不启动游戏。默认检查 `aoh3.exe` / `game.jar` 及 `~/aoh3-system/` 下的常见路径；可用上述环境变量显式指定。无本地游戏构建的环境（例如 CI）会自动标记 skipped；本地无 2024-10-21 二进制时会在输出中列为 `not available`。

### 打包产物

`bash scripts/package.sh` 在 `sheep-mods/release/` 生成（该目录被 git 忽略，正式资产由 GitHub Releases 分发）：

- `sheep-fontfix-0.1.0.jar` + `.sha256`（可执行 mod jar）
- `sheep-fontfix-0.1.0-src.zip` + `.sha256`（源码/测试/脚本/文档/报告/字体，可独立重建）
- 本地检测到旧 loader 时附带 `sheep-agent-0.9.0-overlay-fix.jar` + `.sha256`（历史兼容资产）

---

## 7. 已知限制

1. **辅助平面（CJK Ext B+、emoji 等）不支持**：libGDX 1.10 的 `BitmapFont` / `GlyphLayout` 以 UTF-16 `char` 为索引。粘贴路径会丢弃代理对并在日志警告一次；`FontScan` 单独统计 `astral` 码点，当前数据为 0。
2. **内置 Noto SC 子集覆盖 30890–30928 个 BMP 码位，不含 53 个非中文扩展字符**（波兰语/立陶宛语等拉丁扩展、西里尔字母 `Ӏ`、组合符号、零宽方向控制符）。运行时由游戏自带 `Roboto-Regular/Bold.ttf`（UI）和 `EBGaramond-ExtraBold.ttf`（地图描边）末级回退；若某个精简/魔改游戏构建删除了这些字体，则这 53 个字符会记录缺字警告并显示替代字形。中文相关字符在扫描中为 0 缺失。
3. **字形懒生成与纹理内存**：每个字号/角色（ui、army、border）各建一套图集。页大小 512–2048，每页内存约 1–16 MiB；地图描边字体（128 px）最占内存。每个字体预留 256 页槽位；极多不同字符/极端字号组合超过 256 页时会警告并跳过新增字形。`prewarm=false` 时首帧显示新字形可能卡顿。
4. **地图标签风格**：地图描边字体固定字宽，中文回退使用 `NotoSerifSC-Bold.otf`，与原版西文字体/汉化书法字体字形不同；固定字宽导致较宽的西文字符占位由 `fixedAdvance` 统一决定，与游戏原版地图标签排版习惯一致。
5. **编码 Mixin 为可选**：`sheep.fontfix.encoding.mixins.json` 使用 `required:false`、`defaultRequire:0`。若某些加载器在转换器安装前已加载 libGDX `FileHandle`，探针会记录 `INACTIVE`；此时本 mod 自身的读取（预热扫描、字体读取）仍使用 `TextEncoding` 自动解码，但游戏其他路径的 `readString()` 仍按 JVM 默认字符集（本机测试环境为 `windows-1252`）。请查看日志中的探针结果。
6. **运行期验收范围**：2024-10-25 构建完成了完整运行时验收（缺失字形 0，编码探针 ACTIVE，字体/回退链工作正常）；2026-12-19 Steam 构建完成了离线字节码契约检查，但按用户要求未再启动游戏做实机运行；2024-10-21 二进制本地不可得，未实测；命名框 IME / `Ctrl+V` 的实际界面交互与地图国名目视检查未完成人工验收（见 `ACCEPTANCE.md`）。这些项目不影响已完成的离线/单元测试结论，但如需宣称全平台实机通过，应先完成对应人工验收。
7. **`AtlasRepro` 压力实验的结论**：libGDX 1.10.0 的 `BitmapFontCache.addToCache` 在遇到新增页时会自行扩容页数组，因此在压测中**没有复现原版增量缓存崩溃**（`cacheAddAfterNewPage=ok`）；本 mod 的预留 256 页槽位 + 渲染线程 `syncGpu` 是为了在自定义/懒加载字体直接变更 `regions`、以及工作线程场景下仍保持缓存与纹理一致。压测数据见 `reports/runtime-2024-10-25/stress-report.json`。

---

## 8. 故障排查

| 现象 | 检查与处理 |
|---|---|
| 游戏内中文仍是豆腐块 / 原版字体 | 看 `latest.log` 是否有 `[fontfix] init`、`Game ready (mods active=..., mixin configs=...)` 和 `font ...` 行；确认 `check-mod` 显示 `context: active` 且 `preflight` 的 `Mods enabled` 包含 `sheep.fontfix`；确认 loader 为 0.9.0；若看到 `initialization failed` 或 `hook failed`，按堆栈修复或移除其他冲突字体 mod 再试。 |
| 日志出现 `missing glyph U+XXXX` | 若为中文码点，先跑 `FontScan` 检查来源字符是否被内置字体覆盖，并确认 `config/sheep.fontfix/fonts/` 下 3 个字体完整（自动校验替换）；若为非中文拉丁扩展等，检查游戏是否有 `game/fonts/Roboto-*.ttf` / `EBGaramond-ExtraBold.ttf`。缺字会写入 `report.json` 的 `missing` 列表。 |
| 随机人名/文本乱码 | 看日志 `FileHandle.readString auto-encoding probe:`：`ACTIVE` 为正常；`INACTIVE` 表示可选编码 Mixin 未生效（检查 `Registered Mixin config sheep.fontfix.encoding.mixins.json`），或 JVM 默认字符集不是 UTF-8/GBK 且游戏自身读取未走自动检测。`random-name encoding sample` 显示 `hasCjk=true` 表示示例读取正常。 |
| 汉化文本未生效 / 缺 key | 确认已部署包含 `OverlayEngine.affects` 修复的 loader：`sha256sum sheep-mod/.sheep/loader/sheep-agent.jar` 应为 `605c4081…`；`preflight` 应显示 `language=3`。若旧 loader 的 `sha256` 不同，用 `java -jar sheep-mod/.sheep/bin/sheep-cli.jar install --game-dir <dir>` 或复制 `sheep-agent-0.9.0-overlay-fix.jar` 到 `sheep-mod/.sheep/loader/sheep-agent.jar` 并同步 `manifest.sha256`。 |
| 启动变慢 | 首次启动/首次字体加载需预热约 2800 个唯一字符并打包图集（日志中 `timeMs` 可见）；可接受时保持 `prewarm=true`；若更在意启动速度，设置 `prewarm=false`，代价是动态文本首次出现时懒生成。 |
| `Ctrl+V` 粘贴无效 | 仅在命名输入框（`keyboardMode=true`）且 `Ctrl` 按住时生效；剪贴板为空、只有控制字符、或只包含 BMP 之外字符（如 CJK Ext B）时会被清空/跳过；粘贴内容上限 128 字符。 |
| 配置目录不可写 / 字体解压失败 | 确认 `sheep-mod/.sheep/config/sheep.fontfix/` 可写；检查日志 `initialization failed` / `unable to open font face`；确保 `sheep-mod` 不在只读目录。 |
| 想重新收集诊断 | 退出游戏后查看 `sheep-mod/.sheep/config/sheep.fontfix/report.json`；需要压力实验时用 `SHEEP_FONTFIX_STRESS=1` 启动一次，结束后读取 `stress-report.json`。 |

---

## 9. 目录结构

```
sheep-mods/fontfix/
├── pom.xml                     Maven 构建（Java 8 字节码、gdx 1.10.0 provided、JUnit 5）
├── README.md                   本文件
├── ACCEPTANCE.md               验收记录（含未完成项）
├── THIRD-PARTY-NOTICES.md      OFL 字体与第三方声明
├── scripts/
│   ├── build.sh                构建 + 测试 + 复制 release/sheep-fontfix-<ver>.jar + sha256（可选 --install）
│   ├── package.sh              打包 release/（jar、源码 zip、历史兼容 jar（如存在）及 sha256）
│   ├── font-scan.sh/.bat       FontScan 离线扫描包装脚本
├── src/main/resources/
│   ├── mod.json                mod 清单（id sheep.fontfix，game 列表，entrypoint，mixins）
│   ├── sheep.fontfix.mixins.json           必需 Mixin（Renderer/Civilization/AA_Game）
│   ├── sheep.fontfix.encoding.mixins.json  可选 Mixin（FileHandleEncoding，required=false）
│   └── META-INF/sheep-fontfix/
│       ├── fonts/              3 个 OFL Noto 字体（见 THIRD-PARTY-NOTICES.md）
│       └── licenses/           OFL 1.1 全文
├── src/main/java/sheep/fontfix/
│   ├── FontFix.java / FontFixMod.java      入口与门面、配置、编码探针
│   ├── core/                   FontEngine、LazyCompositeFontData、ManagedBitmapFont、FaceSource、
│   │                           GlyphMaker、Prewarm、TextEncoding、PropertiesScanner、Diagnostics、
│   │                           GameBridge、PasteSupport、AtlasRepro、CmapCoverage
│   ├── mixin/                  RendererMixin、CivilizationMixin、AA_GameInputMixin、FileHandleEncodingMixin
│   └── tools/FontScan.java     离线字符集/覆盖扫描 CLI
├── src/test/java/              16 个单元/契约测试
└── reports/
    ├── scan-game-and-translation.md/.json   离线扫描报告
    └── runtime-2024-10-25/                  2024-10-25 构建运行时报告与日志证据
```

---

## 10. 许可与声明

- 本 mod 代码为独立实现，未复制、未依赖 Finality Framework（Team Rainfall）的代码或 API。
- 内置字体为 Noto Sans SC / Noto Serif SC（SIL OFL 1.1），详见 [`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md) 和 `META-INF/sheep-fontfix/licenses/`。
- 不包含任何游戏类、libGDX 类、Sponge Mixin/ASM 类或游戏自带字体/资源。
- 示例与兼容性测试使用的汉化包版权归玄星汉化组所有（CC BY-NC-SA 4.0），见 `sheep-mods/zh-cn-xuanxing-v2.34/.meta/NOTICE.md`。
