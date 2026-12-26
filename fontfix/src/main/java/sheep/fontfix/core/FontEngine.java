package sheep.fontfix.core;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import sheep.loader.api.LoaderContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds game fonts with a fallback chain and lazy multi-page glyph atlas.
 * It never reads or redistributes game fonts as mod resources: primary faces
 * are loaded at runtime from the game directory, bundled OFL Noto faces are
 * extracted from this mod into the per-mod config directory.
 */
public final class FontEngine {
    public static final String FONT_SANS_REGULAR = "NotoSansSC-Regular.otf";
    public static final String FONT_SANS_BOLD = "NotoSansSC-Bold.otf";
    public static final String FONT_SERIF_BOLD = "NotoSerifSC-Bold.otf";

    private static Path sansRegular;
    private static Path sansBold;
    private static Path serifBold;
    private static String prewarmChars;
    private static boolean prewarmEnabled = true;

    private FontEngine() {
    }

    public static synchronized void init(LoaderContext ctx, Path configDir, boolean prewarm) throws IOException {
        prewarmEnabled = prewarm;
        Path fontDir = configDir.resolve("fonts");
        Files.createDirectories(fontDir);
        sansRegular = extract(ctx, "META-INF/sheep-fontfix/fonts/" + FONT_SANS_REGULAR, fontDir.resolve(FONT_SANS_REGULAR));
        sansBold = extract(ctx, "META-INF/sheep-fontfix/fonts/" + FONT_SANS_BOLD, fontDir.resolve(FONT_SANS_BOLD));
        serifBold = extract(ctx, "META-INF/sheep-fontfix/fonts/" + FONT_SERIF_BOLD, fontDir.resolve(FONT_SERIF_BOLD));
        // Validate the bundled fonts early with the pure-Java cmap parser.
        for (Path p : new Path[]{sansRegular, sansBold, serifBold}) {
            CmapCoverage.parse(Files.readAllBytes(p));
        }
        // Collection is deferred until the first font load: by then the loader has built its
        // overlay and the game has read its language settings.
        prewarmChars = null;
    }

    public static boolean prewarmEnabled() {
        return prewarmEnabled;
    }

    public static synchronized String prewarmChars() {
        if (prewarmChars == null) {
            prewarmChars = prewarmEnabled ? Prewarm.collectChars() : " ";
            Diagnostics.writeReport();
        }
        return prewarmChars;
    }

