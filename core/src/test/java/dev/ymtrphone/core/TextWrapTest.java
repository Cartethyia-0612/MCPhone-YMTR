package dev.ymtrphone.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextWrapTest {
    private static final ToIntFunction<String> MONOSPACE =
            value -> value.codePointCount(0, value.length()) * 10;

    private static boolean startsWithClosingPunctuation(String line) {
        return !line.isEmpty() && "，。、；：！？）】》」』".indexOf(line.codePointAt(0)) >= 0;
    }

    @Test
    void keepsFullStopWithItsSentenceAndPrefersAClauseBoundary() {
        List<String> lines = TextWrap.wrap("绿宝石不足，未扣任何物品。", 120, MONOSPACE);
        assertEquals(List.of("绿宝石不足，", "未扣任何物品。"), lines);
        assertEquals("绿宝石不足，未扣任何物品。", String.join("", lines));
        for (String line : lines) {
            assertFalse(startsWithClosingPunctuation(line), line);
        }
    }

    @Test
    void closingPunctuationNeverGetsItsOwnLine() {
        String text = "起点和终点相同，无需乘车。";
        for (int width = 20; width <= 180; width += 10) {
            List<String> lines = TextWrap.wrap(text, width, MONOSPACE);
            assertEquals(text, String.join("", lines), "width=" + width);
            for (String line : lines) {
                assertFalse(line.isEmpty(), "width=" + width);
                assertFalse(startsWithClosingPunctuation(line), "width=" + width + " line=" + line);
            }
        }
    }

    @Test
    void latinWordsStayWholeAndAreJoinedBySingleSpaces() {
        String text = "Not enough emeralds. Nothing was taken.";
        List<String> lines = TextWrap.wrap(text, 120, MONOSPACE);
        assertEquals("Not enough emeralds. Nothing was taken.", String.join(" ", lines));
        for (String line : lines) {
            assertFalse(line.isBlank());
            assertFalse(line.startsWith(" "));
            assertFalse(line.endsWith(" "));
        }
        assertEquals(List.of("Not enough", "emeralds.", "Nothing was", "taken."), lines);
    }

    @Test
    void summaryFragmentsWrapOnlyBetweenCompleteParts() {
        List<String> fragments = List.of("3 站", "0 次换乘", "约 6 分钟");
        List<String> lines = TextWrap.flow(fragments, " · ", 120, MONOSPACE);
        assertEquals(List.of("3 站 · 0 次换乘", "约 6 分钟"), lines);
        assertEquals("3 站 · 0 次换乘 · 约 6 分钟", String.join(" · ", lines));
        assertTrue(lines.stream().noneMatch(line -> line.contains("约约")));
    }

    @Test
    void flowSplitsAnOversizedSingleFragmentInsteadOfClippingIt() {
        String longDestination = "这是一个很长很长的目的地名称";
        List<String> lines = TextWrap.flow(List.of("1 次换乘", longDestination), " · ", 80, MONOSPACE);
        assertTrue(String.join("", lines).endsWith(longDestination));
        for (String line : lines) {
            assertTrue(MONOSPACE.applyAsInt(line) <= 80, line);
        }
    }

    @Test
    void explicitParagraphBreaksAndEmptyTextArePreserved() {
        assertEquals(List.of("甲", "乙"), TextWrap.wrap("甲\n乙", 90, MONOSPACE));
        assertEquals(List.of(""), TextWrap.wrap("", 90, MONOSPACE));
        assertEquals(List.of(""), TextWrap.wrap("   ", 90, MONOSPACE));
    }
}
