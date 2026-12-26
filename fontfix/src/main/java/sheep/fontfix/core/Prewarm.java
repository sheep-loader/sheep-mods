package sheep.fontfix.core;

import com.badlogic.gdx.files.FileHandle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Collects the characters that the active language bundles (plus the Chinese
 * bundles of other enabled mods) actually display. Prewarming exactly these
 * characters keeps startup fast while every additional character can still be
 * rasterized lazily on demand from the fallback chain.
 */
public final class Prewarm {
    private static final Set<Character> CHARS = new LinkedHashSet<Character>();
    private static final String PUNCT = "，。、；：？！“”‘’（）【】《》〈〉「」『』〔〕—…·～％＋－×÷＝￥";

    private Prewarm() {
    }

    public static String asciiPrintable() {
        StringBuilder sb = new StringBuilder(96);
        for (char c = 0x20; c <= 0x7E; c++) {
            sb.append(c);
        }
        return sb.toString();
    }

    public static String borderPrewarmChars() {
        return asciiPrintable() + PUNCT + "\u3000";
    }

    public static synchronized String collectChars() {
        CHARS.clear();
        addText(asciiPrintable() + PUNCT + "\u3000");
        String tag = GameBridge.languageTag();
        List<String> files = new ArrayList<String>();
        for (String dir : new String[]{"", "civilizations/", "loading/"}) {
            addFile(files, "game/languages/" + dir + "Bundle.properties");
            addFile(files, "game/languages/" + dir + "Bundle_" + tag + ".properties");
            addFile(files, "game/languages/" + dir + "Bundle_cn_sp.properties");
            addFile(files, "game/languages/" + dir + "Bundle_cn_tr.properties");
        }

        int filesRead = 0;
        int missingFiles = 0;
        int duplicateKeys = 0;
        int continuations = 0;
        int bytes = 0;
        Map<String, Integer> encodings = new LinkedHashMap<String, Integer>();
        List<String> reading = new ArrayList<String>();
        for (String rel : files) {
            FileHandle h = GameBridge.loadFile(rel);
            if (h == null || !h.exists() || h.isDirectory()) {
                missingFiles++;
                continue;
            }
            try {
                byte[] data = h.readBytes();
                bytes += data.length;
                String enc = TextEncoding.detect(data);
                Integer n = encodings.get(enc);
                encodings.put(enc, n == null ? 1 : n + 1);
                String text = TextEncoding.decode(data);
                PropertiesScanner.Result r = PropertiesScanner.parse(text);
                filesRead++;
                duplicateKeys += r.duplicates.size();
                continuations += r.continuations.size();
                // Collect displayed values only. The "charset"/"charset2" values are glyph
                // inventories, not UI strings; prewarming them would rasterize thousands of
                // unused characters and defeat the lazy atlas design.
                for (Map.Entry<String, String> e : r.entries.entrySet()) {
                    if ("charset".equals(e.getKey()) || "charset2".equals(e.getKey())) {
                        continue;
                    }
                    addText(e.getValue());
                }
                if ("cn_sp".equals(tag) || rel.contains("cn_sp") || rel.endsWith("loading/Bundle.properties")) {
                    reading.add(rel);
                }
            } catch (Throwable t) {
                Diagnostics.warn("[fontfix] unable to scan language file " + rel + ": " + t);
            }
        }
        StringBuilder chars = new StringBuilder(CHARS.size());
        for (Character c : CHARS) {
            chars.append(c.charValue());
        }
        lastChars = chars.toString();

        Map<String, Object> summary = new LinkedHashMap<String, Object>();
        summary.put("languageTag", tag);
        summary.put("filesRead", filesRead);
        summary.put("missingFiles", missingFiles);
        summary.put("bytes", bytes);
        summary.put("uniqueChars", CHARS.size());
        summary.put("duplicateKeys", duplicateKeys);
        summary.put("continuations", continuations);
        summary.put("encodings", encodings);
        summary.put("files", files);
        summary.put("message", "language=" + tag + ", files=" + filesRead + ", uniqueChars=" + CHARS.size()
                + ", duplicateKeys=" + duplicateKeys + ", continuations=" + continuations + ", encodings=" + encodings);
        Diagnostics.scanSummary(summary);
        return lastChars;
    }

    private static String lastChars = "";

    public static synchronized String lastChars() {
        return lastChars;
    }

    private static void addFile(List<String> files, String rel) {
        if (!files.contains(rel)) {
            files.add(rel);
        }
    }

    public static void addText(String text) {
        if (text == null) {
            return;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < 0x20 || c == 0x7F || Character.isSurrogate(c) || c == '\uFFFD' || c == '\uFEFF') {
                continue;
            }
            if (Character.isWhitespace(c) && c != ' ' && c != '\u3000') {
                continue;
            }
            int type = Character.getType(c);
            if (type == Character.FORMAT || type == Character.CONTROL || type == Character.UNASSIGNED) {
                continue;
            }
            CHARS.add(c);
        }
    }
}
