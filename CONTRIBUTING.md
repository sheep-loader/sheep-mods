[中文](CONTRIBUTING.md) | [English](CONTRIBUTING.en.md)

# 贡献指南

感谢你关注 `sheep-mods`。

## 开始之前

- 进行较大改动、添加新模组或调整打包/发布流程前，请先提交议题。
- 每个拉取请求保持聚焦；不要把无关重构与修复混在一起。
- 切勿提交游戏二进制文件、受版权保护的游戏资源、发布归档、私钥，或生成的 `target/`、`release/` 目录。发布资产通过 GitHub Releases 分发。

## 开发

```bash
# FontFix：编译并运行单元/契约测试
cd font_chinese_fix
mvn test

# 将所有可复现的发布资产生成到 ../release/（已被 git 忽略）
cd ..
bash scripts/package.sh --skip-tests
```

- Java 源码目标为 Java 8 字节码（`--release 8`）。
- Python 工具必须保持兼容 Python 3.9+，且仅使用标准库。
- 当行为、模组元数据或第三方资产发生变化时，请更新相关说明与声明文档。

## 第三方内容

- FontFix 内置 Noto 字体，采用 SIL Open Font License 1.1；请保持[第三方组件声明](font_chinese_fix/THIRD-PARTY-NOTICES.md)及许可证文件完整不变。
- 玄星汉化转换包按 CC BY-NC-SA 4.0 分发，原始署名位于 `zh-cn-xuanxing-v2.34/.meta/NOTICE.md`；请勿移除署名或重新许可。
- 不要添加你无权分发的代码或资产。

## 拉取请求

- 说明改了什么、为什么改以及如何测试。
- 修改 FontFix 时运行 `mvn test`；修改打包相关时运行 `bash scripts/package.sh` 并验证 `sha256sum -c *.sha256`。
- 提交贡献即表示你确认该贡献可按你所修改组件的许可证分发。
