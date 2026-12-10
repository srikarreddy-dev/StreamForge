# StreamForge

[Product guide and edition roadmap](docs/product-guide.md) — usage, limits and planned commercial tiers.

**An educational event-time stream processor in Java.**  
**Version:** 1.0.0-rc.1 · **Status:** Release candidate, not a distributed streaming platform.

StreamForge aggregates keyed events into event-time windows, advances windows with explicit watermarks, supports bounded allowed lateness, and coordinates watermarks across a fixed set of local partitions.

## Capabilities

- Tumbling event-time windows with checked timestamp arithmetic.
- Sliding windows with bounded fan-out and in-memory state.
- Monotonic watermarks and explicit late-event policy.
- Bounded CRC32-checked disk checkpoints for the tumbling engine.
- Partition-aware minimum active watermark, explicit idle/activate controls and in-memory coordinator snapshots.
- Event accounting, regression tests and a synthetic 100,000-event benchmark.

## Build and test

Requires Java 17+; no third-party runtime dependencies.

\`\`\`bash
mkdir -p build/classes
javac -Xlint:all -Werror -d build/classes $(find src -name '*.java')
java -ea -cp build/classes io.streamforge.WindowedAggregatorTest
java -ea -cp build/classes io.streamforge.CheckpointFileTest
java -ea -cp build/classes io.streamforge.SlidingAggregatorTest
java -ea -cp build/classes io.streamforge.PartitionedAggregatorTest
java -ea -cp build/classes io.streamforge.PartitionBenchmark
\`\`\`

## Architecture and limits

This is a local, caller-driven reference implementation. Partition membership is fixed at construction; callers supply watermarks and idle/activation events. The partition coordinator snapshot is in memory and is not part of the tumbling engine's disk checkpoint. Sliding-window state is also in memory. There is no broker integration, automatic idleness detection, durable offsets, session windows, distributed watermark alignment, transactional sink or exactly-once guarantee. CRC32 detects accidental corruption, not malicious tampering.

See [v0.9 implementation notes](docs/v0.9.md) and the [v1.0 release gate](docs/v1.0-release-checklist.md).

## License status

No LICENSE file or SPDX license is currently declared. Do not assume reuse or redistribution rights until the maintainer chooses and records a license.
