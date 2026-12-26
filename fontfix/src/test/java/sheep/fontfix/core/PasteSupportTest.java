package sheep.fontfix.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasteSupportTest {
    @Test
    void pastesChineseAndNormalisesWhitespace() {
        assertEquals("大汉 帝国", PasteSupport.sanitize("大汉\r\n\t帝国"));
        assertEquals("㐀㐁龘", PasteSupport.sanitize("  㐀㐁龘  "));
    }

    @Test
    void dropsSupplementarySurrogatesBecauseBitmapFontIsBmpOnly() {
        String withAstral = "A\uD840\uDC00B"; // U+20000 (CJK Ext B) as a surrogate pair
        String out = PasteSupport.sanitize(withAstral);
        assertEquals("AB", out);
    }

    @Test
    void capsVeryLongPaste() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 500; i++) {
            sb.append('汉');
        }
        String out = PasteSupport.sanitize(sb.toString());
        assertEquals(128, out.length());
        assertFalse(out.isEmpty());
        assertTrue(out.charAt(0) == '汉');
    }

    @Test
    void rejectsControlCharactersOnlyInput() {
        assertEquals("", PasteSupport.sanitize("\u0000\u0001\r\n\t"));
        assertEquals("", PasteSupport.sanitize(null));
    }
}
