# StreamForge

An educational event-time stream processor in Java. It aggregates keyed events into tumbling windows and closes windows using explicit watermarks.

## Build and test

    mkdir -p build/classes
    javac -Xlint:all -Werror -d build/classes $(find src -name '*.java')
    java -ea -cp build/classes io.streamforge.WindowedAggregatorTest

## v0.1.0

- Event-time tumbling windows with checked arithmetic.
- Out-of-order events are accepted while their window is open.
- Watermarks close windows and reject events behind the watermark.
- Stable output ordering and no duplicate emission.
- Checkpoint and restore of open aggregates.
- Java 17 and 21 CI; no third-party dependencies.

This is a single-process reference implementation. It has no network ingestion, partition coordination, exactly-once sink, durable checkpoint storage, sliding/session windows, backpressure or distributed watermark alignment. Late events are dropped rather than side-output or corrected.
