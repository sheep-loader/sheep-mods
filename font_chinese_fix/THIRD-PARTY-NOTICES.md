# 第三方组件与字体声明（Sheep FontFix）

本 mod 的发布 jar 内**只**打包以下 3 个 SIL OFL 1.1 开源字体文件与许可证全文；不包含任何游戏自带字体、游戏类、libGDX 类、Sponge Mixin 类或 Finality Framework 代码。

## 1. 随 mod 分发的字体（`META-INF/sheep-fontfix/fonts/`）

| 文件 | 字族 / 样式 | 字体版本 | 版权声明 | 许可证 | SHA-256 |
|---|---|---|---|---|---|
| `NotoSansSC-Regular.otf` | Noto Sans SC Regular | 2.004 | Copyright 2014-2021 Adobe (http://www.adobe.com/). Noto is a trademark of Google Inc. | SIL OFL 1.1 | `faa6c9df652116dde789d351359f3d7e5d2285a2b2a1f04a2d7244df706d5ea9` |
| `NotoSansSC-Bold.otf` | Noto Sans SC Bold | 2.004 | Copyright 2014-2021 Adobe (http://www.adobe.com/). Noto is a trademark of Google Inc. | SIL OFL 1.1 | `c6cb5a93abaa9edc8ee7463b7ebb7f42d618d40e6ed2f7a5371c97b0b64767c0` |
| `NotoSerifSC-Bold.otf` | Noto Serif SC Bold | 2.003 | Copyright 2017-2024 Adobe (http://www.adobe.com/). Noto is a trademark of Google Inc. | SIL OFL 1.1 | `24693d48bdb9152f0a06b02af625638a1097abd6de4010ebba027f6e82710527` |

上游来源（notofonts/noto-cjk）：

- <https://github.com/notofonts/noto-cjk/blob/main/Sans/SubsetOTF/SC/NotoSansSC-Regular.otf>
- <https://github.com/notofonts/noto-cjk/blob/main/Sans/SubsetOTF/SC/NotoSansSC-Bold.otf>
- <https://github.com/notofonts/noto-cjk/blob/main/Serif/SubsetOTF/SC/NotoSerifSC-Bold.otf>

许可证全文随字体一同打包在 `META-INF/sheep-fontfix/licenses/`：

- `OFL-NotoSansCJK.txt`
- `OFL-NotoSerifCJK.txt`

两份文件内容相同，均为 SIL Open Font License Version 1.1 全文（SHA-256 `6a73f9541c2de74158c0e7cf6b0a58ef774f5a780bf191f2d7ec9cc53efe2bf2`）。

OFL 1.1 允许将字体与软件捆绑、再分发和修改，要求保留版权与许可证声明、不得单独出售字体本身，且不得在未获授权时使用保留字体名称（Reserved Font Name）。本 mod 未修改字体文件，仅原样打包并在运行时解压到：

```
sheep-mod/.sheep/config/sheep.fontfix/fonts/
```

## 2. 仅运行时使用、不随 mod 分发的组件

| 组件 | 提供方 | 用途 | 说明 |
|---|---|---|---|
| libGDX 1.10.0 `gdx`、`gdx-freetype` | 游戏 / sheep-loader 运行时 | 字体、FreeType、图集打包 | 编译期 `provided`，jar 内不含其类文件 |
| Sponge Mixin 0.15.5、ASM 9.6 | sheep-loader 运行时 | Mixin 注入 | 编译期引用，jar 内不含其类文件 |
| 游戏自带字体（`SourceHanSerifSC-SemiBold.otf`、`方正粗楷简体.ttf`、`Roboto-Regular.ttf`、`Roboto-Bold.ttf`、`EBGaramond-ExtraBold.ttf` 等） | 游戏安装目录或启用的其他 mod | 主字体 / 拉丁扩展末级回退 | 运行时从 `game/fonts/` 读取，绝不复制进本 mod |
| `xuanxing.zh_cn` 汉化包附带的字体与文本 | 玄星汉化组（CC BY-NC-SA 4.0） | 示例与兼容性测试对象 | 不属于本 mod；其许可见 `sheep-mods/zh-cn-xuanxing-v2.34/.meta/NOTICE.md` |

## 3. 独立实现声明

`sheep.fontfix` 为独立实现，通过 sheep-loader 的 `LoaderContext` / Mixin API 与游戏字节码契约工作，**未复制、未引用 Finality Framework（Team Rainfall）的代码或 API**。
