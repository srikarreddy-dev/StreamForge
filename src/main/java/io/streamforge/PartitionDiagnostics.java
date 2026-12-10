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
    public record Evidence(Review review, String sha256) {}
    public static Evidence evidence(PartitionedAggregator.Snapshot snapshot, Profile profile) {
        var review = review(snapshot, profile);
        var fields = new ArrayList<String>(List.of("streamforge-watermark-v1",
                profile.profileId(), Integer.toString(profile.revision()),
                profile.maxSkewMillis().toString(), Integer.toString(profile.maxUninitialized()),
                Boolean.toString(review.gate().passed()), String.join(",", review.gate().findings())));
        for (var entry : new java.util.TreeMap<>(snapshot.partitions()).entrySet()) {
            fields.add(entry.getKey());
            fields.add(Boolean.toString(entry.getValue().active()));
            fields.add(Long.toString(entry.getValue().watermark()));
        }
        return new Evidence(review, evidenceDigest(fields.toArray(String[]::new)));
    }

    private static String evidenceDigest(String... fields) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            for (String field : fields) {
                byte[] raw = field.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                digest.update(java.nio.ByteBuffer.allocate(4).putInt(raw.length).array());
                digest.update(raw);
            }
            return java.util.HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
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
