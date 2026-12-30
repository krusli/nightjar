package com.limelight.binding.video;

import java.util.Locale;

/** Timestamp requests, not measured scanout. One writer on the output thread.
 * Readers sample cumulative totals at HUD cadence, never blocking the decoder. */
final class SpacingStats {
    static final boolean BUILD = com.limelight.BuildConfig.APPLICATION_ID.endsWith(".spacing");
    private volatile long eligible, adjusted, totalNs, maxNs, lastChangeNs, lastEligibleNs;

    void released(long now, long changeNs) {
        if (changeNs < 0) return;
        if (changeNs > 0) {
            totalNs += changeNs;
            if (changeNs > maxNs) maxNs = changeNs;
            lastChangeNs = now;
            adjusted++;
        }
        lastEligibleNs = now;
        eligible++;
    }

    String summary(long now, String reason) {
        long changed = adjusted;
        long checked = eligible;
        String state = reason != null ? reason
                : changed > 0 && now - lastChangeNs < 2_000_000_000L ? "active"
                : checked == 0 || now - lastEligibleNs >= 2_000_000_000L ? "waiting for eligible frames"
                : "ready";
        String line = "Adaptive spacing: " + state;
        if (reason != null && checked == 0) return line;
        line += " | " + changed + "/" + checked + " adjusted";
        if (changed == 0) return line;
        return line + String.format(Locale.ROOT, " | avg %.3f max %.3f ms",
                totalNs / (changed * 1e6), maxNs / 1e6);
    }

    static void appendCsv(StringBuilder row, boolean enabled, long changeNs) {
        row.append(enabled ? ",1," : ",0,");
        if (changeNs >= 0) row.append(changeNs);
    }
}