    private static Path extract(LoaderContext ctx, String resource, Path target) throws IOException {
        byte[] data = ctx.readResource(resource);
        if (data == null) {
            // Fallback for unusual classloader setups: read from our own jar.
            java.io.InputStream in = FontEngine.class.getClassLoader().getResourceAsStream(resource);
            if (in == null) {
                throw new IOException("bundled font resource missing: " + resource);
            }
            try {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                data = out.toByteArray();
            } finally {
                in.close();
            }
        }
        if (Files.isRegularFile(target)) {
            byte[] old = Files.readAllBytes(target);
            if (old.length == data.length && MessageDigest.isEqual(sha256(old), sha256(data))) {
                return target;
            }
        }
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
        Files.write(tmp, data);
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean looksBold(String fontName) {
        if (fontName == null) {
            return false;
        }
        String s = fontName.toLowerCase(Locale.ROOT);
        return s.contains("bold") || s.contains("black") || s.contains("heavy") || s.contains("medium") || s.contains("粗") || s.contains("黑");
    }

    /** Creates a UI / army font. Returns null when even the bundled fallback failed. */
    public static BitmapFont createUiFont(String fontName, int requestedSize, boolean army) {
        int size = GameBridge.resolveMainFontSize(requestedSize);
        FaceSource.Style style = new FaceSource.Style();
        style.color = Color.WHITE;
        style.kerning = true;
        boolean bold = looksBold(fontName);
        List<Path> fallbacks = new ArrayList<Path>();
        if (bold) {
            fallbacks.add(sansBold);
            fallbacks.add(serifBold);
        } else {
            fallbacks.add(sansRegular);
            fallbacks.add(serifBold);
        }
        // Final fallback for Latin Extended (e.g. Polish/Lithuanian names): the game's own Roboto,
        // read at runtime from the game directory and never redistributed with this mod.
        String latinFallback = bold ? "Roboto-Bold.ttf" : "Roboto-Regular.ttf";
        return build(army ? "army" : "ui", fontName, size, style, fallbacks, latinFallback, false, prewarmChars());
    }

    /** Creates the map-label font: fixed-width glyphs, border, serif fallback, lazy CJK. */
    public static BitmapFont createBorderFont(String fontName) {
        GameBridge.BorderSettings bs = GameBridge.borderSettings();
        FaceSource.Style style = new FaceSource.Style();
        style.color = GameBridge.color(bs.r, bs.g, bs.b, bs.a);
        style.borderColor = GameBridge.color(bs.borderR, bs.borderG, bs.borderB, bs.borderA);
        style.borderWidth = Math.max(0f, bs.borderWidth);
        style.kerning = false;
        List<Path> fallbacks = new ArrayList<Path>();
        fallbacks.add(serifBold);
        fallbacks.add(sansBold);
        String borderSmall = Prewarm.borderPrewarmChars();
        // Vanilla map labels use EBGaramond ExtraBold; keep it as the final Latin Extended fallback
        // so names containing e.g. Polish diacritics still render when a translation mod swapped
        // the primary map font for a Chinese calligraphy face.
        return build("border", fontName, Math.max(6, bs.size), style, fallbacks, "EBGaramond-ExtraBold.ttf", true, borderSmall);
    }

    private static BitmapFont build(String role, String requestedFont, int size, FaceSource.Style style,
                                    List<Path> fallbacks, String latinFallback, boolean fixedWidth, String prewarm) {
        long start = System.nanoTime();
        List<FaceSource> faces = new ArrayList<FaceSource>();
        FaceSource primary = null;
        FaceSource.Style faceStyle = style.copy();
        // Primary face: whatever the active language / other mods selected, read from game FS.
        if (requestedFont != null && !requestedFont.trim().isEmpty()) {
            FileHandle ph = GameBridge.loadFile("game/fonts/" + requestedFont.trim());
            primary = tryFace("game:" + requestedFont.trim(), false, ph, size, faceStyle);
        }
        if (primary == null) {
            // Mirror vanilla Roboto fallback, then bundled Sans if the game font is unavailable.
            String roboto = looksBold(requestedFont) ? "Roboto-Bold.ttf" : "Roboto-Regular.ttf";
            FileHandle rh = GameBridge.loadFile("game/fonts/" + roboto);
            primary = tryFace("game:" + roboto, false, rh, size, faceStyle);
        }
        if (primary == null) {
            primary = tryFace("bundled:" + fontFile(fallbacks.isEmpty() ? sansRegular : fallbacks.get(0)).getFileName(),
                    false, new FileHandle(fallbacks.isEmpty() ? sansRegular.toFile() : fallbacks.get(0).toFile()), size, faceStyle);
        }
        if (primary == null) {
            Diagnostics.error("[fontfix] no usable primary font for " + role + " (" + requestedFont + ")", null);
            return null;
        }
        faces.add(primary);
        for (Path fb : fallbacks) {
            if (fb == null) {
                continue;
            }
            String label = "bundled:" + fb.getFileName().toString();
            FaceSource s = tryFace(label, true, new FileHandle(fb.toFile()), size, faceStyle);
            if (s != null) {
                faces.add(s);
            }
        }
        if (latinFallback != null && !latinFallback.equalsIgnoreCase(String.valueOf(requestedFont).trim())) {
            FileHandle lh = GameBridge.loadFile("game/fonts/" + latinFallback);
            FaceSource s = tryFace("game:" + latinFallback, true, lh, size, faceStyle);
            if (s != null) {
                faces.add(s);
            }
        }
        if (faces.size() == 1) {
            Diagnostics.warn("[fontfix] no bundled fallback face loaded for " + role);
        }

        String warm = prewarm == null ? "" : prewarm;
        if (warm.indexOf(' ') < 0) {
            warm = " " + warm;
        }
        // Include printable ASCII in every UI font so measurements and basic labels never rasterize mid-frame.
        if (!"border".equals(role)) {
            warm = Prewarm.asciiPrintable() + "\u3000" + warm;
        }

        int cell = size + (int) Math.ceil(style.borderWidth) * 2 + 4;
        int count = Math.max(64, warm.length() + 64);
        double needed = (double) cell * (double) cell * (double) count * 1.10d;
        int pageSize = 512;
        while ((double) pageSize * (double) pageSize < needed && pageSize < 2048) {
            pageSize <<= 1;
        }

        PixmapPacker packer = null;
        LazyCompositeFontData data = null;
        try {
            packer = new PixmapPacker(pageSize, pageSize, Pixmap.Format.RGBA8888, 1, false,
                    new PixmapPacker.SkylineStrategy());
            packer.setPackToTexture(false);
            Array<TextureRegion> regions = new Array<TextureRegion>(LazyCompositeFontData.RESERVED_PAGES);
            for (int i = 0; i < LazyCompositeFontData.RESERVED_PAGES; i++) {
                regions.add(new TextureRegion());
            }
            data = new LazyCompositeFontData(role, size, faces, primary, packer, regions,
                    LazyCompositeFontData.RESERVED_PAGES, fixedWidth, style);
            data.initPrimary(warm);
            data.prewarm(warm);
            ManagedBitmapFont font = new ManagedBitmapFont(data, regions);

            Map<String, Object> stat = new LinkedHashMap<String, Object>();
            stat.put("role", role);
            stat.put("requested", requestedFont);
            stat.put("primary", primary.label);
            stat.put("size", size);
            stat.put("prewarmChars", warm.length());
            stat.put("glyphs", countGlyphs(data));
            stat.put("lazyGlyphs", data.lazyGlyphs());
            stat.put("fallbackGlyphs", data.fallbackGlyphs());
            stat.put("pages", data.activePages());
            stat.put("pageSize", pageSize);
            stat.put("fixedWidth", fixedWidth);
            if (fixedWidth) {
                stat.put("fixedAdvance", data.fixedAdvance());
            }
            stat.put("timeMs", (System.nanoTime() - start) / 1000000L);
            Diagnostics.fontCreated(stat);
            return font;
        } catch (Throwable t) {
            Diagnostics.error("[fontfix] failed to build " + role + " font '" + requestedFont + "' size=" + size, t);
            if (data != null) {
                data.dispose();
            } else {
                if (packer != null) {
                    try {
                        packer.dispose();
                    } catch (Throwable ignored) {
                    }
                }
                for (FaceSource f : faces) {
                    f.dispose();
                }
            }
            return null;
        }
    }

    private static Path fontFile(Path p) {
        return p;
    }

    private static FaceSource tryFace(String label, boolean fallback, FileHandle handle, int size, FaceSource.Style style) {
        if (handle == null) {
            return null;
        }
        try {
            if (!handle.exists() || handle.isDirectory()) {
                return null;
            }
            return new FaceSource(label, fallback, handle, size, style);
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] unable to open font face " + label + ": " + t);
            return null;
        }
    }

