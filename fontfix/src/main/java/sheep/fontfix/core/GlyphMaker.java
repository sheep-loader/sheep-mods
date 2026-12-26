package sheep.fontfix.core;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.freetype.FreeType;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;

/**
 * Exposes libGDX 1.10's protected {@code createGlyph} so our composite font
 * can rasterize a single missing character from any face into a shared atlas.
 */
final class GlyphMaker extends FreeTypeFontGenerator {
    GlyphMaker(FileHandle fontFile) {
        super(fontFile);
    }

    BitmapFont.Glyph create(char c, FreeTypeFontGenerator.FreeTypeBitmapFontData data,
                            FreeTypeFontGenerator.FreeTypeFontParameter parameter,
                            FreeType.Stroker stroker, float baseline, PixmapPacker packer) {
        return createGlyph(c, data, parameter, stroker, baseline, packer);
    }
}
