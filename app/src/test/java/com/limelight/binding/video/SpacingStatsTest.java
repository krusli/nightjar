package com.limelight.binding.video;

import org.junit.Test;
import java.io.StringWriter;
import static org.junit.Assert.*;

public class SpacingStatsTest {
    @Test public void onlyAdjustedRequestsContributeToMeanAndMaximum() {
        SpacingStats stats = new SpacingStats();
        assertTrue(stats.summary(1, "off").endsWith("off"));
        stats.released(2, -1);
        stats.released(3, 0);
        assertTrue(stats.summary(3, null).contains("ready | 0/1"));
        stats.released(4, 1_500_000);
        stats.released(5, 500_000);
        assertTrue(stats.summary(6, null).contains("active | 2/3 adjusted | avg 1.000 max 1.500 ms"));
        stats.released(3_000_000_000L, 0);
        assertTrue(stats.summary(3_000_000_000L, null).contains("ready | 2/4"));
        assertTrue(stats.summary(6_000_000_000L, null).contains("waiting"));
        assertTrue(stats.summary(6_000_000_000L, "VRR on").contains("VRR on"));
    }

    @Test public void exportedRowsDistinguishOffBypassedReadyAndAdjusted() throws Exception {
        FrameLatencyStats stats = new FrameLatencyStats();
        assertTrue(FrameLatencyStats.csvHeader(true).endsWith(",adaptive_spacing_enabled,adaptive_spacing_ns\n"));
        assertEquals(FrameLatencyStats.CSV_HEADER, FrameLatencyStats.csvHeader(false));
        for (int i = 1; i <= 4; i++) {
            long delta = i == 1 ? 750_000 : i == 2 ? 0 : -1;
            long release = i * 10_000_000L;
            long target = release + Math.max(delta, 0);
            stats.onDecoderInput(i, 100 * i, release - 500, release - 400, release - 300, (char) 1);
            stats.onDecoderOutput(i, 100 * i, release - 100);
            stats.onOutputHandedOff(i, release, target, target, false, delta);
            StringWriter out = new StringWriter();
            long size = stats.writeCsv(out, null, true, i != 4);
            String row = out.toString();
            assertEquals(row.length(), size);
            assertEquals(FrameLatencyStats.csvHeader(true).split(",", -1).length, row.split(",", -1).length);
            assertTrue(row.endsWith(i == 1 ? ",1,750000\n" : i == 2 ? ",1,0\n" : i == 3 ? ",1,\n" : ",0,\n"));
        }
    }
}
