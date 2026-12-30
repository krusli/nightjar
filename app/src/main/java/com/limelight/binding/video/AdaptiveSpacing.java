package com.limelight.binding.video;

/** Decoder-thread timestamps only. No waiting or extra buffers. */
final class AdaptiveSpacing {
    private long previousDue;
    private long previousTarget;
    private int recentJitter;
    private int previousRate;

    void reset() {
        previousDue = previousTarget = 0;
        recentJitter = previousRate = 0;
    }

    long target(long due, long now, int rate, long latest) {
        boolean high = rate == 144_000;
        if (!high && rate != 60_000) {
            reset();
            return now;
        }
        long frame = high ? 6_944_444L : 16_666_667L;
        // 144 fps replay knee: 81% of the 3 ms hitch reduction at half its cap.
        long limit = high ? 1_500_000L : 3_000_000L;
        long catchUp = high ? 111_000L : 267_000L;
        long threshold = high ? 417_000L : 1_000_000L;
        long gap = due - previousDue;
        // Readiness is measured before spacing. Our own adjustments cannot keep the gate open.
        if (rate != previousRate || gap <= 0 || gap > 2 * frame) {
            reset();
        } else {
            recentJitter = ((recentJitter << 1) | (Math.abs(gap - frame) >= threshold ? 1 : 0)) & 0xff;
        }
        previousDue = due;
        previousRate = rate;
        long target = now;
        if (Integer.bitCount(recentJitter) >= 2 && gap < frame) {
            // Charge late work against the original budget and respect any earlier live latch.
            long until = Math.min(latest, Math.min(due + limit, previousTarget + frame - catchUp));
            target = Math.max(now, until);
        }
        previousTarget = target;
        return target;
    }
}
