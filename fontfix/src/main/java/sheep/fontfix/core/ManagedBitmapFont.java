package sheep.fontfix.core;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;

/**
 * BitmapFont that owns a LazyCompositeFontData and disposes its textures,
 * packer and FreeType faces when the game calls clearFonts()/dispose().
 * Every draw/cache entry point first flushes pending worker-thread glyphs to
 * GPU textures on the render thread.
 */
final class ManagedBitmapFont extends BitmapFont {
    private final LazyCompositeFontData composite;

    ManagedBitmapFont(LazyCompositeFontData data, Array<TextureRegion> reservedRegions) {
        // ownsTexture=false because pages are disposed explicitly through the composite data.
        super(data, reservedRegions, false);
        this.composite = data;
    }

    LazyCompositeFontData composite() {
        return composite;
    }

    @Override
    public BitmapFontCache getCache() {
        composite.syncGpu();
        return super.getCache();
    }

    @Override
    public GlyphLayout draw(Batch batch, CharSequence str, float x, float y) {
        composite.syncGpu();
        return super.draw(batch, str, x, y);
    }

    @Override
    public GlyphLayout draw(Batch batch, CharSequence str, float x, float y, float targetWidth, int halign, boolean wrap) {
        composite.syncGpu();
        return super.draw(batch, str, x, y, targetWidth, halign, wrap);
    }

    @Override
    public GlyphLayout draw(Batch batch, CharSequence str, float x, float y, int start, int end, float targetWidth,
                            int halign, boolean wrap) {
        composite.syncGpu();
        return super.draw(batch, str, x, y, start, end, targetWidth, halign, wrap);
    }

    @Override
    public GlyphLayout draw(Batch batch, CharSequence str, float x, float y, int start, int end, float targetWidth,
                            int halign, boolean wrap, String truncate) {
        composite.syncGpu();
        return super.draw(batch, str, x, y, start, end, targetWidth, halign, wrap, truncate);
    }

    @Override
    public void draw(Batch batch, GlyphLayout layout, float x, float y) {
        composite.syncGpu();
        super.draw(batch, layout, x, y);
    }

    @Override
    public void dispose() {
        composite.dispose();
        super.dispose();
    }
}
