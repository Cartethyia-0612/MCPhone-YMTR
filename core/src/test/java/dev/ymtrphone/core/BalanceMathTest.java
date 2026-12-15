package dev.ymtrphone.core;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.*;

class BalanceMathTest {
    @Test
    void packagesMatchYmtrTicketMachine() {
        assertEquals(10, TopupPackages.all().size());
        assertEquals(new TopupPackages.TopupPackage(0, 1, 10), TopupPackages.all().get(0));
        assertEquals(512, TopupPackages.all().get(9).emeralds());
        assertEquals(9728, TopupPackages.all().get(9).credit());
        assertTrue(TopupPackages.find(-1).isEmpty());
        assertTrue(TopupPackages.find(10).isEmpty());
    }

    @Test
    void balanceMayBeNegativeButCannotOverflow() {
        assertEquals(OptionalInt.of(5), BalanceMath.add(-5, 10));
        assertEquals(OptionalInt.of(Integer.MAX_VALUE), BalanceMath.add(Integer.MAX_VALUE - 10, 10));
        assertTrue(BalanceMath.add(Integer.MAX_VALUE, 1).isEmpty());
        assertTrue(BalanceMath.add(0, 0).isEmpty());
        assertTrue(BalanceMath.add(0, -1).isEmpty());
    }

    @Test
    void etaRoundsUpAndNeverGoesNegative() {
        assertEquals(0, BalanceMath.remainingSeconds(1000, 1000));
        assertEquals(1, BalanceMath.remainingSeconds(1001, 1000));
        assertEquals(1, BalanceMath.remainingSeconds(2000, 1000));
        assertEquals(2, BalanceMath.remainingSeconds(2001, 1000));
    }
}
