package sheep.fontfix.mixin;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sheep.fontfix.FontFix;
import sheep.fontfix.core.Diagnostics;

import java.util.List;

/**
 * Replaces the game's eager FreeType calls with the composite/lazy font
 * builder. If our builder fails, the injection is not cancelled and vanilla
 * code runs as a safe fallback.
 */
@Mixin(targets = "aoc.kingdoms.lukasz.jakowski.Renderer.Renderer")
public abstract class RendererMixin {
    @Shadow
    private static List<BitmapFont> fontMain;
    @Shadow
    private static int fontMainSize;
    @Shadow
    private static BitmapFont fontArmy_GlyphLayout;
    @Shadow
    private static List<BitmapFont> fontBorder;
    @Shadow
    private static int fontBorderSize;

    @Inject(method = "loadFont(Ljava/lang/String;Ljava/lang/String;I)V", at = @At("HEAD"), cancellable = true)
    private static void fontfix$loadFont(String fontName, String charset, int size, CallbackInfo ci) {
        try {
            BitmapFont f = FontFix.createUiFont(fontName, charset, size, false);
            if (f != null) {
                fontMain.add(f);
                fontMainSize = fontMain.size();
                ci.cancel();
            }
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] loadFont hook failed, using vanilla loader: " + t);
        }
    }

    @Inject(method = "loadFontArmy_GlyphLayout(Ljava/lang/String;Ljava/lang/String;I)V", at = @At("HEAD"), cancellable = true)
    private static void fontfix$loadFontArmy(String fontName, String charset, int size, CallbackInfo ci) {
        try {
            BitmapFont f = FontFix.createUiFont(fontName, charset, size, true);
            if (f != null) {
                fontArmy_GlyphLayout = f;
                ci.cancel();
            }
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] loadFontArmy hook failed, using vanilla loader: " + t);
        }
    }

    @Inject(method = "loadFontBorder(Ljava/lang/String;Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
    private static void fontfix$loadFontBorder(String fontName, String charset2, CallbackInfo ci) {
        try {
            BitmapFont f = FontFix.createBorderFont(fontName, charset2);
            if (f != null) {
                fontBorder.add(f);
                fontBorderSize = fontBorder.size();
                ci.cancel();
            }
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] loadFontBorder hook failed, using vanilla loader: " + t);
        }
    }
}
