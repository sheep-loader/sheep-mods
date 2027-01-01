package sheep.fontfix.core;

import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextEncodingTest {
    @Test
    void decodesUtf8PlainAndBom() {
        byte[] plain = "中文 Abc 123".getBytes(StandardCharsets.UTF_8);
        assertEquals("中文 Abc 123", TextEncoding.decode(plain));
        byte[] withBom = new byte[plain.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(plain, 0, withBom, 3, plain.length);
        assertEquals("中文 Abc 123", TextEncoding.decode(withBom));
        assertEquals("UTF-8-BOM", TextEncoding.detect(withBom));
    }

    @Test
    void decodesLegacyGb18030LikeTheTranslationPack() {
        byte[] gbk = "迈松;拉贾布;穆德里克;".getBytes(Charset.forName("GB18030"));
        assertEquals("迈松;拉贾布;穆德里克;", TextEncoding.decode(gbk));
        assertEquals("GB18030/GBK", TextEncoding.detect(gbk));
        assertTrue(TextEncoding.containsCjk(TextEncoding.decode(gbk)));
    }

    @Test
    void decodesUtf16WithBom() {
        byte[] le = "测试".getBytes(StandardCharsets.UTF_16LE);
        byte[] withBom = new byte[le.length + 2];
        withBom[0] = (byte) 0xFF;
        withBom[1] = (byte) 0xFE;
        System.arraycopy(le, 0, withBom, 2, le.length);
        assertEquals("测试", TextEncoding.decode(withBom));
    }

    @Test
    void asciiStaysAscii() {
        assertEquals("ASCII", TextEncoding.detect("plain text;1;2;".getBytes(StandardCharsets.US_ASCII)));
        assertFalse(TextEncoding.containsCjk("plain text"));
    }
}