    private static int countGlyphs(BitmapFont.BitmapFontData data) {
        int n = 0;
        for (BitmapFont.Glyph[] row : data.glyphs) {
            if (row == null) {
                continue;
            }
            for (BitmapFont.Glyph g : row) {
                if (g != null) {
                    n++;
                }
            }
        }
        return n;
    }

    /** Lazily ensures every BMP character of a civilization name is in the map-label font. */
    public static int prewarmMapName(CharSequence text) {
        if (text == null || text.length() == 0) {
            return 0;
        }
        Object raw = GameBridge.rendererFontBorder(0);
        if (!(raw instanceof BitmapFont)) {
            return 0;
        }
        BitmapFont font = (BitmapFont) raw;
        if (!(font.getData() instanceof LazyCompositeFontData)) {
            return 0;
        }
        LazyCompositeFontData data = (LazyCompositeFontData) font.getData();
        int before = Diagnostics.missingCount();
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < 0x20 || c == 0x7F || Character.isSurrogate(c)) {
                continue;
            }
            data.getGlyph(c);
            count++;
        }
        if (Diagnostics.missingCount() > before) {
            Diagnostics.info("[fontfix] map label prewarm found missing glyphs for: " + text);
        }
        return count;
    }

    /** Called by tools/tests to inspect a bundled font without initializing the game. */
    public static Path bundledFont(int which) {
        return which == 0 ? sansRegular : (which == 1 ? sansBold : serifBold);
    }
}
