# sheep-mods — 基于 sheep-loader 的 Age of History 3 mod 与工具

本目录包含两个可独立安装的 sheep-loader mod、转换/构建脚本、离线字体扫描工具与发布产物：

| 目录 / 文件 | 说明 |
|---|---|
| `zh-cn-xuanxing-v2.34/` | 玄星汉化 v2.34 转换的数据 mod（`xuanxing.zh_cn` 2.34.0）：912 个 `game/` 覆盖文件（按原字节复制）+ 3 个 `lang/` 合并通道语言文件 + `.meta/` 原包元数据与 `NOTICE.md` |
| `8218/` | 8218 彩蛋触发数据 mod（`easter.8218` 1.0.0，仅 `mod.json`；需要 loader 0.9.2） |
| `fontfix/` | 独立实现的中文字体/字库修复 mod（`sheep.fontfix` 0.1.0）：源码、测试、构建脚本、文档与扫描报告；详见 [`fontfix/README.md`](fontfix/README.md) 与 [`fontfix/ACCEPTANCE.md`](fontfix/ACCEPTANCE.md) |
| `tools/build_translation_mod.py` | 从原始汉化 zip 重新生成汉化 mod 目录与 dist zip 的脚本（原包只读，不修改内容） |
| `dist/` | 发布产物与 `.sha256` 校验文件 |

## 发布产物（`dist/`）

| 文件 | SHA-256 | 说明 |
|---|---|---|
| `8218.jar` | `88fe1a4cbad8f57b1e020a8e935fc94b770860a8b84a484d644ff1a0ad2ee9ca` | 8218 彩蛋触发 Mod（`name=8218` + `rainfall=true`；需要 loader 0.9.2） |
| `sheep-fontfix-0.1.0.jar` | `1c4a5ebdb86949c5cbee789208ccf04bba37e7c74568ab64fd5409e43bffe843` | FontFix mod jar（同时是 `FontScan` 可执行 jar；含输入链保活修复） |
| `sheep-fontfix-0.1.0-src.zip` | `1922005717299ff54e645d85736c235a0e81b2d47925f0b4b8886cbf164f7541` | FontFix 源码/测试/脚本/文档/报告/字体归档（不含 `target/`） |
| `sheep-agent-0.9.0-overlay-fix.jar` | `605c4081aabfb7963de918c3f9e9aac01680903cbd444e4b75cfbde1ae5a7077` | 含 `OverlayEngine.affects` 修复的 loader 0.9.0 agent jar（与 `sheep-mod/.sheep/loader/sheep-agent.jar` 相同） |
| `xuanxing.zh_cn-2.34.0.zip` | `1e2ff2849ca34858210ce14c2a9aaac1469738d87473ef97c6ba1ddd5538b2f7` | 汉化数据 mod 发布 zip |

每个产物旁边都有同名 `.sha256` 文件（`sha256sum -c <file>.sha256` 可在 `dist/` 内校验）。

## 安装到 sheep-mod

以游戏根目录（含 `aoh3.exe` 或 Steam `game.jar`、`jre/`、`sheep-mod/`）为当前目录：

```bash
# 1. FontFix 字体修复（必需，推荐）
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod sheep-mods/dist/sheep-fontfix-0.1.0.jar --game-dir .

# 2. 汉化包（与 FontFix 配合使用）
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod sheep-mods/dist/xuanxing.zh_cn-2.34.0.zip --game-dir .

# 3. 校验
java -jar sheep-mod/.sheep/bin/sheep-cli.jar check-mod sheep-mod/sheep-fontfix.jar --game-dir .
java -jar sheep-mod/.sheep/bin/sheep-cli.jar preflight --game-dir .
bash sheep-mod/.sheep/bin/sheep-doctor.sh
```

加载顺序应为：`sheep.api@0.9.0 [init] -> sheep.fontfix@0.1.0 [init] -> xuanxing.zh_cn@2.34.0 [data]`。FontFix 的 `Renderer` 钩子读取当前语言/汉化 mod 选择的字体作为主字体，因此两者叠加使用，而不是互相覆盖。

