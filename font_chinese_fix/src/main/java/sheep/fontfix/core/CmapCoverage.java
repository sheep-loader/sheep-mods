package sheep.fontfix.core;

import java.io.IOException;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;

/**
 * Minimal OpenType/TrueType cmap reader (formats 4 and 12). Used by the offline
 * scanner and tests so glyph coverage can be verified without starting the game
 * or loading native FreeType libraries.
 */
public final class CmapCoverage {
    private final BitSet bmp = new BitSet(0x10000);
    private final Set<Integer> astral = new HashSet<Integer>();
    private int total;

    private CmapCoverage() {
    }

    public boolean covers(int codePoint) {
        if (codePoint < 0) {
            return false;
        }
        if (codePoint <= 0xFFFF) {
            return bmp.get(codePoint);
        }
        return astral.contains(codePoint);
    }

    public boolean covers(char c) {
        return bmp.get(c);
    }

    public int total() {
        return total;
    }

    public static CmapCoverage parse(byte[] font) throws IOException {
        if (font == null || font.length < 12) {
            throw new IOException("not an OpenType font (too short)");
        }
        int sfnt = (int) u32(font, 0);
        if (sfnt == 0x74746366) { // 'ttcf' collections are not used by the bundled fonts
            throw new IOException("TrueType collections are not supported; extract a single face first");
        }
        if (sfnt != 0x4F54544F && sfnt != 0x00010000 && sfnt != 0x74727565) { // OTTO, 1.0, true
            throw new IOException("unsupported sfnt version 0x" + Integer.toHexString(sfnt));
        }
        int numTables = u16(font, 4);
        int cmapOffset = -1;
        for (int i = 0; i < numTables; i++) {
            int rec = 12 + i * 16;
            if (rec + 16 > font.length) {
                break;
            }
            if (font[rec] == 'c' && font[rec + 1] == 'm' && font[rec + 2] == 'a' && font[rec + 3] == 'p') {
                cmapOffset = (int) u32(font, rec + 8);
                break;
            }
        }
        if (cmapOffset < 0 || cmapOffset + 4 > font.length) {
            throw new IOException("cmap table not found");
        }
        int nSub = u16(font, cmapOffset + 2);
        CmapCoverage cov = new CmapCoverage();
        boolean parsed = false;
        for (int i = 0; i < nSub; i++) {
            int rec = cmapOffset + 4 + i * 8;
            if (rec + 8 > font.length) {
                break;
            }
            int platform = u16(font, rec);
            int encoding = u16(font, rec + 2);
            int sub = cmapOffset + (int) u32(font, rec + 4);
            if (sub < 0 || sub + 2 > font.length) {
                continue;
            }
            int format = u16(font, sub);
            boolean unicode = platform == 0 || (platform == 3 && (encoding == 1 || encoding == 10));
            if (!unicode) {
                continue;
            }
            if (format == 12) {
                if (parseFormat12(font, sub, cov)) {
                    parsed = true;
                }
            } else if (format == 4) {
                if (parseFormat4(font, sub, cov)) {
                    parsed = true;
                }
            }
        }
        if (!parsed) {
            throw new IOException("no supported Unicode cmap subtable (format 4/12)");
        }
        cov.recount();
        return cov;
    }

    private void add(int cp) {
        if (cp < 0) {
            return;
        }
        if (cp <= 0xFFFF) {
            bmp.set(cp);
        } else if (cp <= 0x10FFFF) {
            astral.add(cp);
        }
    }

    private void recount() {
        total = bmp.cardinality() + astral.size();
    }

    private static boolean parseFormat4(byte[] f, int off, CmapCoverage out) {
        int length = u16(f, off + 2);
        if (length < 16 || off + length > f.length) {
            return false;
        }
        int segCount = u16(f, off + 6) / 2;
        int endBase = off + 14;
        int startBase = endBase + segCount * 2 + 2;
        int deltaBase = startBase + segCount * 2;
        int rangeBase = deltaBase + segCount * 2;
        if (rangeBase + segCount * 2 > off + length) {
            return false;
        }
        for (int i = 0; i < segCount; i++) {
            int end = u16(f, endBase + i * 2);
            int start = u16(f, startBase + i * 2);
            int delta = (short) u16(f, deltaBase + i * 2);
            int range = u16(f, rangeBase + i * 2);
            if (start > end) {
                continue;
            }
            for (int cp = start; cp <= end && cp != 0xFFFF; cp++) {
                int glyph;
                if (range == 0) {
                    glyph = (cp + delta) & 0xFFFF;
                } else {
                    int addr = rangeBase + i * 2 + range + (cp - start) * 2;
                    if (addr + 2 > off + length) {
                        continue;
                    }
                    glyph = u16(f, addr);
                    if (glyph != 0) {
                        glyph = (glyph + delta) & 0xFFFF;
                    }
                }
                if (glyph != 0) {
                    out.add(cp);
                }
            }
        }
        return true;
    }

    private static boolean parseFormat12(byte[] f, int off, CmapCoverage out) {
        if (off + 16 > f.length) {
            return false;
        }
        long length = u32(f, off + 4);
        if (length < 16 || off + length > f.length) {
            return false;
        }
        long nGroups = u32(f, off + 12);
        if (nGroups > 100000) {
            return false;
        }
        for (int i = 0; i < nGroups; i++) {
            int rec = off + 16 + i * 12;
            if (rec + 12 > off + length) {
                break;
            }
            int start = (int) u32(f, rec);
            int end = (int) u32(f, rec + 4);
            int startGlyph = (int) u32(f, rec + 8);
            if (start > end || end > 0x10FFFF) {
                continue;
            }
            for (int cp = start; cp <= end; cp++) {
                int glyph = startGlyph + (cp - start);
                if (glyph != 0) {
                    out.add(cp);
                }
            }
        }
        return true;
    }

    private static int u16(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static long u32(byte[] b, int off) {
        return ((long) (b[off] & 0xFF) << 24) | ((long) (b[off + 1] & 0xFF) << 16)
                | ((long) (b[off + 2] & 0xFF) << 8) | (long) (b[off + 3] & 0xFF);
    }
}
