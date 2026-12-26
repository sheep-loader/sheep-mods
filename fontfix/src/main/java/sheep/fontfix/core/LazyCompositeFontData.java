package sheep.fontfix.core;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Array;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Composite, lazily populated bitmap font data.
 *
 * <p>The first face is the requested game/mod font (so Latin text keeps its
 * original look). If it does not contain a character, faces are tried in
 * fallback order (bundled OFL Noto Sans/Serif SC). Glyphs are rasterized on
 * first use into shared multi-page atlases.</p>
 *
 * <p><b>Threading:</b> the game measures city/country names on worker threads
 * where no OpenGL context is current. This class therefore separates CPU glyph
 * packing from GPU texture uploads: glyphs requested off the render thread are
 * packed into the CPU pixmaps and get correct metrics/UVs immediately, while
 * page textures are created/updated by {@link #syncGpu()} on the render thread
 * before any font is drawn. The regions array is pre-sized with reserve slots
 * before the BitmapFont is created, so a newly activated page never leaves a
 * stale pageVertices array in libGDX's BitmapFontCache.</p>
 */
final class LazyCompositeFontData extends FreeTypeFontGenerator.FreeTypeBitmapFontData {
    static final int RESERVED_PAGES = 256;

    private static volatile Thread renderThread;

    static void markRenderThread() {
        if (renderThread == null) {
            renderThread = Thread.currentThread();
        }
    }

    static boolean isRenderThread() {
        return renderThread == null || renderThread == Thread.currentThread();
    }

    private final List<FaceSource> faces;
    private final List<FaceSource> fallbackFaces;
    private final FaceSource primary;
    private final PixmapPacker packer;
    private final Texture.TextureFilter minFilter;
    private final Texture.TextureFilter magFilter;
    private final Array<TextureRegion> pageRegions;
    private final int capacity;
    private final int size;
    private final float borderWidth;
    private final int spaceX;
    private final boolean fixedWidthMode;
    private final String role;
    private final Set<Character> failed = new HashSet<Character>();
    private int activePages;
    private int fallbackGlyphs;
    private int lazyGlyphs;
    private boolean initializing = true;
    private boolean fixedReady;
    private int fixedAdvance;
    private boolean overflowReported;
    private boolean disposed;
    private final StringBuilder labels = new StringBuilder();

    LazyCompositeFontData(String role, int size, List<FaceSource> faces, FaceSource primary,
                          PixmapPacker packer, Array<TextureRegion> pageRegions, int capacity,
                          boolean fixedWidthMode, FaceSource.Style style) {
        super();
        this.role = role;
        this.size = size;
        this.faces = new ArrayList<FaceSource>(faces);
        this.primary = primary;
        this.fallbackFaces = new ArrayList<FaceSource>();
        for (FaceSource f : faces) {
            if (f != primary) {
                this.fallbackFaces.add(f);
            }
        }
        this.packer = packer;
        this.pageRegions = pageRegions;
        this.capacity = capacity;
        this.minFilter = primary.parameter.minFilter;
        this.magFilter = primary.parameter.magFilter;
        this.borderWidth = style.borderWidth;
        this.spaceX = style.spaceX;
        this.fixedWidthMode = fixedWidthMode;
        this.regions = pageRegions;
        for (FaceSource f : faces) {
            if (labels.length() > 0) {
                labels.append(", ");
            }
            labels.append(f.label);
        }
    }

    /** Runs the standard generator once for metrics, space and primary glyphs. */
    void initPrimary(String primaryChars) {
        markRenderThread();
        initializing = true;
        try {
            primary.parameter.characters = primaryChars;
            primary.parameter.packer = packer;
            primary.parameter.incremental = false;
            packer.setPackToTexture(false);
            primary.generator.generateData(primary.parameter, this);
        } finally {
            initializing = false;
        }
        activatePages();
        fixAllGlyphUvs();
        if (missingGlyph == null) {
            missingGlyph = new BitmapFont.Glyph();
            missingGlyph.id = 0;
            missingGlyph.width = 0;
            missingGlyph.height = 0;
            missingGlyph.xadvance = Math.max(1, size / 2);
        }
        if (activePages > 0 && missingGlyph != null) {
            int mp = Math.min(missingGlyph.page, activePages - 1);
            try {
                setGlyphRegion(missingGlyph, pageRegions.get(mp));
            } catch (Throwable ignored) {
            }
        }
        if (fixedWidthMode) {
            enableFixedWidth();
        }
    }

    private void enableFixedWidth() {
        BitmapFont.Glyph ref = createAndStore('\u56FD', false); // 国: full-width CJK reference
        if (ref != null && ref.xadvance > 0) {
            fixedAdvance = ref.xadvance;
        } else {
            fixedAdvance = Math.max(1, size + (int) borderWidth + spaceX);
        }
        fixedReady = true;
        applyFixedWidthToAll();
    }

    private void applyFixedWidthToAll() {
        if (!fixedReady) {
            return;
        }
        BitmapFont.BitmapFontData base = this;
        for (int hi = 0; hi < base.glyphs.length; hi++) {
            BitmapFont.Glyph[] row = base.glyphs[hi];
            if (row == null) {
                continue;
            }
            for (int lo = 0; lo < row.length; lo++) {
                BitmapFont.Glyph g = row[lo];
                if (g != null) {
                    applyFixedWidth(g);
                }
            }
        }
        if (missingGlyph != null) {
            applyFixedWidth(missingGlyph);
        }
    }

    private void fixAllGlyphUvs() {
        float pw = Math.max(1, packer.getPageWidth());
        float ph = Math.max(1, packer.getPageHeight());
        BitmapFont.BitmapFontData base = this;
        for (int hi = 0; hi < base.glyphs.length; hi++) {
            BitmapFont.Glyph[] row = base.glyphs[hi];
            if (row == null) {
                continue;
            }
            for (int lo = 0; lo < row.length; lo++) {
                BitmapFont.Glyph g = row[lo];
                if (g != null) {
                    g.u = g.srcX / pw;
                    g.u2 = (g.srcX + g.width) / pw;
                    g.v2 = (g.srcY + g.height) / ph;
                    g.v = g.srcY / ph;
                }
            }
        }
    }

    private void applyFixedWidth(BitmapFont.Glyph g) {
        if (g == null || g.fixedWidth) {
            return;
        }
        g.xoffset += (fixedAdvance - g.xadvance) / 2;
        g.xadvance = fixedAdvance;
        g.kerning = null;
        g.fixedWidth = true;
    }

    @Override
    public synchronized BitmapFont.Glyph getGlyph(char c) {
        BitmapFont.Glyph g = super.getGlyph(c);
        if (g != null) {
            return g;
        }
        if (initializing) {
            return null;
        }
        if (failed.contains(c)) {
            return missingGlyph;
        }
        g = createAndStore(c, fixedReady);
        if (g == null) {
            failed.add(c);
            if (isIgnorable(c)) {
                // Format controls (LRM/RLM/ZWJ...) and combining marks do not need a visible glyph.
                BitmapFont.Glyph zero = new BitmapFont.Glyph();
                zero.id = c;
                zero.xadvance = 0;
                zero.width = 0;
                zero.height = 0;
                setGlyph(c, zero);
                return zero;
            }
            Diagnostics.missing(c, labels.toString());
            return missingGlyph;
        }
        return g;
    }

    private static boolean isIgnorable(char c) {
        if (c == '\uFEFF') {
            return true;
        }
        int type = Character.getType(c);
        return type == Character.FORMAT || type == Character.CONTROL
                || type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
                || type == Character.COMBINING_SPACING_MARK;
    }

    private BitmapFont.Glyph createAndStore(char c, boolean applyFixed) {
        boolean onRenderThread = isRenderThread();
        for (FaceSource face : faces) {
            if (!face.supports(c)) {
                continue;
            }
            BitmapFont.Glyph g;
            try {
                // Existing page textures can only be updated directly when a GL context is current.
                packer.setPackToTexture(onRenderThread && activePages > 0);
                g = face.createGlyph(c, this, packer);
            } catch (Throwable t) {
                Diagnostics.warn("[fontfix] glyph U+" + String.format("%04X", (int) c) + " failed in "
                        + face.label + ": " + t);
                continue;
            } finally {
                packer.setPackToTexture(false);
            }
            if (g == null) {
                continue;
            }
            if (g.page >= capacity) {
                if (!overflowReported) {
                    overflowReported = true;
                    Diagnostics.warn("[fontfix] atlas page capacity exceeded (" + capacity + ") for " + role
                            + "; raise page capacity or reduce prewarm size");
                }
                return null;
            }
            int pw = Math.max(1, packer.getPageWidth());
            int ph = Math.max(1, packer.getPageHeight());
            if (onRenderThread) {
                // Create texture for a new page and upload any dirty pages (including this glyph).
                syncGpuLocked();
                if (g.page >= activePages) {
                    Diagnostics.warn("[fontfix] glyph U+" + String.format("%04X", (int) c)
                            + " has no active atlas page in " + role);
                    return null;
                }
            }
            // Assign UVs from the packer's deterministic page geometry. This is valid before a
            // texture exists, so worker-thread layout gets final positions without touching GL.
            g.u = g.srcX / (float) pw;
            g.u2 = (g.srcX + g.width) / (float) pw;
            g.v2 = (g.srcY + g.height) / (float) ph;
            g.v = g.srcY / (float) ph;
            if (applyFixed && fixedReady) {
                applyFixedWidth(g);
            }
            setGlyph(c, g);
            lazyGlyphs++;
            if (face != primary) {
                fallbackGlyphs++;
                Diagnostics.fallback(face.label);
            }
            return g;
        }
        return null;
    }

    /** Uploads pending CPU-packed glyphs/pages. Must run on the render thread before drawing. */
    synchronized void syncGpu() {
        if (disposed) {
            return;
        }
        syncGpuLocked();
    }

    private void syncGpuLocked() {
        if (!isRenderThread()) {
            return;
        }
        Array<PixmapPacker.Page> pages = packer.getPages();
        for (int idx = 0; idx < pages.size && idx < capacity; idx++) {
            PixmapPacker.Page page = pages.get(idx);
            page.updateTexture(minFilter, magFilter, false);
            Texture texture = page.getTexture();
            if (texture != null) {
                if (idx >= activePages) {
                    pageRegions.set(idx, new TextureRegion(texture));
                    activePages = idx + 1;
                } else if (pageRegions.get(idx).getTexture() != texture) {
                    pageRegions.set(idx, new TextureRegion(texture));
                }
            }
        }
    }

    private void activatePages() {
        syncGpuLocked();
    }

    void prewarm(CharSequence chars) {
        if (chars == null) {
            return;
        }
        for (int i = 0; i < chars.length(); i++) {
            char c = chars.charAt(i);
            if (c < 0x20 || c == 0x7F || Character.isSurrogate(c)) {
                continue;
            }
            getGlyph(c);
        }
    }

    int fallbackGlyphs() {
        return fallbackGlyphs;
    }

    int lazyGlyphs() {
        return lazyGlyphs;
    }

    int activePages() {
        return activePages;
    }

    List<FaceSource> fallbackFaces() {
        return fallbackFaces;
    }

    int fixedAdvance() {
        return fixedAdvance;
    }

    @Override
    public synchronized void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        Array<PixmapPacker.Page> pages = packer.getPages();
        for (int i = 0; i < pages.size; i++) {
            PixmapPacker.Page p = pages.get(i);
            Texture texture = p.getTexture();
            if (texture != null) {
                try {
                    texture.dispose();
                } catch (Throwable ignored) {
                }
            }
        }
        try {
            packer.dispose();
        } catch (Throwable ignored) {
        }
        for (FaceSource f : faces) {
            f.dispose();
        }
    }
}
