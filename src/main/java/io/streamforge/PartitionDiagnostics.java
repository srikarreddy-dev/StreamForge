package io.streamforge;

import java.math.BigInteger;
import java.util.OptionalLong;

/** Snapshot-only diagnostics, with explicit handling of uninitialized watermarks. */
public final class PartitionDiagnostics {
    private PartitionDiagnostics() {}
    public record Summary(int active, int uninitialized, OptionalLong minimum,
            OptionalLong maximum, BigInteger skewMillis) {}
    public static Summary summarize(PartitionedAggregator.Snapshot snapshot) {
        int active = 0, uninitialized = 0;
        long min = Long.MAX_VALUE, max = Long.MIN_VALUE;
        for (var partition : snapshot.partitions().values()) {
            if (!partition.active()) continue;
            active++;
            if (partition.watermark() == Long.MIN_VALUE) {
                uninitialized++;
                continue;
            }
            min = Math.min(min, partition.watermark());
            max = Math.max(max, partition.watermark());
        }
        if (active == uninitialized) {
            return new Summary(active, uninitialized, OptionalLong.empty(), OptionalLong.empty(),
                    BigInteger.ZERO);
        }
        return new Summary(active, uninitialized, OptionalLong.of(min), OptionalLong.of(max),
                BigInteger.valueOf(max).subtract(BigInteger.valueOf(min)));
    }
}
