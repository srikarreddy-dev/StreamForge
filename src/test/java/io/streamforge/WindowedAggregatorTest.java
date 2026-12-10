package io.streamforge;

import java.util.List;

public final class WindowedAggregatorTest {
    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) {
        WindowedAggregator aggregator = new WindowedAggregator(1_000);
        check(aggregator.accept(new WindowedAggregator.Event("orders", 100, 3)), "first event accepted");
        check(aggregator.accept(new WindowedAggregator.Event("orders", 900, 4)), "out-of-order event in open window accepted");
        check(aggregator.accept(new WindowedAggregator.Event("payments", 500, 10)), "second key accepted");
        check(aggregator.advanceWatermark(999).isEmpty(), "window should remain open before end");
        List<WindowedAggregator.WindowResult> closed = aggregator.advanceWatermark(1_000);
        check(closed.size() == 2, "two keys should produce two windows");
        check(closed.get(0).key().equals("orders") && closed.get(0).count() == 2
                && closed.get(0).sum() == 7, "orders aggregate should be correct");
        check(closed.get(1).key().equals("payments") && closed.get(1).sum() == 10,
                "payments aggregate should be correct");
        check(!aggregator.accept(new WindowedAggregator.Event("orders", 999, 1)),
                "event behind watermark should be rejected");
        check(aggregator.accept(new WindowedAggregator.Event("orders", 1_000, 5)),
                "event at watermark belongs to next window");

        WindowedAggregator.Checkpoint checkpoint = aggregator.checkpoint();
        WindowedAggregator restored = WindowedAggregator.restore(1_000, checkpoint);
        check(restored.openWindowCount() == 1, "checkpoint should preserve open windows");
        List<WindowedAggregator.WindowResult> replayed = restored.advanceWatermark(2_000);
        check(replayed.size() == 1 && replayed.get(0).sum() == 5, "restored window should emit correctly");
        check(restored.advanceWatermark(2_000).isEmpty(), "emitted window should not emit twice");

        boolean backwardRejected = false;
        try {
            restored.advanceWatermark(1_999);
        } catch (IllegalArgumentException expected) {
            backwardRejected = true;
        }
        check(backwardRejected, "watermark regression must fail");

        boolean invalidSizeRejected = false;
        try {
            new WindowedAggregator(0);
        } catch (IllegalArgumentException expected) {
            invalidSizeRejected = true;
        }
        check(invalidSizeRejected, "zero window size must fail");
        System.out.println("PASS: event time, tumbling windows, watermark closure, late events and checkpoint restore");
    }
}
