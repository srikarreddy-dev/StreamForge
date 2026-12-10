package io.streamforge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Event-time tumbling-window counter with explicit watermarks and checkpoints. */
public final class WindowedAggregator {
    public record Event(String key, long timestampMillis, long value) {
        public Event {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("event key must be non-empty");
            }
        }
    }

    public record WindowResult(String key, long startMillis, long endMillis, long count, long sum) {}
    public record AggregateSnapshot(String key, long startMillis, long count, long sum) {}
    public record Checkpoint(long watermarkMillis, List<AggregateSnapshot> aggregates) {
        public Checkpoint {
            aggregates = List.copyOf(aggregates);
        }
    }

    private record WindowKey(String key, long start) {}
    private static final class Aggregate {
        private long count;
        private long sum;

        private Aggregate(long count, long sum) {
            this.count = count;
            this.sum = sum;
        }
    }

    private final long windowSizeMillis;
    private long watermarkMillis = Long.MIN_VALUE;
    private final Map<WindowKey, Aggregate> windows = new HashMap<>();

    public WindowedAggregator(long windowSizeMillis) {
        if (windowSizeMillis <= 0) {
            throw new IllegalArgumentException("window size must be positive");
        }
        this.windowSizeMillis = windowSizeMillis;
    }

    public synchronized boolean accept(Event event) {
        if (event.timestampMillis() < watermarkMillis) {
            return false;
        }
        long start = Math.multiplyExact(Math.floorDiv(event.timestampMillis(), windowSizeMillis),
                windowSizeMillis);
        Math.addExact(start, windowSizeMillis);
        WindowKey key = new WindowKey(event.key(), start);
        Aggregate current = windows.get(key);
        long count = current == null ? 1 : Math.addExact(current.count, 1);
        long sum = current == null ? event.value() : Math.addExact(current.sum, event.value());
        windows.put(key, new Aggregate(count, sum));
        return true;
    }

    public synchronized List<WindowResult> advanceWatermark(long nextWatermarkMillis) {
        if (nextWatermarkMillis < watermarkMillis) {
            throw new IllegalArgumentException("watermark cannot move backwards");
        }
        watermarkMillis = nextWatermarkMillis;
        List<WindowResult> emitted = new ArrayList<>();
        var iterator = windows.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<WindowKey, Aggregate> entry = iterator.next();
            long end = Math.addExact(entry.getKey().start(), windowSizeMillis);
            if (end <= watermarkMillis) {
                Aggregate aggregate = entry.getValue();
                emitted.add(new WindowResult(entry.getKey().key(), entry.getKey().start(),
                        end, aggregate.count, aggregate.sum));
                iterator.remove();
            }
        }
        emitted.sort(Comparator.comparingLong(WindowResult::startMillis)
                .thenComparing(WindowResult::key));
        return List.copyOf(emitted);
    }

    public synchronized Checkpoint checkpoint() {
        List<AggregateSnapshot> snapshots = new ArrayList<>();
        for (Map.Entry<WindowKey, Aggregate> entry : windows.entrySet()) {
            snapshots.add(new AggregateSnapshot(entry.getKey().key(), entry.getKey().start(),
                    entry.getValue().count, entry.getValue().sum));
        }
        snapshots.sort(Comparator.comparingLong(AggregateSnapshot::startMillis)
                .thenComparing(AggregateSnapshot::key));
        return new Checkpoint(watermarkMillis, snapshots);
    }

    public static WindowedAggregator restore(long windowSizeMillis, Checkpoint checkpoint) {
        if (checkpoint == null) {
            throw new IllegalArgumentException("checkpoint cannot be null");
        }
        WindowedAggregator restored = new WindowedAggregator(windowSizeMillis);
        restored.watermarkMillis = checkpoint.watermarkMillis();
        for (AggregateSnapshot snapshot : checkpoint.aggregates()) {
            if (snapshot.key() == null || snapshot.key().isBlank() || snapshot.count() <= 0) {
                throw new IllegalArgumentException("invalid aggregate snapshot");
            }
            long end = Math.addExact(snapshot.startMillis(), windowSizeMillis);
            if (end <= restored.watermarkMillis
                    || Math.floorMod(snapshot.startMillis(), windowSizeMillis) != 0) {
                throw new IllegalArgumentException("checkpoint contains a closed or misaligned window");
            }
            WindowKey key = new WindowKey(snapshot.key(), snapshot.startMillis());
            if (restored.windows.putIfAbsent(key, new Aggregate(snapshot.count(), snapshot.sum())) != null) {
                throw new IllegalArgumentException("duplicate window in checkpoint");
            }
        }
        return restored;
    }

    public synchronized long watermarkMillis() {
        return watermarkMillis;
    }

    public synchronized int openWindowCount() {
        return windows.size();
    }
}
