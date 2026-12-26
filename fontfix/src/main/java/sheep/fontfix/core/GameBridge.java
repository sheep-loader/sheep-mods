package sheep.fontfix.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Reflection bridge to game internals shared by the 2024 and 2026 builds. */
public final class GameBridge {
    public static final String CFG = "aoc.kingdoms.lukasz.jakowski.CFG";
    public static final String GAME = "aoc.kingdoms.lukasz.jakowski.Game";
    public static final String GAME_VALUES = "aoc.kingdoms.lukasz.jakowski.GameValues";
    public static final String RENDERER = "aoc.kingdoms.lukasz.jakowski.Renderer.Renderer";
    public static final String FILE_MANAGER = "aoc.kingdoms.lukasz.jakowski.FileManager";
    public static final String KEYBOARD = "aoc.kingdoms.lukasz.jakowski.Keyboard";
    public static final String SETTINGS = "aoc.kingdoms.lukasz.jakowski.setting.SettingsManager";

    private GameBridge() {
    }

    public static final class BorderSettings {
        public int size = 96;
        public float r = 0.04f, g = 0.04f, b = 0.04f, a = 1f;
        public float borderR = 0.58f, borderG = 0.58f, borderB = 0.58f, borderA = 0.4f;
        public float borderWidth = 1f;
    }

    public static Object settings() {
        return getStatic(GAME, "settingsManager");
    }

    public static String languageTag() {
        Object sm = settings();
        Object tag = sm == null ? null : get(sm, "LANGUAGE_TAG");
        if (tag instanceof String && !((String) tag).trim().isEmpty()) {
            return ((String) tag).trim();
        }
        try {
            FileHandle h = loadFile("settings/Settings.txt");
            if (h != null && h.exists() && !h.isDirectory()) {
                String text = TextEncoding.decode(h.readBytes());
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("LANGUAGE_TAG\\s*:\\s*\"?([A-Za-z0-9_]+)\"?").matcher(text);
                if (m.find()) {
                    return m.group(1);
                }
            }
        } catch (Throwable ignored) {
        }
        return "cn_sp";
    }

    public static int resolveMainFontSize(int requested) {
        if (requested >= 0) {
            return Math.max(6, requested);
        }
        Object gv = getStatic(GAME_VALUES, "value");
        int def = (int) getFloatOrInt(gv, "DEFAULT_FONT_SIZE", 18f);
        float gui = getFloatOrIntStatic(CFG, "GUI_SCALE", 1f);
        return Math.max(6, (int) (def * gui));
    }

    public static BorderSettings borderSettings() {
        BorderSettings out = new BorderSettings();
        Object sm = settings();
        if (sm == null) {
            return out;
        }
        out.size = Math.max(6, (int) getFloatOrInt(sm, "FONT_BORDER_SIZE", out.size));
        out.r = getFloatOrInt(sm, "civNamesFontColor_R", out.r);
        out.g = getFloatOrInt(sm, "civNamesFontColor_G", out.g);
        out.b = getFloatOrInt(sm, "civNamesFontColor_B", out.b);
        out.a = getFloatOrInt(sm, "civNamesFontColor_A", out.a);
        out.borderR = getFloatOrInt(sm, "civNamesFontColorBorder_R", out.borderR);
        out.borderG = getFloatOrInt(sm, "civNamesFontColorBorder_G", out.borderG);
        out.borderB = getFloatOrInt(sm, "civNamesFontColorBorder_B", out.borderB);
        out.borderA = getFloatOrInt(sm, "civNamesFontColorBorder_A", out.borderA);
        // 2026-12-19 uses FONT_BORDER_WIDTH_OF_BORDER2; 2024 builds only have FONT_BORDER_WIDTH_OF_BORDER.
        float w2 = getFloatOrInt(sm, "FONT_BORDER_WIDTH_OF_BORDER2", Float.NaN);
        if (Float.isNaN(w2)) {
            out.borderWidth = getFloatOrInt(sm, "FONT_BORDER_WIDTH_OF_BORDER", out.borderWidth);
        } else {
            out.borderWidth = w2;
        }
        return out;
    }

    public static Color color(float r, float g, float b, float a) {
        return new Color(clamp(r), clamp(g), clamp(b), clamp(a));
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    public static FileHandle loadFile(String rel) {
        try {
            Class<?> fm = Class.forName(FILE_MANAGER);
            Method m = fm.getMethod("loadFile", String.class);
            Object h = m.invoke(null, rel);
            if (h instanceof FileHandle) {
                return (FileHandle) h;
            }
        } catch (Throwable ignored) {
            // Fall through to Gdx.files so the mod still works if FileManager is absent.
        }
        try {
            if (Gdx.files != null) {
                return Gdx.files.internal(rel);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static Object rendererFontBorder(int index) {
        Object list = getStatic(RENDERER, "fontBorder");
        return list(list, index);
    }

    public static Object rendererFontMain(int index) {
        Object list = getStatic(RENDERER, "fontMain");
        return list(list, index);
    }

    /** Invokes Keyboard.keyboardAction.actionType(text) if a naming box is active. */
    public static boolean deliverKeyboardText(String text) {
        Object mode = getStatic(KEYBOARD, "keyboardMode");
        if (!(mode instanceof Boolean) || !((Boolean) mode)) {
            return false;
        }
        Object action = getStatic(KEYBOARD, "keyboardAction");
        if (action == null) {
            return false;
        }
        try {
            Method m = action.getClass().getMethod("actionType", String.class);
            // The implementation is often a non-public anonymous class.
            m.setAccessible(true);
            m.invoke(action, text);
            resetHover();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void resetHover() {
        Object hover = getStatic(GAME, "hoverManager");
        if (hover == null) {
            return;
        }
        try {
            Method m = hover.getClass().getMethod("resetHoverActive_Menu");
            m.setAccessible(true);
            m.invoke(hover);
        } catch (Throwable ignored) {
        }
    }

    private static Object list(Object list, int index) {
        if (list instanceof java.util.List) {
            java.util.List<?> l = (java.util.List<?>) list;
            return index >= 0 && index < l.size() ? l.get(index) : null;
        }
        return null;
    }

    public static Object getStatic(String className, String field) {
        try {
            Class<?> c = Class.forName(className);
            Field f = c.getDeclaredField(field);
            f.setAccessible(true);
            return f.get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object get(Object target, String field) {
        if (target == null) {
            return null;
        }
        try {
            Field f = findField(target.getClass(), field);
            f.setAccessible(true);
            return f.get(target);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> c = type;
        while (c != null) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static float getFloatOrInt(Object target, String field, float fallback) {
        Object v = get(target, field);
        if (v instanceof Number) {
            return ((Number) v).floatValue();
        }
        return fallback;
    }

    private static float getFloatOrIntStatic(String className, String field, float fallback) {
        Object v = getStatic(className, field);
        if (v instanceof Number) {
            return ((Number) v).floatValue();
        }
        return fallback;
    }
}
