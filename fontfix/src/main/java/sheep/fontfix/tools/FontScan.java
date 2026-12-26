package sheep.fontfix.tools;

import sheep.fontfix.core.CmapCoverage;
import sheep.fontfix.core.PropertiesScanner;
import sheep.fontfix.core.TextEncoding;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Offline character-set and glyph-coverage scanner.
 *
 * <pre>
 * java -jar sheep-fontfix-0.1.0.jar --game-dir /path/to/game \
 *      --extra "/path/to/translation.zip" --out scan-report.md --json scan-report.json
 * </pre>
 */
public final class FontScan {
    private static final String[] BUNDLED = {
            "META-INF/sheep-fontfix/fonts/NotoSansSC-Regular.otf",
            "META-INF/sheep-fontfix/fonts/NotoSansSC-Bold.otf",
            "META-INF/sheep-fontfix/fonts/NotoSerifSC-Bold.otf"
    };
    private static final Set<String> TEXT_EXT = new LinkedHashSet<String>(Arrays.asList(
            ".txt", ".properties", ".json", ".csv", ".md", ".glsl"));

    private FontScan() {
    }

    public static void main(String[] args) throws Exception {
        System.exit(run(args));
    }

    static int run(String[] args) throws Exception {
        Path gameDir = null;
        List<Path> extras = new ArrayList<Path>();
        List<String> langs = new ArrayList<String>(Arrays.asList("cn_sp", "cn_tr"));
        List<Path> fontFiles = new ArrayList<Path>();
        Path outMd = null;
        Path outJson = null;
        boolean includeData = true;
        boolean includeMap = false;
        boolean allLangs = false;
        boolean quiet = false;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if ("scan".equals(a)) {
                continue;
            } else if ("--game-dir".equals(a) && i + 1 < args.length) {
                gameDir = Paths.get(args[++i]);
            } else if ("--extra".equals(a) && i + 1 < args.length) {
                extras.add(Paths.get(args[++i]));
            } else if ("--lang".equals(a) && i + 1 < args.length) {
                langs.clear();
                for (String s : args[++i].split(",")) {
                    if (!s.trim().isEmpty()) {
                        langs.add(s.trim());
                    }
                }
            } else if ("--fonts".equals(a) && i + 1 < args.length) {
                for (String s : args[++i].split(",")) {
                    if (!s.trim().isEmpty()) {
                        fontFiles.add(Paths.get(s.trim()));
                    }
                }
            } else if ("--out".equals(a) && i + 1 < args.length) {
                outMd = Paths.get(args[++i]);
            } else if ("--json".equals(a) && i + 1 < args.length) {
                outJson = Paths.get(args[++i]);
            } else if ("--no-data".equals(a)) {
                includeData = false;
            } else if ("--include-map".equals(a)) {
                includeMap = true;
            } else if ("--all-langs".equals(a)) {
                allLangs = true;
            } else if ("--quiet".equals(a)) {
                quiet = true;
            } else if ("--help".equals(a) || "-h".equals(a)) {
                usage();
                return 0;
            } else {
                System.err.println("Unknown argument: " + a);
                usage();
                return 2;
            }
        }
        if (gameDir == null && extras.isEmpty()) {
            System.err.println("Provide --game-dir and/or --extra");
            usage();
            return 2;
        }

        // Fonts: custom list or bundled OFL chain.
        Map<String, CmapCoverage> coverages = new LinkedHashMap<String, CmapCoverage>();
        if (fontFiles.isEmpty()) {
            for (String res : BUNDLED) {
                byte[] data = readResource(res);
                if (data == null) {
                    System.err.println("Bundled font not found on classpath: " + res);
                    return 3;
                }
                coverages.put(res.substring(res.lastIndexOf('/') + 1), CmapCoverage.parse(data));
            }
        } else {
            for (Path f : fontFiles) {
                coverages.put(f.getFileName().toString(), CmapCoverage.parse(Files.readAllBytes(f)));
            }
        }
        Set<Integer> chainCoverage = new LinkedHashSet<Integer>();
        // Union for coverage checks is computed through coversAny() instead of storing 60k entries.

        Scan scan = new Scan(langs, allLangs, includeData, includeMap);
        if (gameDir != null) {
            scan.scanGameDir(gameDir);
        }
        for (Path extra : extras) {
            scan.scanExtra(extra);
        }

