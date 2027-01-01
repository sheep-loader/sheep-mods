[中文](README.md) | [English](README.en.md)

# sheep-mods — 基于 sheep-loader 的《Age of History 3》模组与工具

[![持续集成](https://github.com/sheep-loader/sheep-mods/actions/workflows/ci.yml/badge.svg)](https://github.com/sheep-loader/sheep-mods/actions/workflows/ci.yml)
[![发布版本](https://img.shields.io/github/v/release/sheep-loader/sheep-mods)](https://github.com/sheep-loader/sheep-mods/releases/latest)

本仓库包含三个可独立安装的 sheep-loader 模组、转换/构建脚本与离线字体扫描工具。**发布产物统一通过 [GitHub Releases](https://github.com/sheep-loader/sheep-mods/releases/latest) 分发，不再提交到 git 仓库**；本地 `release/` 目录仅用于开发和校验，已被 `.gitignore` 忽略。

> **与团协会无关声明：** 本仓库及其中文字体修复模组 FontFix（位于 `font_chinese_fix/`）与团协会没有任何关系（没有半毛钱关系），不是团协会的项目，也不受其维护、资助或背书。

| 目录 / 文件 | 说明 |
|---|---|
| `zh-cn-xuanxing-v2.34/` | 玄星汉化 v2.34 转换的数据模组（`xuanxing.zh_cn` 2.34.0）：912 个 `game/` 覆盖文件（按原字节复制）+ 3 个 `lang/` 合并通道语言文件 + `.meta/` 原包元数据与 `NOTICE.md` |
| `8218/` | 8218 彩蛋触发数据模组（`easter.8218` 1.0.0，仅 `mod.json`；需要加载器 0.9.2） |
| `font_chinese_fix/` | 独立实现的中文字体/字库修复模组（`sheep.fontfix` 0.1.0）：源码、测试、构建脚本、文档与扫描报告；详见 [FontFix 说明](font_chinese_fix/README.md) 与 [验收记录](font_chinese_fix/ACCEPTANCE.md) |
| `tools/build_translation_mod.py` | 从原始汉化 zip 重新生成汉化模组目录与发布 zip 的脚本（原包只读，不修改内容） |
| `scripts/package.sh` | 本地一键构建全部可复现发布产物到 `release/` 并校验 `.sha256` |
| `release/` | 本地打包输出目录（已忽略，不提交）；正式资产在 GitHub Releases |

## 发布产物（GitHub Releases）

下载地址：[最新发布版本](https://github.com/sheep-loader/sheep-mods/releases/latest)（当前初始版本：[v2026.12.27](https://github.com/sheep-loader/sheep-mods/releases/tag/v2026.12.27)）。

| 文件 | 说明 |
|---|---|
| `8218.jar` | 8218 彩蛋触发模组（`name=8218` + `rainfall=true`；需要加载器 0.9.2） |
| `sheep-fontfix-0.1.0.jar` | FontFix 模组 jar（同时是 `FontScan` 可执行 jar；含输入链保活修复） |
| `sheep-fontfix-0.1.0-src.zip` | FontFix 源码/测试/脚本/文档/报告/字体归档（不含 `target/`） |
| `sheep-agent-0.9.0-overlay-fix.jar` | 历史兼容资产：含 `OverlayEngine.affects` 修复的加载器 0.9.0 代理 jar；新环境请直接使用加载器 0.9.3 及以上，无需单独更新 |
| `xuanxing.zh_cn-2.34.0.zip` | 汉化数据模组发布 zip |

每个产物旁边都有同名 `.sha256` 文件；下载后可在同一目录执行 `sha256sum -c <file>.sha256` 校验。

## 安装到 sheep-mod

先从 Releases 下载所需资产与 `.sha256` 到任意目录（下文用 `downloads/` 表示）。以游戏根目录（含 `aoh3.exe` 或 Steam `game.jar`、`jre/`、`sheep-mod/`）为当前目录：

```bash
# 1. FontFix 字体修复（必需，推荐）
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod downloads/sheep-fontfix-0.1.0.jar --game-dir .

# 2. 汉化包（与 FontFix 配合使用）
java -jar sheep-mod/.sheep/bin/sheep-cli.jar install-mod downloads/xuanxing.zh_cn-2.34.0.zip --game-dir .

# 3. 校验
java -jar sheep-mod/.sheep/bin/sheep-cli.jar check-mod sheep-mod/sheep-fontfix.jar --game-dir .
java -jar sheep-mod/.sheep/bin/sheep-cli.jar preflight --game-dir .
bash sheep-mod/.sheep/bin/sheep-doctor.sh
```

加载顺序应为：`sheep.api@0.9.0 [init] -> sheep.fontfix@0.1.0 [init] -> xuanxing.zh_cn@2.34.0 [data]`。FontFix 的 `Renderer` 钩子读取当前语言/汉化模组选择的字体作为主字体，因此两者叠加使用，而不是互相覆盖。

> **需要带覆盖修复的加载器**：汉化包的 `lang/` 合并通道依赖 `OverlayEngine.affects()` 对无扩展名 `I18NBundle` 基础句柄的修复。请使用加载器 0.9.3 及以上；仍停留在加载器 0.9.0 的旧环境可从 [v2026.12.27 发布版本](https://github.com/sheep-loader/sheep-mods/releases/tag/v2026.12.27) 获取历史兼容资产 `sheep-agent-0.9.0-overlay-fix.jar`，或从 `sheep-loader/` 重新构建：
> ```bash
> cd sheep-loader && mvn -q -pl sheep-loader -am -DskipTests package   # -> sheep-loader/sheep-loader/target/sheep-agent.jar
> ```
> 修复源码位于 `sheep-loader/sheep-core/src/main/java/sheep/loader/fs/OverlayEngine.java`，对应测试在 `sheep-loader/sheep-loader/src/test/java/sheep/loader/OverlayEngineTest.java`（`mvn -q -pl sheep-loader -am -Dtest=OverlayEngineTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过）。

## 重新构建

### 汉化模组

```bash
python3 sheep-mods/tools/build_translation_mod.py \
  --source "/path/to/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip" \
  --out sheep-mods/zh-cn-xuanxing-v2.34 \
  --zip sheep-mods/release/xuanxing.zh_cn-2.34.0.zip
```

脚本行为：

- 原包 `game/` 下 912 个文件按原字节复制为覆盖层；
- 3 个翻译语言文件（`Bundle_cn_sp.properties`、`civilizations/Bundle_cn_sp.properties`、`loading/Bundle.properties`）改用 `lang/` 键级合并通道，缺少的键回退到游戏原语言文件；
- 原包随附的更新版原版语言文件（`Bundle.properties`、`Bundle_cn_tr.properties` 等）与零字节占位目录条目不安装，避免覆盖其他游戏构建或汉化包；
- 原包根目录 `mod.txt`、`id.txt`、`logo.png`、使用说明移入 `.meta/`，并生成 `mod.json` 与 `NOTICE.md`；
- 如单独装载使用请勿删除玄星汉化标识；转换版本非玄星汉化组官方发布。许可详见 `zh-cn-xuanxing-v2.34/.meta/NOTICE.md`。

### FontFix

```bash
cd sheep-mods/font_chinese_fix
mvn test                         # 16 个单元/契约测试
bash scripts/build.sh --install  # 清理 + 测试 + 构建 + 复制到 release/ 与 sheep-mod/sheep-fontfix.jar
bash scripts/package.sh --install  # 额外生成源码 zip（均在 release/；本地存在旧加载器时附带历史兼容 jar）

cd sheep-mods
bash scripts/package.sh          # 构建 FontFix、汉化 zip、8218 jar 到 release/ 并校验 .sha256
bash font_chinese_fix/scripts/font-scan.sh --help # 离线字符集/字体覆盖扫描命令行工具
```

### 发布

推送 `v*` 标签（例如 `v2026.12.27`）或手动触发 `.github/workflows/release.yml` 会运行测试、重建可复现资产并上传到 GitHub Release；本地 `release/` 不会进入 git。每个标签对应一个不可变发布版本，资产旁的 `.sha256` 由持续集成一并生成并上传。

仓库规范文件：贡献说明见[贡献指南](CONTRIBUTING.md)，安全问题见[安全策略](SECURITY.md)，支持渠道见[支持说明](SUPPORT.md)，行为准则见[行为准则](CODE_OF_CONDUCT.md)。

FontFix 的完整功能、配置、兼容性、已知限制与故障排查见 [FontFix 文档](font_chinese_fix/README.md)；第三方 OFL 字体声明见[第三方组件声明](font_chinese_fix/THIRD-PARTY-NOTICES.md)。

## 兼容性与验收状态（摘要）

| 项目 | 状态 |
|---|---|
| 游戏构建 2024-10-25（`aoh3.exe`，SHA-256 `7621b2a7…`） | FontFix + 汉化模组已完成完整运行时验收（日志、`report.json`、`stress-report.json` 存于 `font_chinese_fix/reports/runtime-2024-10-25/`） |
| 游戏构建 2026-12-19（Steam `game.jar`，SHA-256 `d27fbd4d…`） | 离线字节码契约校验通过；按用户要求未再进行游戏启动实测 |
| 游戏构建 2024-10-21 | `mod.json` 已声明；本地无二进制，未验证 |
| Java 运行时 | 游戏自带 JRE 1.8.0_191 实测；模组为 Java 8 字节码（`major 52`） |
| 不修改游戏文件 | `aoh3.exe`、`game.jar`、`jre/` 等原始文件未改动；仅通过 `sheep-mod` 目录加载模组与配置 |
| 合规 | FontFix 独立实现，无 Finality Framework 代码，仅捆绑 OFL 1.1 的 Noto 字体及许可证；汉化文本/字体按 CC BY-NC-SA 4.0 原样分发 |

详细记录、未完成项（Steam 实机、2024-10-21、命名框输入法与 `Ctrl+V` 及地图国名目视人工验收）及后续人工验收清单见[验收记录](font_chinese_fix/ACCEPTANCE.md)。
