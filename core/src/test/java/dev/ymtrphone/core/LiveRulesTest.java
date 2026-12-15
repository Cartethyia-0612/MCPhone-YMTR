package dev.ymtrphone.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveRulesTest {
    private static LiveRules.PathStop stop(boolean platform, boolean serving, boolean passThrough) {
        return new LiveRules.PathStop(platform, serving, passThrough);
    }

    @Test
    void terminalScheduleEntryIsInRange() {
        assertTrue(LiveRules.arrivalInRange(0, 6));
        assertTrue(LiveRules.arrivalInRange(5, 6), "the last station is still a station");
        assertFalse(LiveRules.arrivalInRange(-1, 6));
        assertFalse(LiveRules.arrivalInRange(6, 6));
        assertFalse(LiveRules.arrivalInRange(0, 0));
    }

    @Test
    void skipsPassThroughAndNonServingStopsToFindNextBoardingStop() {
        List<LiveRules.PathStop> path = List.of(
                stop(true, true, true),       // the train is currently dwelling at a pass-through stop
                stop(false, true, false),     // a siding is not a boarding stop
                stop(true, true, true),       // another pass-through point
                stop(true, false, false),     // a platform point at which this train does not stop
                stop(true, true, false));     // the next stop where doors open
        assertEquals(4, LiveRules.nextBoardingStopIndex(path, 0));
        assertEquals(4, LiveRules.nextBoardingStopIndex(path, 3));
    }

    @Test
    void reportsTerminalAndFirstStopOnOrderedPath() {
        List<LiveRules.PathStop> path = List.of(
                stop(true, true, false),
                stop(true, true, true),
                stop(true, true, false));
        assertEquals(0, LiveRules.nextBoardingStopIndex(path, 0), "a train dwelling at a station has not left it");
        assertEquals(2, LiveRules.nextBoardingStopIndex(path, 1), "path order already covers reverse direction");
        assertEquals(2, LiveRules.nextBoardingStopIndex(path, 2), "a terminal is a boarding stop too");
    }

    @Test
    void omitsTrainWhenTheRestOfItsPathCannotBoard() {
        assertEquals(-1, LiveRules.nextBoardingStopIndex(List.of(
                stop(true, true, true), stop(false, true, false)), 0));
        assertEquals(-1, LiveRules.nextBoardingStopIndex(List.of(
                stop(true, true, false)), 1));
        assertEquals(-1, LiveRules.nextBoardingStopIndex(List.of(), 0));
        assertEquals(-1, LiveRules.nextBoardingStopIndex(null, 0));
    }

    @Test
    void negativeCurrentIndexStartsAtPathBeginning() {
        assertEquals(0, LiveRules.nextBoardingStopIndex(List.of(stop(true, true, false)), -4));
    }

    @Test
    void routeSettingCoversSavedPathsWithoutTheirOwnPassThroughCopy() {
        assertTrue(LiveRules.isPassThroughStop(false, List.of(true)));
        assertTrue(LiveRules.isPassThroughStop(true, List.of(false)), "the path flag remains authoritative");
        assertFalse(LiveRules.isPassThroughStop(false, List.of(false)));
        assertFalse(LiveRules.isPassThroughStop(false, List.of(true, false)),
                "another matching stop lets passengers board");
        assertFalse(LiveRules.isPassThroughStop(false, List.of()));
    }
}
