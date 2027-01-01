package sheep.fontfix.core;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FontCoverageTest {
    private static CmapCoverage sansRegular;
    private static CmapCoverage sansBold;
    private static CmapCoverage serifBold;

    private static byte[] resource(String name) throws Exception {
        InputStream in = FontCoverageTest.class.getClassLoader().getResourceAsStream(name);
        assertNotNull(in, "missing test resource " + name);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    @BeforeAll
    static void load() throws Exception {
        sansRegular = CmapCoverage.parse(resource("META-INF/sheep-fontfix/fonts/NotoSansSC-Regular.otf"));
        sansBold = CmapCoverage.parse(resource("META-INF/sheep-fontfix/fonts/NotoSansSC-Bold.otf"));
        serifBold = CmapCoverage.parse(resource("META-INF/sheep-fontfix/fonts/NotoSerifSC-Bold.otf"));
    }

    @Test
    void serifCoversAllBmpCjkUnifiedAndExtensionA() {
        for (int cp = 0x4E00; cp <= 0x9FFF; cp++) {
            assertTrue(serifBold.covers(cp), "missing CJK U+" + Integer.toHexString(cp));
        }
        for (int cp = 0x3400; cp <= 0x4DBF; cp++) {
            assertTrue(serifBold.covers(cp), "missing Ext-A U+" + Integer.toHexString(cp));
        }
        assertTrue(serifBold.total() > 30000);
    }

    @Test
    void bundledChainCoversTranslationPackEdgeCharacters() {
        // The archive's own charset omitted these characters even though its text uses them.
        String edge = "卬哒唃－｛｝";
        for (int i = 0; i < edge.length(); i++) {
            char c = edge.charAt(i);
            assertTrue(serifBold.covers(c) || sansRegular.covers(c) || sansBold.covers(c),
                    "edge character not covered: " + c);
        }
        // Extension A sample.
        char[] extA = {(char) 0x3400, (char) 0x3401, (char) 0x4DBF};
        for (char c : extA) {
            assertTrue(serifBold.covers(c));
        }
    }

    @Test
    void bundleChainCoversGbkLevel1AndPunctuation() {
        int checked = 0;
        for (int hi = 0xB0; hi <= 0xD7; hi++) {
            for (int lo = 0xA1; lo <= 0xFE; lo++) {
                byte[] b = {(byte) hi, (byte) lo};
                String s = new String(b, java.nio.charset.Charset.forName("GB2312"));
                if (s.length() == 1) {
                    char c = s.charAt(0);
                    if (c < 0x4E00 || c > 0x9FFF) {
                        continue; // PUA/user-defined rows in the raw 0xB0-0xD7 x 0xA1-0xFE matrix
                    }
                    assertTrue(serifBold.covers(c) || sansRegular.covers(c), "GB2312 char missing: " + c);
                    checked++;
                }
            }
        }
        assertTrue(checked > 3000);
        String punctuation = "，。、；：？！“”‘’（）【】《》「」『』—…·～％＋－×÷＝￥";
        for (int i = 0; i < punctuation.length(); i++) {
            char c = punctuation.charAt(i);
            assertTrue(sansRegular.covers(c) && serifBold.covers(c), "punctuation missing: " + c);
        }
    }

    @Test
    void scSubsetDoesNotCoverEveryEuropeanDiacriticSoGameRobotoIsUsedAsLastFallback() {
        // Documents why FontEngine appends the game's own Roboto/EBGaramond as the last fallback.
        assertFalse(sansRegular.covers('ą'));
        assertFalse(sansRegular.covers('ś'));
        assertFalse(serifBold.covers('ą'));
    }

    @Test
    void bundledFaceCountsAllMappedBmpCodePoints() {
        // The SC SubsetOTF faces cover >30k BMP code points (all CJK Unified + Ext A). Any
        // supplementary-plane characters outside that set are reported separately by FontScan.
        assertTrue(serifBold.total() > 30000);
        assertTrue(sansRegular.total() > 30000);
    }
}