> **需要带覆盖修复的 loader**：汉化包的 `lang/` 合并通道依赖 `OverlayEngine.affects()` 对无扩展名 I18NBundle 基础句柄的修复。本仓库已把修复后的 loader 部署到 `sheep-mod/.sheep/loader/sheep-agent.jar`（SHA-256 `605c4081…`）；其他游戏目录请使用 `dist/sheep-agent-0.9.0-overlay-fix.jar` 或从 `sheep-loader/` 重新构建：
> ```bash
> cd sheep-loader && mvn -q -pl sheep-loader -am -DskipTests package   # -> sheep-loader/sheep-loader/target/sheep-agent.jar
> ```
> 修复源码位于 `sheep-loader/sheep-core/src/main/java/sheep/loader/fs/OverlayEngine.java`，对应测试在 `sheep-loader/sheep-loader/src/test/java/sheep/loader/OverlayEngineTest.java`（`mvn -q -pl sheep-loader -am -Dtest=OverlayEngineTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过）。

## 重新构建

### 汉化 mod

```bash
python3 sheep-mods/tools/build_translation_mod.py \
  --source "/path/to/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip" \
  --out sheep-mods/zh-cn-xuanxing-v2.34 \
  --zip sheep-mods/dist/xuanxing.zh_cn-2.34.0.zip
```

脚本行为：

- 原包 `game/` 下 912 个文件按原字节复制为覆盖层；
- 3 个翻译语言文件（`Bundle_cn_sp.properties`、`civilizations/Bundle_cn_sp.properties`、`loading/Bundle.properties`）改用 `lang/` 键级合并通道，缺少的 key 回退到游戏原语言文件；
- 原包随附的更新版原版语言文件（`Bundle.properties`、`Bundle_cn_tr.properties` 等）与零字节占位目录条目不安装，避免覆盖其他游戏构建或汉化包；
- 原包根目录 `mod.txt`、`id.txt`、`logo.png`、使用说明移入 `.meta/`，并生成 `mod.json` 与 `NOTICE.md`；
- 如单独装载使用请勿删除玄星汉化标识；转换版本非玄星汉化组官方发布。许可详见 `zh-cn-xuanxing-v2.34/.meta/NOTICE.md`。

### FontFix

```bash
cd sheep-mods/fontfix
mvn test                         # 16 个单元/契约测试
bash scripts/build.sh --install  # clean + 测试 + 构建 + 复制到 dist/ 与 sheep-mod/sheep-fontfix.jar
bash scripts/package.sh --install  # 额外生成源码 zip 与 loader 修复 jar（均在 dist/）
bash scripts/font-scan.sh --help # 离线字符集/字体覆盖扫描 CLI
```

FontFix 的完整功能、配置、兼容性、已知限制与故障排查见 [`fontfix/README.md`](fontfix/README.md)；第三方 OFL 字体声明见 [`fontfix/THIRD-PARTY-NOTICES.md`](fontfix/THIRD-PARTY-NOTICES.md)。

## 兼容性与验收状态（摘要）

| 项目 | 状态 |
|---|---|
| 游戏构建 2024-10-25（`aoh3.exe`，SHA-256 `7621b2a7…`） | FontFix + 汉化 mod 已完成完整运行时验收（日志、`report.json`、`stress-report.json` 存于 `fontfix/reports/runtime-2024-10-25/`） |
| 游戏构建 2026-12-19（Steam `game.jar`，SHA-256 `d27fbd4d…`） | 离线字节码契约校验通过；按用户要求未再进行游戏启动实测 |
| 游戏构建 2024-10-21 | `mod.json` 已声明；本地无二进制，未验证 |
| Java 运行时 | 游戏自带 JRE 1.8.0_191 实测；mod 为 Java 8 字节码（major 52） |
| 不修改游戏文件 | `aoh3.exe`、`game.jar`、`jre/` 等原始文件未改动；仅通过 sheep-mod 目录加载 mod 与配置 |
| 合规 | FontFix 独立实现，无 Finality Framework 代码，仅捆绑 OFL 1.1 的 Noto 字体及许可证；汉化文本/字体按 CC BY-NC-SA 4.0 原样分发 |

详细记录、未完成项（Steam 实机、2024-10-21、命名框 IME/`Ctrl+V` 与地图国名目视人工验收）及后续人工验收清单见 [`fontfix/ACCEPTANCE.md`](fontfix/ACCEPTANCE.md)。
