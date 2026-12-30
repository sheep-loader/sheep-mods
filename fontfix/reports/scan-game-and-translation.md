[中文](scan-game-and-translation.md) | [English](scan-game-and-translation.en.md)

# 字符集与字体覆盖报告

- 工具：sheep.fontfix FontScan 0.1.0
- 时间：2026-12-27 05:56:23 +0800
- 游戏目录：`/home/sheep_mc/aoh3-system`
- 额外来源：`/home/sheep_mc/Downloads/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip`
- 目标语言：`[cn_sp, cn_tr]`

## 汇总

| 指标 | 数值 |
|---|---:|
| 扫描来源数 | 9856 |
| 必需 BMP 字符数 | 9125 |
| 回退链缺字数（总计） | 53 |
| 其中：中文相关字符（CJK/Ext A/全角/中文标点） | 0 |
| 其中：其他文字（拉丁扩展、西里尔等） | 53 |
| 辅助平面（Ext B+，libGDX char 不支持）码点数 | 0 |

回退链：`NotoSansSC-Regular.otf`、`NotoSansSC-Bold.otf`、`NotoSerifSC-Bold.otf` 的并集。

## 逐字体覆盖

| 字体 | cmap 条目 | 缺字数 | 缺失示例 |
|---|---:|---:|---|
| NotoSansSC-Regular.otf | 30890 | 53 | ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹź… (+13) |
| NotoSansSC-Bold.otf | 30890 | 53 | ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹź… (+13) |
| NotoSerifSC-Bold.otf | 30928 | 53 | ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹź… (+13) |

## 回退链缺失字符

### 中文相关字符（验收项）

无（0 个）。

### 其他文字（非中文目标；运行时由游戏自带 Roboto/EBGaramond 末级回退兜底）

```
ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹźŻżŽžȘșțə̦̱Ӏ‌‎
```

码点：`U+0104 U+0105 U+0106 U+0107 U+010B U+010C U+010D U+010F U+0116 U+0117 U+0118 U+0119 U+011F U+0121 U+0130 U+0131 U+0139 U+013A U+013E U+0141 U+0142 U+0150 U+0151 U+0154 U+0155 U+0158 U+0159 U+015A U+015B U+015E U+015F U+0160 U+0161 U+0162 U+0163 U+0165 U+016E U+016F U+0179 U+017A U+017B U+017C U+017D U+017E U+0218 U+0219 U+021B U+0259 U+0326 U+0331 U+04C0 U+200C U+200E`

## 辅助平面码点（不支持）

无。

## 扫描来源明细

原报告在此处逐条列出 9856 个扫描来源（列为：类型、来源、编码、字节、BMP 字符数、辅助平面、重复 key、续行）。为避免 Markdown 报告过于冗长，此处不再展开完整清单；完整逐来源数据保存在同目录的 `scan-game-and-translation.json` 中，也可使用 `FontScan` 重新生成完整报告。
