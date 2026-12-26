package sheep.fontfix.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;

/**
 * Wraps the game's InputAdapter to add clipboard paste (Ctrl+V) for the custom
 * naming text boxes. The vanilla game only handles keyTyped/backspace and has no
 * paste path. Committed IME characters and ordinary keyTyped calls are still
 * forwarded unchanged.
 */
public final class PasteSupport {
    private static final int MAX_PASTE_CHARS = 128;
    private static boolean loggedPaste;
    private static boolean loggedSurrogateDrop;

    private PasteSupport() {
    }

    public static void install() {
        try {
            if (Gdx.input == null) {
                return;
            }
            InputProcessor current = Gdx.input.getInputProcessor();
            if (containsPasteProcessor(current)) {
                return;
            }
            Gdx.input.setInputProcessor(new PasteInputProcessor(current));
            Diagnostics.info("[fontfix] input wrapper installed (Ctrl+V paste for naming boxes)");
        } catch (Throwable t) {
            Diagnostics.warn("[fontfix] unable to install paste support: " + t);
        }
    }

    /** Re-attaches the paste wrapper if the game (or another mod) replaced the input processor. */
    public static void ensureInstalled() {
        if (Gdx.input == null) {
            return;
        }
        try {
            InputProcessor current = Gdx.input.getInputProcessor();
            if (containsPasteProcessor(current)) {
                return;
            }
            Gdx.input.setInputProcessor(new PasteInputProcessor(current));
        } catch (Throwable ignored) {
        }
    }

    private static boolean containsPasteProcessor(InputProcessor root) {
        if (root == null) {
            return false;
        }
        if (root instanceof PasteInputProcessor) {
            return true;
        }
        if (root instanceof InputMultiplexer) {
            for (InputProcessor child : ((InputMultiplexer) root).getProcessors()) {
                if (containsPasteProcessor(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    static String sanitize(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), MAX_PASTE_CHARS));
        boolean lastSpace = false;
        for (int i = 0; i < raw.length() && sb.length() < MAX_PASTE_CHARS; i++) {
            char c = raw.charAt(i);
            if (Character.isSurrogate(c)) {
                if (!loggedSurrogateDrop) {
                    loggedSurrogateDrop = true;
                    Diagnostics.warn("[fontfix] clipboard contains supplementary-plane character(s); "
                            + "libGDX BitmapFont only renders BMP characters, those code units were skipped");
                }
                continue;
            }
            if (c < 0x20 || c == 0x7F || c == '\uFEFF') {
                if (!lastSpace && sb.length() > 0) {
                    sb.append(' ');
                    lastSpace = true;
                }
                continue;
            }
            if (c == ' ' && sb.length() == 0) {
                continue; // trim leading spaces
            }
            sb.append(c);
            lastSpace = false;
        }
        int end = sb.length();
        while (end > 0 && sb.charAt(end - 1) == ' ') {
            end--;
        }
        return sb.substring(0, end);
    }

    static final class PasteInputProcessor implements InputProcessor {
        private final InputProcessor delegate;

        PasteInputProcessor(InputProcessor delegate) {
            this.delegate = delegate;
        }

        @Override
        public boolean keyDown(int keycode) {
            try {
                if (keycode == Input.Keys.V && isCtrlDown() && isKeyboardMode()) {
                    String raw = Gdx.app == null ? null : Gdx.app.getClipboard().getContents();
                    String text = sanitize(raw);
                    if (!text.isEmpty() && GameBridge.deliverKeyboardText(text)) {
                        if (!loggedPaste) {
                            loggedPaste = true;
                            Diagnostics.info("[fontfix] pasted " + text.length() + " character(s) into naming box");
                        }
                        return true;
                    }
                }
            } catch (Throwable t) {
                Diagnostics.warn("[fontfix] paste handling failed: " + t);
            }
            return delegate != null && delegate.keyDown(keycode);
        }

        private static boolean isCtrlDown() {
            try {
                if (Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
            Object hold = GameBridge.getStatic("aoc.kingdoms.lukasz.jakowski.AA_KeyManager", "CTRL_HOLD");
            return hold instanceof Boolean && ((Boolean) hold);
        }

        private static boolean isKeyboardMode() {
            Object mode = GameBridge.getStatic(GameBridge.KEYBOARD, "keyboardMode");
            return mode instanceof Boolean && ((Boolean) mode);
        }

        @Override
        public boolean keyUp(int keycode) {
            return delegate != null && delegate.keyUp(keycode);
        }

        @Override
        public boolean keyTyped(char character) {
            return delegate != null && delegate.keyTyped(character);
        }

        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            return delegate != null && delegate.touchDown(screenX, screenY, pointer, button);
        }

        @Override
        public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            return delegate != null && delegate.touchUp(screenX, screenY, pointer, button);
        }

        @Override
        public boolean touchDragged(int screenX, int screenY, int pointer) {
            return delegate != null && delegate.touchDragged(screenX, screenY, pointer);
        }

        @Override
        public boolean mouseMoved(int screenX, int screenY) {
            return delegate != null && delegate.mouseMoved(screenX, screenY);
        }

        @Override
        public boolean scrolled(float amountX, float amountY) {
            return delegate != null && delegate.scrolled(amountX, amountY);
        }
    }
}
