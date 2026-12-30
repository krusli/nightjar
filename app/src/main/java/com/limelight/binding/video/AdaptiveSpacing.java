package com.limelight.binding.video;

/** One decoder thread. No queued buffers or sleeping. Times are in the MediaCodec clock. */
final class AdaptiveSpacing {
    private static final long FRAME = 16_666_667L;
    private static final long LIMIT = 3_000_000L;
    private long previousDue;
    private long previousTarget;
    private int recentJitter;

    void reset() {
        previousDue = previousTarget = 0;
        recentJitter = 0;
    }

    long target(long due, long now) {
        long gap = due - previousDue;
        // Start over on a stall, a drain or a clock jump. Measure readiness before
        // spacing, so our own timestamp adjustments cannot keep the gate open.
        if (previousDue == 0 || gap <= 0 || gap > 2 * FRAME) {
            reset();
        } else {
            recentJitter = ((recentJitter << 1) | (Math.abs(gap - FRAME) >= 1_000_000L ? 1 : 0)) & 0xff;
        }
        previousDue = due;
        // A single isolated deviation does not arm the next eight frames.
        long target = now;
        if (Integer.bitCount(recentJitter) >= 2 && gap < FRAME) {
            target = Math.max(now, Math.min(due + LIMIT, previousTarget + FRAME - 267_000L));
        }
        previousTarget = target;
        return target;
    }
}
