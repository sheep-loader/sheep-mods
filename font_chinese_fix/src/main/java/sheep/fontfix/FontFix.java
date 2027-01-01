package sheep.fontfix;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import sheep.fontfix.core.Diagnostics;
import sheep.fontfix.core.FontEngine;
import sheep.fontfix.core.PasteSupport;
import sheep.loader.api.LoaderContext;
import sheep.loader.api.ModInfo;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Static facade used by the Mixins. */
public final class FontFix {
    public static final String ID = "sheep.fontfix";
    public static final String VERSION = "0.1.0";

    private static LoaderContext context;
    private static Path configDir;
    private static boolean initialized;
    private static boolean prewarm = true;
    private static boolean verbose = true;

    private FontFix() {
    }

    public static synchronized void init(LoaderContext ctx) {
        if (initialized) {
            return;
        }
        context = ctx;
        configDir = ctx.configDir();
        try {
            Files.createDirectories(configDir);
        } catch (IOException ignored) {
        }
        loadConfig();
        Diagnostics.init(ctx.logger(), configDir);
        Diagnostics.setVerbose(verbose);
        StringBuilder mods = new StringBuilder();
        for (ModInfo m : ctx.loadedMods()) {
            if (mods.length() > 0) {
                mods.append(", ");
            }
            mods.append(m.id()).append('@').append(m.version());
        }
        Diagnostics.info("[fontfix] init v" + VERSION + " (independent implementation; no Finality Framework code); "
                + "defaultCharset=" + Charset.defaultCharset().name() + ", prewarm=" + prewarm
                + ", loadedMods=[" + mods + "]");
        try {
            FontEngine.init(ctx, configDir, prewarm);
        } catch (Throwable t) {
            Diagnostics.error("[fontfix] initialization failed; the mod will not take over font loading", t);
            initialized = false;
            throw new IllegalStateException("Sheep FontFix could not initialize", t);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                Diagnostics.info("[fontfix] shutdown: " + Diagnostics.summaryLine());
                Diagnostics.writeReport();
            }
        }, "sheep-fontfix-report"));
        initialized = true;
    }

    private static void loadConfig() {
        Path file = configDir.resolve("config.properties");
        if (!Files.isRegularFile(file)) {
            return;
        }
        Properties p = new Properties();
        InputStream in = null;
        try {
            in = Files.newInputStream(file);
            p.load(in);
            prewarm = Boolean.parseBoolean(p.getProperty("prewarm", "true").trim());
            verbose = Boolean.parseBoolean(p.getProperty("verbose", "true").trim());
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] invalid config.properties, using defaults: " + t);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static BitmapFont createUiFont(String requestedFont, String charset, int requestedSize, boolean army) {
        if (!initialized) {
            return null;
        }
        try {
            return FontEngine.createUiFont(requestedFont, requestedSize, army);
        } catch (Throwable t) {
            Diagnostics.error("[fontfix] createUiFont failed for " + requestedFont + " (" + requestedSize + ")", t);
            return null;
        }
    }

    public static BitmapFont createBorderFont(String requestedFont, String charset) {
        if (!initialized) {
            return null;
        }
        try {
            return FontEngine.createBorderFont(requestedFont);
        } catch (Throwable t) {
            Diagnostics.error("[fontfix] createBorderFont failed for " + requestedFont, t);
            return null;
        }
    }

    public static void prewarmMapName(String civName) {
        if (!initialized) {
            return;
        }
        try {
            FontEngine.prewarmMapName(civName);
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] prewarmMapName failed: " + t);
        }
    }

    public static void installInputSupport() {
        if (!initialized) {
            return;
        }
        PasteSupport.install();
        probeEncoding();
        sheep.fontfix.core.AtlasRepro.runIfRequested(configDir);
    }

    /** Per-frame guard: keep paste support wrapped if the game replaces Gdx.input's processor. */
    public static void ensureInputSupport() {
        if (!initialized) {
            return;
        }
        PasteSupport.ensureInstalled();
    }

    private static void probeEncoding() {
        String expected = "中文编码探测";
        try {
            java.nio.file.Path probe = configDir.resolve("encoding-probe.txt");
            Files.write(probe, expected.getBytes(java.nio.charset.Charset.forName("GB18030")));
            String got = new com.badlogic.gdx.files.FileHandle(probe.toFile()).readString();
            boolean active = expected.equals(got);
            Diagnostics.info("[fontfix] FileHandle.readString auto-encoding probe: " + (active ? "ACTIVE" : "INACTIVE")
                    + " (defaultCharset=" + Charset.defaultCharset().name() + ")");
            if (!active) {
                Diagnostics.warn("[fontfix] optional FileHandle encoding Mixin is not active in this launch; "
                        + "game files read through FileHandle.readString() keep the JVM default charset");
            }
            com.badlogic.gdx.files.FileHandle abbr = sheep.fontfix.core.GameBridge
                    .loadFile("game/randomNames/names/abbr.txt");
            if (abbr != null && abbr.exists()) {
                String sample = abbr.readString();
                if (sample.length() > 12) {
                    sample = sample.substring(0, 12);
                }
                Diagnostics.info("[fontfix] random-name encoding sample: hasCjk="
                        + sheep.fontfix.core.TextEncoding.containsCjk(sample) + " sample=\"" + sample + "\"");
            }
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] encoding probe failed: " + t);
        }
    }

    public static Path configDir() {
        return configDir;
    }
}
