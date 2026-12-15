package dev.ymtrphone.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArrivalTimingTest {
    @Test
    void remainingWholeSecondsAreFloored() {
        assertEquals(0, ArrivalTiming.remainingSeconds(1000, 1000));
        assertEquals(0, ArrivalTiming.remainingSeconds(1001, 1000));
        assertEquals(0, ArrivalTiming.remainingSeconds(1999, 1000));
        assertEquals(1, ArrivalTiming.remainingSeconds(2000, 1000));
        assertEquals(1, ArrivalTiming.remainingSeconds(2999, 1000));
        assertEquals(59, ArrivalTiming.remainingSeconds(59999, 0));
        assertEquals(60, ArrivalTiming.remainingSeconds(60000, 0));
        assertEquals(60, ArrivalTiming.remainingSeconds(60999, 0));
        assertEquals(0, ArrivalTiming.remainingSeconds(999, 1000));
        assertEquals(Integer.MAX_VALUE, ArrivalTiming.remainingSeconds(Long.MAX_VALUE, -1));
    }

    @Test
    void arrivalWordingFollowsThirtyAndSixtySecondBoundaries() {
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.ARRIVED, 0),
                ArrivalTiming.describe(-1));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.ARRIVED, 0),
                ArrivalTiming.describe(0));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.IMMINENT, 0),
                ArrivalTiming.describe(1));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.IMMINENT, 0),
                ArrivalTiming.describe(29));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.UNDER_MINUTE, 0),
                ArrivalTiming.describe(30));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.UNDER_MINUTE, 0),
                ArrivalTiming.describe(59));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.MINUTES, 1),
                ArrivalTiming.describe(60));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.MINUTES, 1),
                ArrivalTiming.describe(119));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.MINUTES, 2),
                ArrivalTiming.describe(120));
        assertEquals(new ArrivalTiming.Reading(ArrivalTiming.Band.MINUTES, 35_791_394),
                ArrivalTiming.describe(Integer.MAX_VALUE));
    }
}
