package sheep.fontfix;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Offline bytecode contract test: every class/field/method targeted by our
 * Mixins, shadows, reflection bridge and font hooks must exist in the locally
 * available supported builds. No game class is loaded or executed.
 */
class GameContractTest {
    private static final String RENDERER = "aoc/kingdoms/lukasz/jakowski/Renderer/Renderer";
    private static final String CIVILIZATION = "aoc/kingdoms/lukasz/map/civilization/Civilization";
    private static final String AA_GAME = "aoc/kingdoms/lukasz/jakowski/AA_Game";
    private static final String KEYBOARD = "aoc/kingdoms/lukasz/jakowski/Keyboard";
    private static final String KEYBOARD_ACTION = "aoc/kingdoms/lukasz/jakowski/Keyboard$Keyboard_Action";
    private static final String GAME = "aoc/kingdoms/lukasz/jakowski/Game";
    private static final String SETTINGS = "aoc/kingdoms/lukasz/jakowski/setting/SettingsManager";
    private static final String FILE_MANAGER = "aoc/kingdoms/lukasz/jakowski/FileManager";
    private static final String FILE_HANDLE = "com/badlogic/gdx/files/FileHandle";
    private static final String I18N = "com/badlogic/gdx/utils/I18NBundle";
    private static final String FREETYPE_GEN = "com/badlogic/gdx/graphics/g2d/freetype/FreeTypeFontGenerator";
    private static final String PIXMAP_PACKER = "com/badlogic/gdx/graphics/g2d/PixmapPacker";
    private static final String BITMAP_FONT_CACHE = "com/badlogic/gdx/graphics/g2d/BitmapFontCache";

    private static final class Info {
        final Map<String, String> fields = new HashMap<String, String>();
        final Set<String> methods = new HashSet<String>();
    }

    private static void addCandidate(List<Path> candidates, String env, Path... fallbacks) {
        if (env != null && !env.trim().isEmpty()) {
            candidates.add(Paths.get(env.trim()));
            return;
        }
        for (Path fallback : fallbacks) {
            candidates.add(fallback);
        }
    }

    @Test
    void targetsExistInLocallyAvailableGameBuilds() throws Exception {
        Path home = Paths.get(System.getProperty("user.home", "."));
        List<Path> candidates = new ArrayList<Path>();
        // 2024-10-25 build (aoh3.exe)
        addCandidate(candidates, System.getenv("SHEEP_AOH3_20241025"),
                Paths.get("aoh3.exe"),
                home.resolve("aoh3-system").resolve("aoh3.exe"));
        // 2026-12-19 Steam build (game.jar)
        addCandidate(candidates, System.getenv("SHEEP_AOH3_20261219"),
                Paths.get("game.jar"),
                home.resolve("aoh3-system").resolve("Age_of_History_3_steam").resolve("game.jar"));
        // optional 2024-10-21 build when available
        addCandidate(candidates, System.getenv("SHEEP_AOH3_20241021"),
                home.resolve("CWR历史时代3").resolve("aoh3.exe"));
        int tested = 0;
        List<String> skip = new ArrayList<String>();
        for (Path build : candidates) {
            if (!Files.isRegularFile(build)) {
                skip.add(build.toString());
                continue;
            }
            verify(build);
            tested++;
        }
        System.out.println("[GameContractTest] verified builds=" + tested + ", not available=" + skip);
        assumeTrue(tested >= 2, "Skipping game contract test: provide SHEEP_AOH3_20241025 and "
                + "SHEEP_AOH3_20261219 (or place aoh3.exe / game.jar in the working directory); not available=" + skip);
    }

