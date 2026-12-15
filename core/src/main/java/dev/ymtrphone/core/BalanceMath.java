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

}
