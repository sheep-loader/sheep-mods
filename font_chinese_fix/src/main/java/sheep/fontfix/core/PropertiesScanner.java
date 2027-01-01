package sheep.fontfix.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Properties parser modelled on libGDX's {@code PropertiesUtils.load}, which is
 * what {@code I18NBundle} uses for the game's language bundles.
 *
 * <p>It also records duplicate keys, continuation lines and parser anomalies so
 * diagnostics can explain why a string is present in a file but missing or
 * rendered with the wrong value in game.</p>
 */
public final class PropertiesScanner {
    private PropertiesScanner() {
    }

    public static final class Result {
        public final Map<String, String> entries = new LinkedHashMap<String, String>();
        public final List<String> duplicates = new ArrayList<String>();
        public final List<String> continuations = new ArrayList<String>();
        public int physicalLines;
        public int comments;
        public int blankLines;
        public int logicalEntries;

        public String allValuesText() {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : entries.entrySet()) {
                sb.append(e.getKey()).append('\n').append(e.getValue()).append('\n');
            }
            return sb.toString();
        }
    }

    public static Result parse(String text) {
        Result result = new Result();
        if (text == null || text.isEmpty()) {
            return result;
        }
        if (text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        String[] lines = text.split("\r\n|\r|\n", -1);
        result.physicalLines = lines.length;
        String currentKey = null;
        StringBuilder currentValue = null;
        List<String> currentRaw = new ArrayList<String>();
        for (String raw : lines) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                result.blankLines++;
                currentKey = flush(result, currentKey, currentValue, currentRaw, null);
                currentValue = null;
                currentRaw.clear();
                continue;
            }
            if (trimmed.startsWith("#") || trimmed.startsWith("!")) {
                result.comments++;
                currentKey = flush(result, currentKey, currentValue, currentRaw, null);
                currentValue = null;
                currentRaw.clear();
                continue;
            }
            int sep = findSeparator(raw);
            if (sep >= 0) {
                currentKey = flush(result, currentKey, currentValue, currentRaw, null);
                currentRaw.clear();
                currentKey = unescape(raw.substring(0, sep).trim());
                currentValue = new StringBuilder(unescape(raw.substring(sep + 1).trim()));
                if (currentKey.isEmpty()) {
                    currentKey = null;
                    currentValue = null;
                }
            } else if (currentKey != null) {
                // libGDX treats a separator-less line as a continuation of the previous value.
                result.continuations.add("after " + currentKey + ": " + raw);
                currentValue.append('\n').append(unescape(raw));
                currentRaw.add(raw);
            } else {
                result.continuations.add("orphan line: " + raw);
            }
        }
        flush(result, currentKey, currentValue, currentRaw, null);
        return result;
    }

    private static String flush(Result result, String key, StringBuilder value, List<String> raw, Object ignored) {
        if (key == null) {
            return null;
        }
        result.logicalEntries++;
        if (result.entries.containsKey(key)) {
            result.duplicates.add(key);
        }
        result.entries.put(key, value == null ? "" : value.toString());
        return null;
    }

    private static int findSeparator(String line) {
        boolean escaped = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\') {
                escaped = true;
                continue;
            }
            if (c == '=' || c == ':') {
                return i;
            }
        }
        return -1;
    }

    public static String unescape(String s) {
        if (s.indexOf('\\') < 0) {
            return s;
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) {
                out.append(c);
                continue;
            }
            char n = s.charAt(++i);
            switch (n) {
                case 't': out.append('\t'); break;
                case 'n': out.append('\n'); break;
                case 'r': out.append('\r'); break;
                case 'f': out.append('\f'); break;
                case 'u':
                    if (i + 4 < s.length()) {
                        try {
                            out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (NumberFormatException e) {
                            out.append('u');
                        }
                    } else {
                        out.append('u');
                    }
                    break;
                default:
                    out.append(n);
                    break;
            }
        }
        return out.toString();
    }
}