    private void verify(Path build) throws Exception {
        Map<String, Info> classes = readClasses(build);
        Contract c = new Contract(build, classes);
        // Renderer hook + shadow fields
        c.field(RENDERER, "fontMain", "Ljava/util/List;");
        c.field(RENDERER, "fontMainSize", "I");
        c.field(RENDERER, "fontArmy_GlyphLayout", "Lcom/badlogic/gdx/graphics/g2d/BitmapFont;");
        c.field(RENDERER, "fontBorder", "Ljava/util/List;");
        c.field(RENDERER, "fontBorderSize", "I");
        c.method(RENDERER, "loadFont", "(Ljava/lang/String;Ljava/lang/String;I)V");
        c.method(RENDERER, "loadFontArmy_GlyphLayout", "(Ljava/lang/String;Ljava/lang/String;I)V");
        c.method(RENDERER, "loadFontBorder", "(Ljava/lang/String;Ljava/lang/String;)V");
        c.method(RENDERER, "clearFonts", "()V");
        // Map label + input hooks
        c.method(CIVILIZATION, "setCivName", "(Ljava/lang/String;)V");
        c.method(AA_GAME, "initInput", "()V");
        c.method(AA_GAME, "render", "()V");
        c.field(KEYBOARD, "keyboardMode", "Z");
        c.field(KEYBOARD, "keyboardAction", "L" + KEYBOARD_ACTION + ";");
        c.method(KEYBOARD_ACTION, "actionType", "(Ljava/lang/String;)V");
        c.method(KEYBOARD_ACTION, "delete", "()V");
        c.method(KEYBOARD_ACTION, "save", "()V");
        // Reflection bridge
        c.field(GAME, "settingsManager", "L" + SETTINGS + ";");
        c.field(GAME, "hoverManager", "Laoc/kingdoms/lukasz/menu/HoverManager;");
        c.field(GAME, "lang", "Laoc/kingdoms/lukasz/jakowski/LanguageManager;");
        c.method(GAME, "loadLanguage", "()V");
        c.field("aoc/kingdoms/lukasz/jakowski/GameValues", "value", "Laoc/kingdoms/lukasz/jakowski/GameValues$GameValue;");
        c.field("aoc/kingdoms/lukasz/jakowski/GameValues$GameValue", "DEFAULT_FONT_SIZE", "I");
        c.field("aoc/kingdoms/lukasz/jakowski/CFG", "GUI_SCALE", "F");
        c.field(SETTINGS, "LANGUAGE_TAG", "Ljava/lang/String;");
        c.field(SETTINGS, "FONT_BORDER_SIZE", "I");
        // 2024 builds have FONT_BORDER_WIDTH_OF_BORDER; 2026-12-19 adds FONT_BORDER_WIDTH_OF_BORDER2.
        c.field(SETTINGS, "FONT_BORDER_WIDTH_OF_BORDER", "I");
        Info settings = classes.get(SETTINGS);
        assertTrue(settings.fields.containsKey("FONT_BORDER_WIDTH_OF_BORDER2")
                ? settings.fields.get("FONT_BORDER_WIDTH_OF_BORDER2").equals("I")
                : build.endsWith("aoh3.exe"), build + ": unexpected FONT_BORDER_WIDTH_OF_BORDER2 descriptor");
        for (String f : new String[]{"civNamesFontColor_R", "civNamesFontColor_G", "civNamesFontColor_B", "civNamesFontColor_A",
                "civNamesFontColorBorder_R", "civNamesFontColorBorder_G", "civNamesFontColorBorder_B", "civNamesFontColorBorder_A"}) {
            c.field(SETTINGS, f, "F");
        }
        c.method(FILE_MANAGER, "loadFile", "(Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;");
        // libGDX readString Mixin
        c.method(FILE_HANDLE, "readBytes", "()[B");
        c.method(FILE_HANDLE, "readString", "()Ljava/lang/String;");
        c.method(FILE_HANDLE, "readString", "(Ljava/lang/String;)Ljava/lang/String;");
        c.method(FILE_HANDLE, "sibling", "(Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;");
        c.method(I18N, "createBundle", "(Lcom/badlogic/gdx/files/FileHandle;Ljava/util/Locale;)Lcom/badlogic/gdx/utils/I18NBundle;");
        // libGDX FreeType/pixmap APIs used by the composite font engine (exact libGDX 1.10.0 surface)
        c.method(FREETYPE_GEN, "generateData", "(Lcom/badlogic/gdx/graphics/g2d/freetype/FreeTypeFontGenerator$FreeTypeFontParameter;Lcom/badlogic/gdx/graphics/g2d/freetype/FreeTypeFontGenerator$FreeTypeBitmapFontData;)Lcom/badlogic/gdx/graphics/g2d/freetype/FreeTypeFontGenerator$FreeTypeBitmapFontData;");
        c.method(FREETYPE_GEN, "createGlyph", "(CLcom/badlogic/gdx/graphics/g2d/freetype/FreeTypeFontGenerator$FreeTypeBitmapFontData;Lcom/badlogic/gdx/graphics/g2d/freetype/FreeTypeFontGenerator$FreeTypeFontParameter;Lcom/badlogic/gdx/graphics/g2d/freetype/FreeType$Stroker;FLcom/badlogic/gdx/graphics/g2d/PixmapPacker;)Lcom/badlogic/gdx/graphics/g2d/BitmapFont$Glyph;");
        c.field(FREETYPE_GEN, "face", "Lcom/badlogic/gdx/graphics/g2d/freetype/FreeType$Face;");
        c.field(FREETYPE_GEN, "library", "Lcom/badlogic/gdx/graphics/g2d/freetype/FreeType$Library;");
        c.method(PIXMAP_PACKER, "setPackToTexture", "(Z)V");
        c.method(PIXMAP_PACKER, "getPageWidth", "()I");
        c.method(PIXMAP_PACKER, "getPageHeight", "()I");
        c.method("com/badlogic/gdx/graphics/g2d/PixmapPacker$Page", "updateTexture", "(Lcom/badlogic/gdx/graphics/Texture$TextureFilter;Lcom/badlogic/gdx/graphics/Texture$TextureFilter;Z)Z");
        c.method("com/badlogic/gdx/graphics/g2d/PixmapPacker$Page", "getTexture", "()Lcom/badlogic/gdx/graphics/Texture;");
        c.method(BITMAP_FONT_CACHE, "addText", "(Ljava/lang/CharSequence;FF)Lcom/badlogic/gdx/graphics/g2d/GlyphLayout;");
    }

