package sheep.fontfix.core;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import sheep.loader.json.Json;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Diagnostic-only atlas experiments, enabled with SHEEP_FONTFIX_STRESS=1.
 * Runs inside the real game JVM (with OpenGL) so libGDX FreeType/PixmapPacker
 * behaviour can be measured rather than guessed.
 */
public final class AtlasRepro {
    private static boolean ran;

    private AtlasRepro() {
    }

    public static void runIfRequested(Path configDir) {
        String flag = System.getProperty("sheep.fontfix.stress", System.getenv("SHEEP_FONTFIX_STRESS"));
        if (ran || flag == null || !("1".equals(flag) || "true".equalsIgnoreCase(flag))) {
            return;
        }
        ran = true;
        Map<String, Object> report = new LinkedHashMap<String, Object>();
        report.put("description", "Vanilla libGDX 1.10 eager/incremental FreeType atlas reproduction vs Sheep FontFix composite font");
        List<Map<String, Object>> tests = new ArrayList<Map<String, Object>>();
        report.put("tests", tests);
        Path font = configDir.resolve("fonts").resolve(FontEngine.FONT_SERIF_BOLD);
        int oldMax = FreeTypeFontGenerator.getMaxTextureSize();
        try {
            FreeTypeFontGenerator.setMaxTextureSize(1024);
            // Scenario 1: vanilla eager UI-sized font, increasing character counts.
            for (int n : new int[]{500, 2000, 5000, 9000, 20000}) {
                tests.add(eager("vanilla-eager-1024-size20", font, 20, 0f, n));
            }
            // Scenario 2: the game's map-label setup (size 128 + border): cost scales with pages.
            for (int n : new int[]{200, 600, 1200}) {
                tests.add(eager("vanilla-eager-1024-size128-border2", font, 128, 2f, n));
            }
            // Scenario 3: vanilla incremental generation + cache created before extra pages exist.
            tests.add(incrementalCacheBug(font));
            // Scenario 4: our composite/lazy font from the live game.
            tests.add(ours());
        } catch (Throwable t) {
            Diagnostics.error("[fontfix][stress] experiment failed", t);
            report.put("fatal", String.valueOf(t));
        } finally {
            FreeTypeFontGenerator.setMaxTextureSize(oldMax);
        }
        try {
            Files.write(configDir.resolve("stress-report.json"),
                    Json.stringify(report, true).getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix][stress] unable to write stress-report.json: " + t);
        }
    }

    private static String cjk(int startOffset, int n) {
        StringBuilder sb = new StringBuilder(n);
        int cp = 0x4E00 + startOffset;
        while (sb.length() < n && cp <= 0x9FFF) {
            sb.append((char) cp++);
        }
        return sb.toString();
    }

    private static Map<String, Object> eager(String name, Path fontFile, int size, float borderWidth, int n) {
        String chars = cjk(0, n);
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("scenario", name);
        r.put("characters", n);
        r.put("size", size);
        r.put("borderWidth", borderWidth);
        FreeTypeFontGenerator gen = null;
        BitmapFont font = null;
        long t0 = System.nanoTime();
        try {
            gen = new FreeTypeFontGenerator(new FileHandle(fontFile.toFile()));
            FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
            p.size = size;
            p.characters = chars;
            p.color = Color.WHITE;
            p.kerning = false;
            p.minFilter = Texture.TextureFilter.Linear;
            p.magFilter = Texture.TextureFilter.Linear;
            if (borderWidth > 0f) {
                p.borderWidth = borderWidth;
                p.borderColor = Color.BLACK;
            }
            font = gen.generateFont(p);
            long ms = (System.nanoTime() - t0) / 1000000L;
            int missing = 0;
            BitmapFont.BitmapFontData d = font.getData();
            for (int i = 0; i < chars.length(); i++) {
                if (d.getGlyph(chars.charAt(i)) == null) {
                    missing++;
                }
            }
            int pages = font.getRegions().size;
            r.put("timeMs", ms);
            r.put("pages", pages);
            r.put("pageSize", 1024);
            r.put("atlasMiB", pages * 4L);
            r.put("missingGlyphs", missing);
            r.put("result", "ok");
            Diagnostics.info("[fontfix][stress] " + name + " chars=" + n + " pages=" + pages + " atlasMiB=" + (pages * 4L)
                    + " missing=" + missing + " timeMs=" + ms);
        } catch (Throwable t) {
            r.put("result", "failed");
            r.put("error", t.getClass().getSimpleName() + ": " + t.getMessage());
            Diagnostics.info("[fontfix][stress] " + name + " chars=" + n + " FAILED " + t);
        } finally {
            if (font != null) {
                try {
                    font.dispose();
                } catch (Throwable ignored) {
                }
            }
            if (gen != null) {
                try {
                    gen.dispose();
                } catch (Throwable ignored) {
                }
            }
        }
        return r;
    }

