[中文](scan-game-and-translation.md) | [English](scan-game-and-translation.en.md)

# Character Set and Font Coverage Report

- Tool: sheep.fontfix FontScan 0.1.0
- Time: 2026-12-27 05:56:23 +0800
- Game directory: `/home/sheep_mc/aoh3-system`
- Extra source: `/home/sheep_mc/Downloads/中文汉化补全v2.34（玄星汉化）Simplified_Chinese_Translation.zip`
- Target languages: `[cn_sp, cn_tr]`

## Summary

| Metric | Value |
|---|---:|
| Scan sources | 9856 |
| Required BMP characters | 9125 |
| Missing from fallback chain (total) | 53 |
| Of which: Chinese-related characters (CJK/Ext A/fullwidth/Chinese punctuation) | 0 |
| Of which: other scripts (Latin Extended, Cyrillic, etc.) | 53 |
| Supplementary-plane code points (Ext B+, unsupported by libGDX char) | 0 |

Fallback chain: union of `NotoSansSC-Regular.otf`, `NotoSansSC-Bold.otf`, and `NotoSerifSC-Bold.otf`.

## Per-font coverage

| Font | cmap entries | Missing count | Missing examples |
|---|---:|---:|---|
| NotoSansSC-Regular.otf | 30890 | 53 | ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹź… (+13) |
| NotoSansSC-Bold.otf | 30890 | 53 | ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹź… (+13) |
| NotoSerifSC-Bold.otf | 30928 | 53 | ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹź… (+13) |

## Characters missing from the fallback chain

### Chinese-related characters (acceptance item)

None (0).

### Other scripts (non-Chinese targets; covered as last-resort fallback at runtime by the game's own Roboto/EBGaramond)

```
ĄąĆćċČčďĖėĘęğġİıĹĺľŁłŐőŔŕŘřŚśŞşŠšŢţťŮůŹźŻżŽžȘșțə̦̱Ӏ‌‎
```

Code points: `U+0104 U+0105 U+0106 U+0107 U+010B U+010C U+010D U+010F U+0116 U+0117 U+0118 U+0119 U+011F U+0121 U+0130 U+0131 U+0139 U+013A U+013E U+0141 U+0142 U+0150 U+0151 U+0154 U+0155 U+0158 U+0159 U+015A U+015B U+015E U+015F U+0160 U+0161 U+0162 U+0163 U+0165 U+016E U+016F U+0179 U+017A U+017B U+017C U+017D U+017E U+0218 U+0219 U+021B U+0259 U+0326 U+0331 U+04C0 U+200C U+200E`

## Supplementary-plane code points (unsupported)

None.

## Scan source details

The original report lists all 9856 scan sources row by row here (columns: type, source, encoding, bytes, BMP characters, supplementary plane, duplicate keys, continuations). To avoid an overly long Markdown report, the full row-by-row list is not expanded here; the complete per-source data is stored in `scan-game-and-translation.json` in the same directory, and the full report can also be regenerated with `FontScan`.
