package dev.ymtrphone.core;

import java.util.OptionalInt;

public final class BalanceMath {
    private BalanceMath() {}

    /** Returns the new balance, or empty rather than ever wrapping an int. */
    public static OptionalInt add(int balance, int credit) {
        if (credit <= 0) {
            return OptionalInt.empty();
        }
        long next = (long) balance + credit;
        if (next > Integer.MAX_VALUE) {
            return OptionalInt.empty();
        }
        return OptionalInt.of((int) next);
    }

    public static int remainingSeconds(long arrivalMillis, long nowMillis) {
        long remaining = arrivalMillis - nowMillis;
        if (remaining <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, (remaining + 999L) / 1000L);
    }
}
