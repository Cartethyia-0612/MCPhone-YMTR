package dev.ymtrphone.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HitRectTest {
    @Test
    void fullyClippedRowCannotStealAClickFromTheSearchBar() {
        HitRect clip = new HitRect(10, 30, 100, 120);
        HitRect hiddenRow = new HitRect(12, 0, 96, 27);
        assertTrue(hiddenRow.intersect(clip).isEmpty());
        assertFalse(hiddenRow.intersect(clip).contains(50, 25));
    }

    @Test
    void partiallyVisibleRowIsClickableOnlyInItsVisiblePart() {
        HitRect clip = new HitRect(10, 30, 100, 120);
        HitRect row = new HitRect(12, 25, 96, 27);
        HitRect visible = row.intersect(clip);
        assertEquals(new HitRect(12, 30, 96, 22), visible);
        assertFalse(visible.contains(50, 27));
        assertTrue(visible.contains(50, 31));
        assertFalse(visible.contains(50, 52));
    }

    @Test
    void noClipMeansTheWholeRegionIsClickable() {
        HitRect row = new HitRect(5, 8, 40, 20);
        assertEquals(row, row.intersect(null));
        assertTrue(row.contains(5, 8));
        assertFalse(row.contains(45, 28));
        assertFalse(new HitRect(1, 1, 0, 20).contains(1, 2));
    }
}