    private static final class Contract {
        final Path build;
        final Map<String, Info> classes;

        Contract(Path build, Map<String, Info> classes) {
            this.build = build;
            this.classes = classes;
        }

        void field(String owner, String name, String desc) {
            Info i = classes.get(owner);
            assertTrue(i != null, build + ": missing class " + owner);
            String d = i.fields.get(name);
            assertTrue(d != null, build + ": missing field " + owner + "#" + name);
            assertTrue(desc.equals(d), build + ": field " + owner + "#" + name + " expected " + desc + " got " + d);
        }

        void method(String owner, String name, String desc) {
            Info i = classes.get(owner);
            assertTrue(i != null, build + ": missing class " + owner);
            assertTrue(i.methods.contains(name + desc), build + ": missing method " + owner + "#" + name + desc);
        }
    }

    private static Map<String, Info> readClasses(Path build) throws IOException {
        Map<String, byte[]> bytes = new HashMap<String, byte[]>();
        // ZipFile (not ZipInputStream) is required for Spring Boot / aoh3.exe jars whose STORED
        // entries use data descriptors that streaming readers cannot size.
        try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(build.toFile())) {
            java.util.Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (!e.isDirectory() && e.getName().endsWith(".class")) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    java.io.InputStream in = zf.getInputStream(e);
                    try {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            out.write(buf, 0, n);
                        }
                    } finally {
                        in.close();
                    }
                    bytes.put(e.getName().substring(0, e.getName().length() - 6), out.toByteArray());
                }
            }
        }
        Map<String, Info> out = new HashMap<String, Info>();
        for (Map.Entry<String, byte[]> e : bytes.entrySet()) {
            final Info info = new Info();
            new ClassReader(e.getValue()).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    info.fields.put(name, descriptor);
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    info.methods.add(name + descriptor);
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            out.put(e.getKey(), info);
        }
        return out;
    }
}
