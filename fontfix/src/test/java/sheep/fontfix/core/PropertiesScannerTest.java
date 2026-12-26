package sheep.fontfix.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PropertiesScannerTest {
    @Test
    void handlesLfCrlfBomDuplicatesAndLgdxContinuations() {
        String text = "\uFEFFfont = SourceHanSerifSC-SemiBold.otf\r\n"
                + "Games = 开始游戏\r\n"
                + "Games = 新的开始\r\n"
                + "SupportRebels = 支持叛军\r\n"
                + "在原 [Conquered Civ] 地区的革命运动异常激烈。\r\n"
                + "Revolt = 造反!\r\n"
                + "# comment\r\n"
                + "Escaped = line\\u4e2d\\nnext\r\n"
                + "Empty =\r\n";
        PropertiesScanner.Result r = PropertiesScanner.parse(text);
        assertEquals("SourceHanSerifSC-SemiBold.otf", r.entries.get("font"));
        assertEquals("新的开始", r.entries.get("Games"));
        assertEquals(1, r.duplicates.size());
        assertEquals("Games", r.duplicates.get(0));
        assertEquals("支持叛军\n在原 [Conquered Civ] 地区的革命运动异常激烈。", r.entries.get("SupportRebels"));
        assertEquals("造反!", r.entries.get("Revolt"));
        assertEquals("line中\nnext", r.entries.get("Escaped"));
        assertEquals("", r.entries.get("Empty"));
        assertEquals(1, r.continuations.size());
        assertTrue(r.comments == 1);
    }

    @Test
    void keepsFirstHashCommentsAndColonSeparator() {
        PropertiesScanner.Result r = PropertiesScanner.parse("# header\nKey: value with = sign\nKey2= v2 \n");
        assertEquals("value with = sign", r.entries.get("Key"));
        assertEquals("v2", r.entries.get("Key2"));
        assertEquals(1, r.comments);
        assertTrue(r.blankLines >= 1);
    }
}