    private static Map<String, Object> incrementalCacheBug(Path fontFile) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("scenario", "vanilla-incremental-size40-cache-created-before-new-page");
        FreeTypeFontGenerator gen = null;
        BitmapFont font = null;
        long t0 = System.nanoTime();
        try {
            gen = new FreeTypeFontGenerator(new FileHandle(fontFile.toFile()));
            FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
            p.size = 40;
            p.characters = "A";
            p.incremental = true;
            p.color = Color.WHITE;
            p.kerning = false;
            p.minFilter = Texture.TextureFilter.Linear;
            p.magFilter = Texture.TextureFilter.Linear;
            font = gen.generateFont(p);
            BitmapFontCache cache = font.getCache();
            int initialPages = font.getRegions().size;
            char target = 0;
            BitmapFont.BitmapFontData d = font.getData();
            for (int cp = 0x4E00; cp <= 0x9FFF; cp++) {
                char c = (char) cp;
                BitmapFont.Glyph g = d.getGlyph(c);
                if (font.getRegions().size > initialPages && g != null && g.page >= initialPages) {
                    target = c;
                    break;
                }
            }
            r.put("initialPages", initialPages);
            r.put("pagesAfterLazyGlyphs", font.getRegions().size);
            r.put("targetGlyphPage", target == 0 ? -1 : d.getGlyph(target).page);
            r.put("result", target == 0 ? "no-second-page-reached" : "reached");
            if (target != 0) {
                try {
                    cache.clear();
                    cache.addText(String.valueOf(target), 0f, 0f);
                    r.put("cacheAfterNewPage", "ok");
                } catch (Throwable t) {
                    r.put("cacheAfterNewPage", "threw " + t.getClass().getName() + ": " + t.getMessage());
                }
            }
            r.put("timeMs", (System.nanoTime() - t0) / 1000000L);
            Diagnostics.info("[fontfix][stress] incremental-cache-bug initialPages=" + initialPages
                    + " finalPages=" + font.getRegions().size + " cacheAddAfterNewPage=" + r.get("cacheAfterNewPage"));
        } catch (Throwable t) {
            r.put("result", "failed");
            r.put("error", String.valueOf(t));
            Diagnostics.info("[fontfix][stress] incremental-cache-bug FAILED " + t);
        } finally {
            if (font != null) {
                try {
                    font.dispose();
                } catch (Throwable ignored) {
                }
            }
            if (gen != null) {
                try {
                    gen.dispose();
                } catch (Throwable ignored) {
                }
            }
        }
        return r;
    }

    private static Map<String, Object> ours() {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("scenario", "sheep-fontfix-composite-lazy-after-cache-created");
        try {
            Object raw = GameBridge.rendererFontMain(0);
            if (!(raw instanceof BitmapFont)) {
                r.put("result", "no-game-font");
                return r;
            }
            BitmapFont font = (BitmapFont) raw;
            if (!(font.getData() instanceof LazyCompositeFontData)) {
                r.put("result", "not-a-managed-font");
                return r;
            }
            LazyCompositeFontData data = (LazyCompositeFontData) font.getData();
            int beforePages = data.activePages();
            StringBuilder text = new StringBuilder();
            long t0 = System.nanoTime();
            int requested = 0;
            for (int cp = 0x5000; cp < 0x9000 && requested < 2000; cp++) {
                char c = (char) cp;
                if (Character.UnicodeBlock.of(c) != Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) {
                    continue;
                }
                BitmapFont.Glyph g = data.getGlyph(c);
                if (g != null && g.width > 0) {
                    text.append(c);
                    requested++;
                }
            }
            BitmapFontCache cache = font.getCache(); // also syncs pending pages on the render thread
            String cacheResult;
            try {
                cache.clear();
                cache.addText(text, 0f, 0f);
                cacheResult = "ok";
            } catch (Throwable t) {
                cacheResult = "threw " + t.getClass().getName() + ": " + t.getMessage();
            } finally {
                cache.clear();
            }
            r.put("newGlyphsRequested", requested);
            r.put("pagesBefore", beforePages);
            r.put("pagesAfter", data.activePages());
            r.put("pageCapacityReserved", LazyCompositeFontData.RESERVED_PAGES);
            r.put("cacheAfterNewPages", cacheResult);
            r.put("timeMs", (System.nanoTime() - t0) / 1000000L);
            r.put("result", "ok");
            Diagnostics.info("[fontfix][stress] sheep-fontfix-lazy afterCacheCreated glyphs=" + requested
                    + " pages=" + beforePages + "->" + data.activePages() + " cache=" + cacheResult);
        } catch (Throwable t) {
            r.put("result", "failed");
            r.put("error", String.valueOf(t));
            Diagnostics.info("[fontfix][stress] sheep-fontfix-lazy FAILED " + t);
        }
        return r;
    }
}
