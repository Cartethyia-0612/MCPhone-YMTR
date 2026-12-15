package dev.ymtrphone.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RouteLabelTest {
    @Test
    void ordinaryNamesAreUnchanged() {
        RouteLabel label = RouteLabel.parse("1号线");
        assertEquals("1号线", label.name());
        assertEquals("", label.remark());
        assertEquals("1号线", label.compact());
        assertEquals("", RouteLabel.parse(null).compact());
        assertEquals("", RouteLabel.parse("   ").compact());
    }

    @Test
    void doubleBarSeparatesNameAndRemark() {
        RouteLabel express = RouteLabel.parse("1号线||快车");
        assertEquals("1号线", express.name());
        assertEquals("快车", express.remark());
        assertEquals("1号线 · 快车", express.compact());

        assertEquals("上行", RouteLabel.parse("环线||上行").remark());
        assertEquals("区间车", RouteLabel.parse("2号线||区间车").remark());
        assertEquals("3号线", RouteLabel.parse(" 3号线 || 区间车 ").name());
        assertEquals("区间车", RouteLabel.parse(" 3号线 || 区间车 ").remark());
    }

    @Test
    void onlyTheFirstDoubleBarIsTheNameSeparator() {
        RouteLabel label = RouteLabel.parse("1号线|主线||快车||工作日");
        assertEquals("1号线 主线", label.name());
        assertEquals("快车 工作日", label.remark());
        assertEquals("1号线 主线 · 快车 工作日", label.compact());
    }

    @Test
    void missingPartsAndFallbackNameDoNotLoseTheRemark() {
        RouteLabel noteOnly = RouteLabel.parse("||快车");
        assertEquals("", noteOnly.name());
        assertEquals("快车", noteOnly.remark());
        assertEquals("快车", noteOnly.compact());
        assertEquals("H9 · 快车", noteOnly.withFallbackName("H9").compact());

        RouteLabel nameOnly = RouteLabel.parse("1号线||");
        assertEquals("1号线", nameOnly.name());
        assertEquals("", nameOnly.remark());
        assertEquals("1号线", nameOnly.compact());
    }

    @Test
    void ymtrSpellingRoundTripsTheSeparateNote() {
        RouteLabel label = RouteLabel.parse("1号线|主线||快车");
        assertEquals("1号线 主线||快车", label.toYmtrName());
        assertEquals(label, RouteLabel.parse(label.toYmtrName()));
        assertEquals("1号线", RouteLabel.parse("1号线").toYmtrName());
        assertEquals("||快车", new RouteLabel("", "快车").toYmtrName());
    }
}
