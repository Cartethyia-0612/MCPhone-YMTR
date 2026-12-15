package dev.ymtrphone.client;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotspotSetTest {
    @Test
    void staleRegionsCannotDispatchAnOldRowAction() {
        HotspotSet set = new HotspotSet();
        AtomicInteger topup10 = new AtomicInteger();
        set.add(new HitRect(10, 20, 80, 20), topup10::incrementAndGet);
        set.rendered("scrolled-to-bottom");

        // Scrolling changes the state before another frame has rebuilt the regions.
        assertFalse(set.click(20, 25, "scrolled-to-top"));
        assertEquals(0, topup10.get());
        assertFalse(set.click(20, 25, "scrolled-to-top"), "the stale set was discarded");
    }

    @Test
    void currentRegionsRunOnceAndAreInvalidatedAfterTheAction() {
        HotspotSet set = new HotspotSet();
        AtomicInteger clicks = new AtomicInteger();
        set.add(new HitRect(10, 20, 80, 20), clicks::incrementAndGet);
        set.rendered("same-state");
        assertTrue(set.click(20, 25, "same-state"));
        assertEquals(1, clicks.get());
        assertFalse(set.click(20, 25, "same-state"), "double-click cannot repeat an old action");
        assertEquals(1, clicks.get());
    }

    @Test
    void lastAddedVisibleRegionWins() {
        HotspotSet set = new HotspotSet();
        AtomicInteger row = new AtomicInteger();
        AtomicInteger search = new AtomicInteger();
        set.add(new HitRect(10, 30, 80, 12), search::incrementAndGet);
        set.add(new HitRect(10, 30, 80, 20), row::incrementAndGet);
        set.rendered("one");
        assertTrue(set.click(20, 35, "one"));
        assertEquals(1, row.get());
        assertEquals(0, search.get());
    }
}
