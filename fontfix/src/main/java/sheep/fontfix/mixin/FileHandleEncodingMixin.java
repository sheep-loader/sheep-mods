package sheep.fontfix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sheep.fontfix.core.TextEncoding;

/**
 * Auto-detects UTF-8 / GB18030 text in libGDX FileHandle.readString().
 * Explicit charset overloads are left untouched. Kept in an optional mixin
 * config because libGDX classes may be loaded before the transformer on some
 * loader builds.
 */
@Mixin(targets = "com.badlogic.gdx.files.FileHandle")
public abstract class FileHandleEncodingMixin {
    @Shadow
    public abstract byte[] readBytes();

    @Inject(method = "readString()Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void fontfix$readString(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(TextEncoding.decode(readBytes()));
    }

    @Inject(method = "readString(Ljava/lang/String;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void fontfix$readStringCharset(String charset, CallbackInfoReturnable<String> cir) {
        if (charset == null) {
            cir.setReturnValue(TextEncoding.decode(readBytes()));
        }
    }
}