        Set<Integer> required = scan.required;
        List<Integer> missing = new ArrayList<Integer>();
        for (Integer cp : required) {
            if (!coversAny(coverages, cp)) {
                missing.add(cp);
            }
        }
        Collections.sort(missing);
        List<Integer> astral = new ArrayList<Integer>(scan.astral);
        Collections.sort(astral);
        List<Integer> missingCjk = new ArrayList<Integer>();
        List<Integer> missingOther = new ArrayList<Integer>();
        for (Integer cp : missing) {
            if (isCjkRelated(cp)) {
                missingCjk.add(cp);
            } else {
                missingOther.add(cp);
            }
        }

        Map<String, Object> report = new LinkedHashMap<String, Object>();
        report.put("tool", "sheep.fontfix FontScan 0.1.0");
        report.put("timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z").format(new Date()));
        report.put("gameDir", gameDir == null ? null : gameDir.toAbsolutePath().toString());
        report.put("extras", pathsToStrings(extras));
        report.put("languages", langs);
        report.put("sources", scan.sources);
        report.put("requiredUniqueBmp", required.size());
        report.put("astralCodePoints", astral.size());
        report.put("astralSample", codePointsToString(astral, 32));
        report.put("missingCount", missing.size());
        report.put("missingCjkCount", missingCjk.size());
        report.put("missingCjkCodePoints", codePointHex(missingCjk));
        report.put("missingOtherCount", missingOther.size());
        report.put("missingOtherChars", codePointsToString(missingOther, 512));
        report.put("missingChars", codePointsToString(missing, 4096));
        report.put("missingCodePoints", codePointHex(missing));
        report.put("missingCodePointList", missing);
        Map<String, Object> perFont = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, CmapCoverage> e : coverages.entrySet()) {
            List<Integer> m = new ArrayList<Integer>();
            for (Integer cp : required) {
                if (!e.getValue().covers(cp)) {
                    m.add(cp);
                }
            }
            Map<String, Object> fm = new LinkedHashMap<String, Object>();
            fm.put("cmapEntries", e.getValue().total());
            fm.put("missingCount", m.size());
            fm.put("missingSample", codePointsToString(m, 128));
            perFont.put(e.getKey(), fm);
        }
        report.put("fonts", perFont);
        report.put("notes", "BitmapFont/GlyphLayout in libGDX 1.10 operate on UTF-16 char; supplementary-plane code points (astral) are reported separately and cannot be rendered without replacing the text pipeline.");

        String json = toJson(report, 0);
        if (outJson != null) {
            if (outJson.getParent() != null) {
                Files.createDirectories(outJson.getParent());
            }
            Files.write(outJson, json.getBytes(StandardCharsets.UTF_8));
        }
        String md = markdown(report, scan, coverages, missing, missingCjk, missingOther, astral, langs, extras);
        if (outMd != null) {
            if (outMd.getParent() != null) {
                Files.createDirectories(outMd.getParent());
            }
            Files.write(outMd, md.getBytes(StandardCharsets.UTF_8));
        }
        if (!quiet) {
            System.out.println("FontScan: sources=" + scan.sources.size() + ", requiredBMP=" + required.size()
                    + ", missing(chain)=" + missing.size() + " (CJK=" + missingCjk.size() + ", non-CJK=" + missingOther.size()
                    + "), astral=" + astral.size());
            if (!missing.isEmpty()) {
                System.out.println("Missing sample: " + codePointsToString(missing, 80));
            }
            for (Map.Entry<String, CmapCoverage> e : coverages.entrySet()) {
                int miss = 0;
                for (Integer cp : required) {
                    if (!e.getValue().covers(cp)) {
                        miss++;
                    }
                }
                System.out.println("  " + e.getKey() + ": cmap=" + e.getValue().total() + ", missing=" + miss);
            }
            printSources(scan.sources);
            if (outMd != null) {
                System.out.println("Report: " + outMd.toAbsolutePath());
            }
            if (outJson != null) {
                System.out.println("JSON:   " + outJson.toAbsolutePath());
            }
        }
        return 0;
    }

    private static void usage() {
        System.out.println("Usage: java -jar sheep-fontfix-0.1.0.jar [scan] --game-dir <dir> [--extra <dir|zip>]...");
        System.out.println("       [--lang cn_sp,cn_tr] [--all-langs] [--no-data] [--include-map]");
        System.out.println("       [--fonts a.otf,b.otf] [--out report.md] [--json report.json] [--quiet]");
    }

    private static List<String> pathsToStrings(List<Path> paths) {
        List<String> out = new ArrayList<String>();
        for (Path p : paths) {
            out.add(p.toAbsolutePath().toString());
        }
        return out;
    }

    private static boolean coversAny(Map<String, CmapCoverage> cov, int cp) {
        for (CmapCoverage c : cov.values()) {
            if (c.covers(cp)) {
                return true;
            }
        }
        return false;
    }

    private static String codePointsToString(List<Integer> cps, int limit) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cps.size() && i < limit; i++) {
            int cp = cps.get(i);
            if (cp >= 0 && cp <= 0x10FFFF) {
                sb.appendCodePoint(cp);
            }
        }
        if (cps.size() > limit) {
            sb.append("… (+").append(cps.size() - limit).append(")");
        }
        return sb.toString();
    }

    private static String codePointHex(List<Integer> cps) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cps.size() && i < 512; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(String.format("U+%04X", cps.get(i)));
        }
        if (cps.size() > 512) {
            sb.append(" …");
        }
        return sb.toString();
    }

    private static void printSources(List<Map<String, Object>> sources) {
        for (Map<String, Object> s : sources) {
            System.out.println("  [" + s.get("kind") + "] " + s.get("label") + " enc=" + s.get("encoding")
                    + " bytes=" + s.get("bytes") + " chars=" + s.get("uniqueBmp")
                    + (s.get("duplicates") instanceof Number && ((Number) s.get("duplicates")).intValue() > 0
                    ? " duplicateKeys=" + s.get("duplicates") : ""));
        }
    }

    private static boolean isCjkRelated(int cp) {
        return (cp >= 0x2E80 && cp <= 0x2FFF) // CJK radicals / Kangxi
                || (cp >= 0x3000 && cp <= 0x303F) // CJK symbols and punctuation
                || (cp >= 0x3100 && cp <= 0x312F) // Bopomofo
                || (cp >= 0x31A0 && cp <= 0x31BF)
                || (cp >= 0x3400 && cp <= 0x4DBF) // Extension A
                || (cp >= 0x4E00 && cp <= 0x9FFF) // CJK Unified Ideographs
                || (cp >= 0xF900 && cp <= 0xFAFF) // Compatibility ideographs
                || (cp >= 0xFE30 && cp <= 0xFE4F) // Compatibility forms
                || (cp >= 0xFF00 && cp <= 0xFFEF) // Fullwidth forms
                || cp == 0x2018 || cp == 0x2019 || cp == 0x201C || cp == 0x201D || cp == 0x2014 || cp == 0x2026 || cp == 0x00B7;
    }

    private static String markdown(Map<String, Object> report, Scan scan, Map<String, CmapCoverage> coverages,
                                   List<Integer> missing, List<Integer> missingCjk, List<Integer> missingOther,
                                   List<Integer> astral, List<String> langs, List<Path> extras) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 字符集与字体覆盖报告\n\n");
        sb.append("- 工具：").append(report.get("tool")).append("\n");
        sb.append("- 时间：").append(report.get("timestamp")).append("\n");
        sb.append("- 游戏目录：`").append(report.get("gameDir")).append("`\n");
        sb.append("- 额外来源：").append(extras).append("\n");
        sb.append("- 目标语言：").append(langs).append("\n\n");
        sb.append("## 汇总\n\n");
        sb.append("| 指标 | 数值 |\n|---|---:|\n");
        sb.append("| 扫描来源数 | ").append(scan.sources.size()).append(" |\n");
        sb.append("| 必需 BMP 字符数 | ").append(scan.required.size()).append(" |\n");
        sb.append("| 回退链缺字数（总计） | ").append(missing.size()).append(" |\n");
        sb.append("| 其中：中文相关字符（CJK/Ext A/全角/中文标点） | ").append(missingCjk.size()).append(" |\n");
        sb.append("| 其中：其他文字（拉丁扩展、西里尔等） | ").append(missingOther.size()).append(" |\n");
        sb.append("| 辅助平面（Ext B+，libGDX char 不支持）码点数 | ").append(astral.size()).append(" |\n\n");
        sb.append("回退链：" + coverages.keySet() + " 的并集。\n\n");
        sb.append("## 逐字体覆盖\n\n");
        sb.append("| 字体 | cmap 条目 | 缺字数 | 缺失示例 |\n|---|---:|---:|---|\n");
        for (Map.Entry<String, CmapCoverage> e : coverages.entrySet()) {
            List<Integer> m = new ArrayList<Integer>();
            for (Integer cp : scan.required) {
                if (!e.getValue().covers(cp)) {
                    m.add(cp);
                }
            }
            sb.append("| ").append(e.getKey()).append(" | ").append(e.getValue().total()).append(" | ")
                    .append(m.size()).append(" | ").append(mdEscape(codePointsToString(m, 40))).append(" |\n");
        }
        sb.append("\n## 回退链缺失字符\n\n");
        sb.append("### 中文相关字符（验收项）\n\n");
        if (missingCjk.isEmpty()) {
            sb.append("无（0 个）。\n");
        } else {
            sb.append("```\n").append(codePointsToString(missingCjk, 1000)).append("\n```\n\n");
            sb.append("码点：").append(codePointHex(missingCjk)).append("\n");
        }
        sb.append("\n### 其他文字（非中文目标；运行时由游戏自带 Roboto/EBGaramond 末级回退兜底）\n\n");
        if (missingOther.isEmpty()) {
            sb.append("无。\n");
        } else {
            sb.append("```\n").append(codePointsToString(missingOther, 300)).append("\n```\n\n");
            sb.append("码点：").append(codePointHex(missingOther)).append("\n");
        }
        sb.append("\n## 辅助平面码点（不支持）\n\n");
        if (astral.isEmpty()) {
            sb.append("无。\n");
        } else {
            sb.append("```\n").append(codePointsToString(astral, 128)).append("\n```\n\n");
        }
        sb.append("\n## 扫描来源明细\n\n");
        sb.append("| 类型 | 来源 | 编码 | 字节 | BMP 字符数 | 辅助平面 | 重复 key | 续行 |\n|---|---|---|---:|---:|---:|---:|---:|\n");
        for (Map<String, Object> s : scan.sources) {
            sb.append("| ").append(s.get("kind")).append(" | ").append(mdEscape(String.valueOf(s.get("label"))))
                    .append(" | ").append(s.get("encoding")).append(" | ").append(s.get("bytes"))
                    .append(" | ").append(s.get("uniqueBmp")).append(" | ").append(s.get("astral"))
                    .append(" | ").append(s.get("duplicates")).append(" | ").append(s.get("continuations"))
                    .append(" |\n");
        }
        sb.append("\n> 说明：libGDX 1.10 的 `BitmapFont` / `GlyphLayout` 以 UTF-16 `char` 为索引，")
                .append("辅助平面字符（如 CJK 扩展 B）无法仅靠替换字体渲染；本报告将其单独列出。\n");
        return sb.toString();
    }

    private static String mdEscape(String s) {
        return s.replace("|", "\\|").replace("\n", " ");
    }

    private static byte[] readResource(String name) throws IOException {
        InputStream in = FontScan.class.getClassLoader().getResourceAsStream(name);
        if (in == null) {
            return null;
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    // ------------------------------------------------------------------ scanning

    static final class Scan {
        final List<String> langs;
        final boolean allLangs;
        final boolean includeData;
        final boolean includeMap;
        final Set<Integer> required = new TreeSet<Integer>();
        final Set<Integer> astral = new TreeSet<Integer>();
        final List<Map<String, Object>> sources = new ArrayList<Map<String, Object>>();

        Scan(List<String> langs, boolean allLangs, boolean includeData, boolean includeMap) {
            this.langs = langs;
            this.allLangs = allLangs;
            this.includeData = includeData;
            this.includeMap = includeMap;
        }

        void scanGameDir(Path gameDir) throws IOException {
            if (!Files.isDirectory(gameDir)) {
                System.err.println("Game dir not found: " + gameDir);
                return;
            }
            Path langRoot = gameDir.resolve("game/languages");
            if (Files.isDirectory(langRoot)) {
                List<Path> files = new ArrayList<Path>();
                collect(langRoot, files, new FileFilter() {
                    @Override
                    public boolean accept(Path p, String rel) {
                        return rel.endsWith(".properties") && selectedLang(rel);
                    }
                });
                Collections.sort(files);
                for (Path f : files) {
                    scanPropertiesFile("game", gameDir.relativize(f).toString().replace('\\', '/'), Files.readAllBytes(f));
                }
            }
            if (includeData) {
                Path[] dataDirs = {
                        gameDir.resolve("game/randomNames"),
                        gameDir.resolve("game/rulersRandom"),
                        gameDir.resolve("game/cities"),
                        gameDir.resolve("game/characters"),
                        gameDir.resolve("game/events"),
                        gameDir.resolve("game/civilizations")
                };
                for (Path dir : dataDirs) {
                    if (!Files.isDirectory(dir)) {
                        continue;
                    }
                    List<Path> files = new ArrayList<Path>();
                    collect(dir, files, textFiles());
                    Collections.sort(files);
                    for (Path f : files) {
                        scanTextFile("data", gameDir.relativize(f).toString().replace('\\', '/'), Files.readAllBytes(f));
                    }
                }
                Path civTxt = gameDir.resolve("game/Civilizations.txt");
                if (Files.isRegularFile(civTxt)) {
                    scanTextFile("data", "game/Civilizations.txt", Files.readAllBytes(civTxt));
                }
            }
            if (includeMap) {
                Path mapDir = gameDir.resolve("map");
                if (Files.isDirectory(mapDir)) {
                    List<Path> files = new ArrayList<Path>();
                    collect(mapDir, files, textFiles());
                    Collections.sort(files);
                    for (Path f : files) {
                        scanTextFile("map", gameDir.relativize(f).toString().replace('\\', '/'), Files.readAllBytes(f));
                    }
                }
            }
        }

        void scanExtra(Path extra) throws IOException {
            if (Files.isDirectory(extra)) {
                List<Path> files = new ArrayList<Path>();
                collect(extra, files, extraFiles());
                Collections.sort(files);
                for (Path f : files) {
                    scanExtraBytes(extra.getFileName() + "/" + extra.relativize(f).toString().replace('\\', '/'),
                            extra.relativize(f).toString().replace('\\', '/'), Files.readAllBytes(f));
                }
            } else if (Files.isRegularFile(extra) && extra.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) {
                // Community zips often mix GBK entry names with the UTF-8 flag or otherwise fail strict
                // JDK 17+ central-directory validation. Use a tolerant ZIP reader for scanning.
                for (ZipItem item : readZipLenient(extra, extraFiles())) {
                    scanExtraBytes(extra.getFileName() + "!" + item.name, item.name, item.data);
                }
            } else {
                System.err.println("Extra path not found: " + extra);
            }
        }

        private void scanExtraBytes(String label, String rel, byte[] data) {
            String r = rel.replace('\\', '/');
            if (r.endsWith(".properties")) {
                scanPropertiesFile("extra", label, data);
            } else {
                scanTextFile("extra", label, data);
            }
        }

        private boolean selectedLang(String rel) {
            String name = rel.substring(rel.lastIndexOf('/') + 1);
            if (name.equals("Bundle.properties")) {
                return true;
            }
            if (allLangs) {
                return true;
            }
            String rest = name.startsWith("Bundle_") ? name.substring(7) : name;
            int dot = rest.lastIndexOf('.');
            if (dot >= 0) {
                rest = rest.substring(0, dot);
            }
            return langs.contains(rest);
        }

        private void scanPropertiesFile(String kind, String label, byte[] data) {
            String enc = TextEncoding.detect(data);
            String text = TextEncoding.decode(data);
            PropertiesScanner.Result pr = PropertiesScanner.parse(text);
            Map<String, Object> s = baseSource(kind, label, enc, data.length, pr.allValuesText());
            s.put("duplicates", pr.duplicates.size());
            s.put("continuations", pr.continuations.size());
            if (!pr.duplicates.isEmpty()) {
                s.put("duplicateSample", new ArrayList<String>(pr.duplicates.subList(0, Math.min(10, pr.duplicates.size()))));
            }
            sources.add(s);
        }

        private void scanTextFile(String kind, String label, byte[] data) {
            String enc = TextEncoding.detect(data);
            String text = TextEncoding.decode(data);
            Map<String, Object> s = baseSource(kind, label, enc, data.length, text);
            s.put("duplicates", 0);
            s.put("continuations", 0);
            sources.add(s);
        }

        private Map<String, Object> baseSource(String kind, String label, String enc, int bytes, String text) {
            int beforeBmp = required.size();
            int beforeAstral = astral.size();
            for (int i = 0; i < text.length(); ) {
                int cp = text.codePointAt(i);
                i += Character.charCount(cp);
                if (cp < 0x20 || cp == 0x7F || cp == 0xFFFD) {
                    continue;
                }
                if (Character.isWhitespace(cp)) {
                    continue;
                }
                if (cp > 0xFFFF) {
                    astral.add(cp);
                    continue;
                }
                if (cp == 0xFEFF) {
                    continue;
                }
                required.add(cp);
            }
            Map<String, Object> s = new LinkedHashMap<String, Object>();
            s.put("kind", kind);
            s.put("label", label);
            s.put("encoding", enc);
            s.put("bytes", bytes);
            s.put("uniqueBmp", required.size() - beforeBmp);
            s.put("astral", astral.size() - beforeAstral);
            return s;
        }

        private static List<Path> collect(Path root, List<Path> out, FileFilter filter) {
            walk(root, root, out, filter);
            return out;
        }

        private static void walk(Path root, Path dir, List<Path> out, FileFilter filter) {
            File[] children = dir.toFile().listFiles();
            if (children == null) {
                return;
            }
            for (File f : children) {
                Path p = f.toPath();
                if (f.isDirectory()) {
                    String name = f.getName();
                    if (name.startsWith(".") || name.equals("_FAQ") || name.equals("images") || name.equals("imagesMissions")) {
                        continue;
                    }
                    walk(root, p, out, filter);
                } else if (filter.accept(p, root.relativize(p).toString().replace('\\', '/'))) {
                    out.add(p);
                }
            }
        }

        private static FileFilter extraFiles() {
            return new FileFilter() {
                @Override
                public boolean accept(Path p, String rel) {
                    String r = rel.replace('\\', '/');
                    if (r.startsWith("__MACOSX/") || r.startsWith(".") || r.contains("/.")) {
                        return false;
                    }
                    if (!(r.startsWith("game/") || r.startsWith("mods/"))) {
                        return false;
                    }
                    return hasTextExt(r);
                }
            };
        }

        private static FileFilter textFiles() {
            return new FileFilter() {
                @Override
                public boolean accept(Path p, String rel) {
                    return hasTextExt(rel);
                }
            };
        }

        private static boolean hasTextExt(String path) {
            String lower = path.toLowerCase(Locale.ROOT);
            for (String ext : TEXT_EXT) {
                if (lower.endsWith(ext)) {
                    return true;
                }
            }
            return false;
        }
    }

    interface FileFilter {
        boolean accept(Path path, String rel);
    }

    static final class ZipItem {
        final String name;
        final byte[] data;

        ZipItem(String name, byte[] data) {
            this.name = name;
            this.data = data;
        }
    }

    /** Tolerant ZIP reader: decodes legacy GBK/UTF-8 entry names and ignores strict CEN validation. */
    static List<ZipItem> readZipLenient(Path zip, FileFilter filter) throws IOException {
        List<ZipItem> out = new ArrayList<ZipItem>();
        java.io.RandomAccessFile raf = new java.io.RandomAccessFile(zip.toFile(), "r");
        try {
            long len = raf.length();
            int tailLen = (int) Math.min(len, 65557L);
            byte[] tail = new byte[tailLen];
            raf.seek(len - tailLen);
            raf.readFully(tail);
            int eocd = -1;
            for (int i = tailLen - 22; i >= 0; i--) {
                if (le32(tail, i) == 0x06054b50L) {
                    eocd = i;
                    break;
                }
            }
            if (eocd < 0) {
                throw new IOException("not a zip (EOCD not found): " + zip);
            }
            int total = le16(tail, eocd + 10);
            long cdSize = le32(tail, eocd + 12);
            long cdOff = le32(tail, eocd + 16);
            if (cdOff == 0xFFFFFFFFL || cdSize == 0xFFFFFFFFL) {
                throw new IOException("ZIP64 archives are not supported by FontScan; extract it or use a directory: " + zip);
            }
            byte[] cd = new byte[(int) cdSize];
            raf.seek(cdOff);
            raf.readFully(cd);
            int p = 0;
            for (int i = 0; i < total && p + 46 <= cd.length; i++) {
                if (le32(cd, p) != 0x02014b50L) {
                    break;
                }
                int flags = le16(cd, p + 8);
                int method = le16(cd, p + 10);
                long csize = le32(cd, p + 20);
                long usize = le32(cd, p + 24);
                int nameLen = le16(cd, p + 28);
                int extraLen = le16(cd, p + 30);
                int commentLen = le16(cd, p + 32);
                long localOff = le32(cd, p + 42);
                byte[] nameBytes = Arrays.copyOfRange(cd, p + 46, p + 46 + nameLen);
                String name = decodeZipName(nameBytes, (flags & 0x800) != 0);
                p += 46 + nameLen + extraLen + commentLen;
                if (name.endsWith("/") || csize == 0xFFFFFFFFL || localOff == 0xFFFFFFFFL || usize > 64L * 1024 * 1024) {
                    continue;
                }
                if (!filter.accept(Paths.get(name), name)) {
                    continue;
                }
                byte[] lh = new byte[30];
                raf.seek(localOff);
                raf.readFully(lh);
                if (le32(lh, 0) != 0x04034b50L) {
                    throw new IOException("bad local header for " + name + " in " + zip);
                }
                int ln = le16(lh, 26);
                int le = le16(lh, 28);
                raf.seek(localOff + 30L + ln + le);
                byte[] comp = new byte[(int) csize];
                raf.readFully(comp);
                byte[] data;
                if (method == 0) {
                    data = comp;
                } else if (method == 8) {
                    java.util.zip.Inflater inf = new java.util.zip.Inflater(true);
                    try {
                        inf.setInput(comp);
                        ByteArrayOutputStream bos = new ByteArrayOutputStream((int) Math.min(usize, 16 * 1024 * 1024));
                        byte[] buf = new byte[32768];
                        try {
                            while (!inf.finished()) {
                                int n = inf.inflate(buf);
                                if (n == 0) {
                                    if (inf.needsInput() || inf.needsDictionary()) {
                                        break;
                                    }
                                } else {
                                    bos.write(buf, 0, n);
                                }
                            }
                        } catch (java.util.zip.DataFormatException dfe) {
                            throw new IOException("corrupt zip entry " + name + " in " + zip, dfe);
                        }
                        data = bos.toByteArray();
                    } finally {
                        inf.end();
                    }
                } else {
                    continue;
                }
                out.add(new ZipItem(name, data));
            }
        } finally {
            raf.close();
        }
        return out;
    }

    private static String decodeZipName(byte[] b, boolean utf8Flag) {
        if (utf8Flag) {
            String s = TextEncoding.decodeStrict(b, StandardCharsets.UTF_8);
            if (s != null) {
                return s;
            }
        }
        String s = TextEncoding.decodeStrict(b, StandardCharsets.UTF_8);
        if (s != null) {
            return s;
        }
        s = TextEncoding.decodeStrict(b, java.nio.charset.Charset.forName("GB18030"));
        return s != null ? s : new String(b, StandardCharsets.ISO_8859_1);
    }

    private static int le16(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static long le32(byte[] b, int off) {
        return (long) (b[off] & 0xFF) | ((long) (b[off + 1] & 0xFF) << 8)
                | ((long) (b[off + 2] & 0xFF) << 16) | ((long) (b[off + 3] & 0xFF) << 24);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    // ------------------------------------------------------------------ tiny JSON writer

    @SuppressWarnings("unchecked")
    static String toJson(Object o, int indent) {
        StringBuilder sb = new StringBuilder();
        json(sb, o, indent);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void json(StringBuilder sb, Object o, int indent) {
        if (o == null) {
            sb.append("null");
        } else if (o instanceof String) {
            str(sb, (String) o);
        } else if (o instanceof Number || o instanceof Boolean) {
            sb.append(o);
        } else if (o instanceof Map) {
            Map<Object, Object> m = (Map<Object, Object>) o;
            if (m.isEmpty()) {
                sb.append("{}");
                return;
            }
            sb.append("{\n");
            int i = 0;
            for (Map.Entry<Object, Object> e : m.entrySet()) {
                pad(sb, indent + 2);
                str(sb, String.valueOf(e.getKey()));
                sb.append(": ");
                json(sb, e.getValue(), indent + 2);
                if (++i < m.size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            pad(sb, indent);
            sb.append('}');
        } else if (o instanceof List) {
            List<Object> l = (List<Object>) o;
            if (l.isEmpty()) {
                sb.append("[]");
                return;
            }
            sb.append("[\n");
            for (int i = 0; i < l.size(); i++) {
                pad(sb, indent + 2);
                json(sb, l.get(i), indent + 2);
                if (i + 1 < l.size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            pad(sb, indent);
            sb.append(']');
        } else {
            str(sb, String.valueOf(o));
        }
    }

    private static void pad(StringBuilder sb, int n) {
        for (int i = 0; i < n; i++) {
            sb.append(' ');
        }
    }

    private static void str(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }
}
