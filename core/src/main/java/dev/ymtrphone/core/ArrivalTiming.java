package dev.ymtrphone.core;

/** Live-arrival clock rules, following YMTR's PIDS instead of rounding an ETA up. */
public final class ArrivalTiming {
    public enum Band {
        ARRIVED,
        IMMINENT,
        UNDER_MINUTE,
        MINUTES
    }

    public record Reading(Band band, int minutes) {}

    private ArrivalTiming() {}

    /**
     * Whole seconds still to wait, floored as YMTR's PIDS does. A future arrival less than
     * one second away therefore has zero whole seconds left, not one rounded-up second.
     */
    public static int remainingSeconds(long arrivalMillis, long nowMillis) {
        if (arrivalMillis <= nowMillis) {
            return 0;
        }
        long remaining = arrivalMillis - nowMillis;
        if (remaining < 0) {
            return Integer.MAX_VALUE;
        }
        return (int) Math.min(Integer.MAX_VALUE, remaining / 1000L);
    }

    /**
     * Classifies an ETA already expressed in whole, floored seconds.
     * The 30-second and 60-second boundaries belong to the longer wording.
     */
    public static Reading describe(int etaSeconds) {
        if (etaSeconds <= 0) {
            return new Reading(Band.ARRIVED, 0);
        }
        if (etaSeconds < 30) {
            return new Reading(Band.IMMINENT, 0);
        }
        if (etaSeconds < 60) {
            return new Reading(Band.UNDER_MINUTE, 0);
        }
        return new Reading(Band.MINUTES, etaSeconds / 60);
    }
}
