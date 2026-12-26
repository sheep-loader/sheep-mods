package sheep.fontfix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sheep.fontfix.FontFix;

/** Wraps the game's input processor so Ctrl+V works in custom naming boxes. */
@Mixin(targets = "aoc.kingdoms.lukasz.jakowski.AA_Game")
public abstract class AA_GameInputMixin {
    @Inject(method = "initInput()V", at = @At("RETURN"))
    private void fontfix$afterInitInput(CallbackInfo ci) {
        FontFix.installInputSupport();
    }

    @Inject(method = "render()V", at = @At("HEAD"))
    private void fontfix$ensureInputBeforeRender(CallbackInfo ci) {
        FontFix.ensureInputSupport();
    }
}
