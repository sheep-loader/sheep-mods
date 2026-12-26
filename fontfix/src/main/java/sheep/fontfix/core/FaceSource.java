package sheep.fontfix.core;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.freetype.FreeType;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;

import java.lang.reflect.Field;

/**
 * One FreeType face participating in a composite font. The generator and its
 * face stay open for lazy glyph creation and are disposed with the font.
 */
final class FaceSource {
    private static final Field FACE_FIELD;
    private static final Field LIBRARY_FIELD;

    static {
        Field f = null;
        Field l = null;
        try {
            f = FreeTypeFontGenerator.class.getDeclaredField("face");
            f.setAccessible(true);
            l = FreeTypeFontGenerator.class.getDeclaredField("library");
            l.setAccessible(true);
        } catch (Throwable t) {
            // Reported when a FaceSource is constructed.
        }
        FACE_FIELD = f;
        LIBRARY_FIELD = l;
    }

    final String label;
    final boolean fallback;
    final GlyphMaker generator;
    final FreeTypeFontGenerator.FreeTypeFontParameter parameter;
    final FreeType.Face face;
    private final FreeType.Library library;
    private final FreeType.Stroker stroker;
    private final int size;
    private final float baseline;
    private final int padTop, padLeft, padBottom, padRight;
    private boolean disposed;

    FaceSource(String label, boolean fallback, FileHandle file, int size, Style style) throws Exception {
        if (FACE_FIELD == null || LIBRARY_FIELD == null) {
            throw new IllegalStateException("FreeTypeFontGenerator internals are not accessible");
        }
        this.label = label;
        this.fallback = fallback;
        this.size = size;
        this.padTop = style.padTop;
        this.padLeft = style.padLeft;
        this.padBottom = style.padBottom;
        this.padRight = style.padRight;
        this.generator = new GlyphMaker(file);
        this.face = (FreeType.Face) FACE_FIELD.get(generator);
        this.library = (FreeType.Library) LIBRARY_FIELD.get(generator);
        if (!face.setPixelSizes(0, size)) {
            throw new IllegalStateException("setPixelSizes failed for " + label);
        }
        FreeType.SizeMetrics metrics = face.getSize().getMetrics();
        this.baseline = FreeType.toInt(metrics.getAscender());

        FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
        p.size = size;
        p.color = new Color(style.color);
        p.gamma = 1.8f;
        p.renderCount = 2;
        p.mono = false;
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        p.kerning = style.kerning;
        p.padTop = style.padTop;
        p.padLeft = style.padLeft;
        p.padBottom = style.padBottom;
        p.padRight = style.padRight;
        p.spaceX = style.spaceX;
        p.spaceY = style.spaceY;
        p.borderWidth = style.borderWidth;
        p.borderColor = new Color(style.borderColor);
        p.borderStraight = style.borderStraight;
        p.borderGamma = style.borderGamma;
        p.incremental = false;
        p.flip = false;
        p.genMipMaps = false;
        this.parameter = p;
        if (style.borderWidth > 0f) {
            this.stroker = library.createStroker();
            this.stroker.set((int) (style.borderWidth * 64f),
                    style.borderStraight ? FreeType.FT_STROKER_LINECAP_BUTT : FreeType.FT_STROKER_LINECAP_ROUND,
                    style.borderStraight ? FreeType.FT_STROKER_LINEJOIN_MITER_FIXED : FreeType.FT_STROKER_LINEJOIN_ROUND,
                    0);
        } else {
            this.stroker = null;
        }
    }

    boolean supports(char c) {
        return face.getCharIndex(c) != 0;
    }

    float baseline() {
        return baseline;
    }

    int numGlyphs() {
        return face.getNumGlyphs();
    }

    BitmapFont.Glyph createGlyph(char c, FreeTypeFontGenerator.FreeTypeBitmapFontData data, PixmapPacker packer) {
        return generator.create(c, data, parameter, stroker, baseline, packer);
    }

    void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        try {
            if (stroker != null) {
                stroker.dispose();
            }
        } catch (Throwable ignored) {
        }
        try {
            generator.dispose();
        } catch (Throwable ignored) {
        }
    }

    static final class Style {
        Color color = Color.WHITE;
        Color borderColor = Color.BLACK;
        float borderWidth;
        boolean borderStraight;
        float borderGamma = 1f;
        boolean kerning = true;
        int spaceX;
        int spaceY;
        int padTop, padLeft, padBottom, padRight;

        Style copy() {
            Style s = new Style();
            s.color = new Color(color);
            s.borderColor = new Color(borderColor);
            s.borderWidth = borderWidth;
            s.borderStraight = borderStraight;
            s.borderGamma = borderGamma;
            s.kerning = kerning;
            s.spaceX = spaceX;
            s.spaceY = spaceY;
            s.padTop = padTop;
            s.padLeft = padLeft;
            s.padBottom = padBottom;
            s.padRight = padRight;
            return s;
        }
    }
}
