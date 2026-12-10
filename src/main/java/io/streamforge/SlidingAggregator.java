package io.streamforge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bounded in-memory hopping windows, with checked arithmetic and explicit watermarks. */
public final class SlidingAggregator {
    private record Key(String key, long start) {}
    private record Value(long count, long sum) {}
    private final long size, slide, lateness;
    private final int maxWindows;
    private long watermark = Long.MIN_VALUE;
    private final Map<Key, Value> windows = new HashMap<>();

    public SlidingAggregator(long size, long slide, long lateness, int maxWindows) {
        if (size <= 0 || slide <= 0 || slide > size || lateness < 0
                || (size - 1) / slide >= 1024 || maxWindows < 1 || maxWindows > 1_000_000) {
            throw new IllegalArgumentException("invalid window configuration");
        }
        this.size = size;
        this.slide = slide;
        this.lateness = lateness;
        this.maxWindows = maxWindows;
    }

    /** Updates all eligible windows atomically; returns how many accepted the event. */
    public synchronized int accept(WindowedAggregator.Event event) {
        long start = Math.multiplyExact(Math.floorDiv(event.timestampMillis(), slide), slide);
        Map<Key, Value> updates = new HashMap<>();
        int additions = 0;
        for (long i = 0; i <= (size - 1) / slide; i++) {
            long end = Math.addExact(start, size);
            if (event.timestampMillis() >= end) break;
            if (Math.addExact(end, lateness) > watermark) {
                Key key = new Key(event.key(), start);
                Value previous = windows.get(key);
                if (previous == null) {
                    additions++;
                    previous = new Value(0, 0);
                }
                updates.put(key, new Value(Math.addExact(previous.count(), 1),
                    Math.addExact(previous.sum(), event.value())));
            }
            if (i < (size - 1) / slide) start = Math.subtractExact(start, slide);
        }
        if (additions > maxWindows - windows.size()) throw new IllegalStateException("window capacity exceeded");
        windows.putAll(updates);
        return updates.size();
    }

    public synchronized List<WindowedAggregator.WindowResult> advanceWatermark(long next) {
        if (next < watermark) throw new IllegalArgumentException("watermark cannot decrease");
        watermark = next;
        var results = new ArrayList<WindowedAggregator.WindowResult>();
        var iterator = windows.entrySet().iterator();
        while (iterator.hasNext()) {
            var row = iterator.next();
            long end = Math.addExact(row.getKey().start(), size);
            if (Math.addExact(end, lateness) <= next) {
                results.add(new WindowedAggregator.WindowResult(row.getKey().key(), row.getKey().start(),
                    end, row.getValue().count(), row.getValue().sum()));
                iterator.remove();
            }
        }
        results.sort(Comparator.comparingLong(WindowedAggregator.WindowResult::startMillis)
            .thenComparing(WindowedAggregator.WindowResult::key));
        return List.copyOf(results);
    }

    public synchronized int openWindowCount() { return windows.size(); }
}
