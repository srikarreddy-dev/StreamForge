package io.streamforge;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/** Snapshot-only diagnostics, with explicit handling of uninitialized watermarks. */
public final class PartitionDiagnostics {
    private PartitionDiagnostics() {}
    public record Summary(int active, int uninitialized, OptionalLong minimum,
            OptionalLong maximum, BigInteger skewMillis) {}
    public record Gate(Summary summary, List<String> findings, boolean passed) {}
    public record Profile(int schemaVersion, String profileId, int revision,
            BigInteger maxSkewMillis, int maxUninitialized) {
        public Profile {
            if (schemaVersion != 1 || profileId == null || !profileId.matches("[A-Za-z0-9_-]{1,64}")
                    || revision < 1 || maxSkewMillis == null || maxSkewMillis.signum() < 0
                    || maxSkewMillis.bitLength() > 64 || maxUninitialized < 0 || maxUninitialized > 1024) {
                throw new IllegalArgumentException("invalid watermark profile");
            }
        }
    }
    public record Review(Profile profile, Gate gate) {}
    public static Review review(PartitionedAggregator.Snapshot snapshot, Profile profile) {
        return new Review(profile, gate(snapshot, profile.maxSkewMillis(), profile.maxUninitialized()));
    }
    /** A snapshot-only gate; idle or uninitialized partitions are not evidence of alignment. */
    public static Gate gate(PartitionedAggregator.Snapshot snapshot, BigInteger maxSkewMillis,
            int maxUninitialized) {
        if (maxSkewMillis == null || maxSkewMillis.signum() < 0
                || maxUninitialized < 0 || maxUninitialized > 1024) {
            throw new IllegalArgumentException("invalid partition gate");
        }
        Summary summary = summarize(snapshot);
        var findings = new ArrayList<String>();
        if (summary.active() == 0) findings.add("no_active_partitions");
        else if (summary.minimum().isEmpty()) findings.add("no_initialized_watermarks");
        if (summary.uninitialized() > maxUninitialized) findings.add("uninitialized_limit");
        if (summary.minimum().isPresent() && summary.skewMillis().compareTo(maxSkewMillis) > 0) {
            findings.add("skew_limit");
        }
        return new Gate(summary, List.copyOf(findings), findings.isEmpty());
    }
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
