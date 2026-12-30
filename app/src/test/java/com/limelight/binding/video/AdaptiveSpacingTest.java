package com.limelight.binding.video;

import org.junit.Test;
import static org.junit.Assert.*;

public class AdaptiveSpacingTest {
    private final AdaptiveSpacing policy = new AdaptiveSpacing();
    private static final long FRAME = 16_666_667L;
    private static final long START = 10_000_000_000L;

    @Test public void quietAndDriftingCadenceStaysImmediate() {
        for (int i = 0; i < 3600; i++) {
            long t = START + i * (FRAME - 50_000);
            assertEquals(t, policy.target(t, t, 60_000, Long.MAX_VALUE));
        }
    }

    @Test public void jitterArmsThenSteadyCadenceReleases() {
        policy.target(START, START, 60_000, Long.MAX_VALUE);
        long late = START + FRAME + 2_000_000;
        assertEquals(late, policy.target(late, late, 60_000, Long.MAX_VALUE));
        long due = START + 2 * FRAME;
        assertEquals(late + FRAME - 267_000, policy.target(due, due, 60_000, Long.MAX_VALUE));
        assertEquals(due + FRAME, policy.target(due + FRAME, due + FRAME, 60_000, Long.MAX_VALUE));
    }

    @Test public void drainAndStallDoNotCarryDebt() {
        policy.target(START, START, 60_000, Long.MAX_VALUE);
        long late = START + FRAME + 5_000_000;
        policy.target(late, late, 60_000, Long.MAX_VALUE);
        long due = START + 2 * FRAME;
        assertEquals(due + 3_000_000, policy.target(due, due + 1_000_000, 60_000, Long.MAX_VALUE));
        policy.reset();
        assertEquals(due + 1, policy.target(due + 1, due + 1, 60_000, Long.MAX_VALUE));
        assertEquals(START * 2, policy.target(START * 2, START * 2, 60_000, Long.MAX_VALUE));
    }

    @Test public void lateWakeCannotRenewBudget() {
        for (int i = 0; i < 1000; i++) {
            long due = START + i * FRAME + (i % 2) * 6_000_000;
            long now = due + (i % 5) * 1_000_000;
            long target = policy.target(due, now, 60_000, Long.MAX_VALUE);
            assertTrue(target >= now);
            assertTrue(target <= Math.max(now, due + 3_000_000));
        }
    }

    private static final long FAST = 6_944_444L;

    private long early144(long latest, long work) {
        long late = START + FAST + 2_000_000;
        long due = START + 2 * FAST;
        policy.target(START, START, 144_000, Long.MAX_VALUE);
        policy.target(late, late, 144_000, Long.MAX_VALUE);
        return policy.target(due, due + work, 144_000, latest);
    }

    @Test public void highRefreshChargesWorkToOriginalBudget() {
        long due = START + 2 * FAST;
        assertEquals(due + 1_500_000, early144(Long.MAX_VALUE, 400_000));
        assertEquals(due + 1_800_000, early144(Long.MAX_VALUE, 1_800_000));
        assertEquals(due + FAST, policy.target(due + FAST, due + FAST, 144_000, Long.MAX_VALUE));
    }

    @Test public void assignedTurnAlwaysWins() {
        long latch = START + 2 * FAST + 250_000;
        assertEquals(latch, early144(latch, 0));
        assertEquals(latch + 1, early144(latch, 250_001));
    }

    @Test public void changingRateClearsJitterAndOtherRatesStayStock() {
        early144(Long.MAX_VALUE, 0);
        long t = START + 3 * FAST;
        assertEquals(t, policy.target(t, t, 60_000, Long.MAX_VALUE));
        assertEquals(t + 1, policy.target(t + 1, t + 1, 144_000, Long.MAX_VALUE));
        for (int i = 2; i <= 12; i++) {
            assertEquals(t + i, policy.target(t + i, t + i, 120_000, Long.MAX_VALUE));
        }
    }
}
