package sheep.fontfix.core;

import com.badlogic.gdx.files.FileHandle;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Robust text decoding for game data and mod resources.
 *
 * <p>Age of History 3 reads random-name files through libGDX
 * {@code FileHandle.readString()}, which uses the JVM default charset
 * (Cp1252 in the bundled Wine JRE on Linux, Cp936 on Chinese Windows). The
 * original game data is UTF-8/ASCII while several community translation packs
 * ship GBK files. Decoding by BOM, then strict UTF-8, then GB18030 and finally
 * the platform charset makes both sets readable without changing game files.</p>
 */
public final class TextEncoding {
    private TextEncoding() {
    }

    public static String decode(byte[] data) {
        if (data == null || data.length == 0) {
            return "";
        }
        int n = data.length;
        if (n >= 3 && (data[0] & 0xFF) == 0xEF && (data[1] & 0xFF) == 0xBB && (data[2] & 0xFF) == 0xBF) {
            return new String(data, 3, n - 3, StandardCharsets.UTF_8);
        }
        if (n >= 2 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xFE) {
            return new String(data, 2, n - 2, StandardCharsets.UTF_16LE);
        }
        if (n >= 2 && (data[0] & 0xFF) == 0xFE && (data[1] & 0xFF) == 0xFF) {
            return new String(data, 2, n - 2, StandardCharsets.UTF_16BE);
        }
        String utf8 = strictDecode(data, StandardCharsets.UTF_8);
        if (utf8 != null) {
            return utf8;
        }
        String gb = strictDecode(data, Charset.forName("GB18030"));
        if (gb != null && containsCjk(gb)) {
            return gb;
        }
        return new String(data, Charset.defaultCharset());
    }

    public static String read(Path file) throws IOException {
        return decode(Files.readAllBytes(file));
    }

    public static String read(FileHandle handle) {
        return decode(handle.readBytes());
    }

    public static String decodeStrict(byte[] data, Charset charset) {
        if (data == null) {
            return null;
        }
        String s = strictDecode(data, charset);
        if (s == null) {
            return null;
        }
        if (!s.isEmpty() && s.charAt(0) == '\uFEFF') {
            s = s.substring(1);
        }
        return s;
    }

    private static String strictDecode(byte[] data, Charset charset) {
        CharsetDecoder decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            CharBuffer out = decoder.decode(ByteBuffer.wrap(data));
            return out.toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }

    public static boolean containsCjk(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 0x3400 && c <= 0x9FFF) || (c >= 0xF900 && c <= 0xFAFF)) {
                return true;
            }
        }
        return false;
    }

    /** Returns a short description of the detected raw encoding (for diagnostics). */
    public static String detect(byte[] data) {
        if (data == null || data.length == 0) {
            return "empty";
        }
        int n = data.length;
        if (n >= 3 && (data[0] & 0xFF) == 0xEF && (data[1] & 0xFF) == 0xBB && (data[2] & 0xFF) == 0xBF) {
            return "UTF-8-BOM";
        }
        if (n >= 2 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xFE) {
            return "UTF-16LE";
        }
        if (n >= 2 && (data[0] & 0xFF) == 0xFE && (data[1] & 0xFF) == 0xFF) {
            return "UTF-16BE";
        }
        if (strictDecode(data, StandardCharsets.UTF_8) != null) {
            boolean ascii = true;
            for (byte b : data) {
                if ((b & 0x80) != 0) {
                    ascii = false;
                    break;
                }
            }
            return ascii ? "ASCII" : "UTF-8";
        }
        String gb = strictDecode(data, Charset.forName("GB18030"));
        if (gb != null && containsCjk(gb)) {
            return "GB18030/GBK";
        }
        return "platform(" + Charset.defaultCharset().name() + ")";
    }
}
