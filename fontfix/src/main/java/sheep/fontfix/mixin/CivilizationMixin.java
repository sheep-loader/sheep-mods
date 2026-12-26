package sheep.fontfix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sheep.fontfix.FontFix;

/**
 * Map labels use a separate fixed-width border font and are drawn per UTF-16
 * character. Prewarming on setCivName makes scenario loading (and renames)
 * rasterize every glyph before the map renders, avoiding hitching in the first
 * frame and ensuring no character in a country name falls outside the atlas.
 */
@Mixin(targets = "aoc.kingdoms.lukasz.map.civilization.Civilization")
public abstract class CivilizationMixin {
    @Inject(method = "setCivName(Ljava/lang/String;)V", at = @At("RETURN"))
    private void fontfix$afterSetCivName(String name, CallbackInfo ci) {
        FontFix.prewarmMapName(name);
    }
}
