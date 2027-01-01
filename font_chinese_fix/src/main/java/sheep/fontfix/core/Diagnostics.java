package sheep.fontfix.core;

import sheep.loader.api.SheepLogger;
import sheep.loader.json.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Collects missing glyphs, fallback usage and font atlas statistics. */
public final class Diagnostics {
    private static final Object LOCK = new Object();
    private static final Map<Integer, String> MISSING = new LinkedHashMap<Integer, String>();
    private static final Map<String, Integer> FALLBACK_HITS = new LinkedHashMap<String, Integer>();
    private static final List<Map<String, Object>> FONTS = new ArrayList<Map<String, Object>>();
    private static final Set<String> WARNED = new LinkedHashSet<String>();
    private static final Map<String, Object> SCAN = new LinkedHashMap<String, Object>();
    private static SheepLogger logger;
    private static Path reportFile;
    private static boolean verbose = true;
    private static long startedNanos = System.nanoTime();

    private Diagnostics() {
    }

    public static void init(SheepLogger log, Path configDir) {
        logger = log;
        reportFile = configDir == null ? null : configDir.resolve("report.json");
        startedNanos = System.nanoTime();
    }

    public static void setVerbose(boolean v) {
        verbose = v;
    }

    public static void info(String msg) {
        SheepLogger l = logger;
        if (l != null) {
            l.info(msg);
        }
    }

    public static void warn(String msg) {
        SheepLogger l = logger;
        if (l != null) {
            l.warn(msg);
        }
    }

    public static void error(String msg, Throwable t) {
        SheepLogger l = logger;
        if (l != null) {
            l.error(msg, t);
        }
    }

    public static void missing(char c, String triedFaces) {
        int cp = c;
        synchronized (LOCK) {
            if (!MISSING.containsKey(cp)) {
                MISSING.put(cp, triedFaces);
                if (verbose && logger != null) {
                    logger.warn("[fontfix] missing glyph U+" + String.format("%04X", cp)
                            + " '" + c + "' (tried: " + triedFaces + ")");
                }
            }
        }
    }

    public static void fallback(String faceLabel) {
        synchronized (LOCK) {
            Integer n = FALLBACK_HITS.get(faceLabel);
            FALLBACK_HITS.put(faceLabel, n == null ? 1 : n + 1);
        }
    }

    public static void fontCreated(Map<String, Object> stat) {
        synchronized (LOCK) {
            FONTS.add(stat);
        }
        if (verbose) {
            info("[fontfix] font " + stat.get("role") + " '" + stat.get("requested") + "' size=" + stat.get("size")
                    + " primary=" + stat.get("primary") + " glyphs=" + stat.get("glyphs")
                    + " pages=" + stat.get("pages") + " pageSize=" + stat.get("pageSize")
                    + " fallback=" + stat.get("fallbackGlyphs") + " timeMs=" + stat.get("timeMs"));
        }
    }

    public static void scanSummary(Map<String, Object> summary) {
        synchronized (LOCK) {
            SCAN.clear();
            SCAN.putAll(summary);
        }
        if (summary.containsKey("message")) {
            info("[fontfix] scan: " + summary.get("message"));
        }
    }

    public static int missingCount() {
        synchronized (LOCK) {
            return MISSING.size();
        }
    }

    public static Map<String, Object> snapshot() {
        synchronized (LOCK) {
            Map<String, Object> out = new LinkedHashMap<String, Object>();
            out.put("missingCount", MISSING.size());
            List<Map<String, Object>> missing = new ArrayList<Map<String, Object>>();
            for (Map.Entry<Integer, String> e : MISSING.entrySet()) {
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("codePoint", "U+" + String.format("%04X", e.getKey()));
                m.put("character", new String(Character.toChars(e.getKey())));
                m.put("triedFaces", e.getValue());
                missing.add(m);
            }
            out.put("missing", missing);
            out.put("fallbackHits", new LinkedHashMap<String, Object>(FALLBACK_HITS));
            out.put("fonts", new ArrayList<Map<String, Object>>(FONTS));
            out.put("scan", new LinkedHashMap<String, Object>(SCAN));
            out.put("uptimeMs", (System.nanoTime() - startedNanos) / 1000000L);
            return out;
        }
    }

    public static void writeReport() {
        Path file = reportFile;
        if (file == null) {
            return;
        }
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.write(file, Json.stringify(snapshot(), true).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            warn("[fontfix] unable to write report " + file + ": " + e);
        }
    }

    /** Returns a summary line for the log. */
    public static String summaryLine() {
        synchronized (LOCK) {
            return "fonts=" + FONTS.size() + ", missing=" + MISSING.size() + ", fallbacks=" + FALLBACK_HITS;
        }
    }
}
