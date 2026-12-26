package sheep.fontfix;

import sheep.loader.api.LoaderContext;
import sheep.loader.api.ModInitializer;

/** Loader entrypoint. */
public final class FontFixMod implements ModInitializer {
    @Override
    public void onLoad(LoaderContext context) {
        FontFix.init(context);
    }
}
