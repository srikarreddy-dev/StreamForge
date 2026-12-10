# StreamForge

## v0.9.0 development preview

Partition-aware watermarks, explicit idleness, coordinator snapshots, event accounting and a synthetic benchmark. See [milestones and limits](docs/v0.9.md). AI-assisted educational implementation.

## v0.4.0 milestone

SlidingAggregator implements overlapping event-time windows with bounded fan-out and state, allowed lateness, checked arithmetic and atomic event updates. The existing disk checkpoint format is for tumbling windows only; sliding state is in memory.

## v0.3.0 milestone

CheckpointFile writes bounded CRC32-checked snapshots with atomic filesystem replacement, including window size, watermark, lateness and open aggregates. Restore validates state. No sink transaction, fsync durability or exactly-once claim; CRC is not authentication.

An educational event-time stream processor in Java. It aggregates keyed events into tumbling windows, closes windows using explicit watermarks and supports bounded allowed lateness.

## Build and test

    mkdir -p build/classes
    javac -Xlint:all -Werror -d build/classes $(find src -name '*.java')
    java -ea -cp build/classes io.streamforge.WindowedAggregatorTest

## v0.2.0

- Event-time tumbling windows with checked arithmetic.
- Out-of-order events accepted until window end plus allowed lateness.
- Monotonic watermarks close windows and reject events after the lateness horizon.
- Stable output ordering and no duplicate emission.
- Checkpoint and restore of open aggregates, including lateness configuration.
- Java 17 and 21 CI; no third-party dependencies.

This is a single-process reference implementation. It has no network ingestion, partition coordination, exactly-once sink, durable checkpoint storage, sliding/session windows, backpressure or distributed watermark alignment. Late events are dropped rather than side-output or corrected.
