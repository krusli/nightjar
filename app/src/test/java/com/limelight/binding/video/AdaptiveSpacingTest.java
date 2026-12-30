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
            assertEquals(t, policy.target(t, t));
        }
    }

    @Test public void jitterArmsThenSteadyCadenceReleases() {
        policy.target(START, START);
        long late = START + FRAME + 2_000_000;
        assertEquals(late, policy.target(late, late));
        long due = START + 2 * FRAME;
        assertEquals(late + FRAME - 267_000, policy.target(due, due));
        assertEquals(due + FRAME, policy.target(due + FRAME, due + FRAME));
    }

    @Test public void drainAndStallDoNotCarryDebt() {
        policy.target(START, START);
        long late = START + FRAME + 5_000_000;
        policy.target(late, late);
        long due = START + 2 * FRAME;
        assertEquals(due + 3_000_000, policy.target(due, due + 1_000_000));
        policy.reset();
        assertEquals(due + 1, policy.target(due + 1, due + 1));
        assertEquals(START * 2, policy.target(START * 2, START * 2));
    }

    @Test public void lateWakeCannotRenewBudget() {
        for (int i = 0; i < 1000; i++) {
            long due = START + i * FRAME + (i % 2) * 6_000_000;
            long now = due + (i % 5) * 1_000_000;
            long target = policy.target(due, now);
            assertTrue(target >= now);
            assertTrue(target <= Math.max(now, due + 3_000_000));
        }
    }
}
