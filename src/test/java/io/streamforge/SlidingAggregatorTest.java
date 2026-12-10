package io.streamforge;
public final class SlidingAggregatorTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError("sliding invariant"); }
    public static void main(String[] args) {
        var a = new SlidingAggregator(10, 5, 2, 20);
        check(a.accept(new WindowedAggregator.Event("x", 7, 3)) == 2);
        check(a.accept(new WindowedAggregator.Event("x", 9, 4)) == 2);
        check(a.advanceWatermark(11).isEmpty());
        var first = a.advanceWatermark(12);
        check(first.size() == 1 && first.get(0).startMillis() == 0 && first.get(0).sum() == 7);
        check(a.accept(new WindowedAggregator.Event("x", 8, 2)) == 1);
        var second = a.advanceWatermark(17);
        check(second.size() == 1 && second.get(0).sum() == 9);
        check(a.accept(new WindowedAggregator.Event("x", 8, 2)) == 0);
        var bounded = new SlidingAggregator(10, 5, 0, 1);
        try { bounded.accept(new WindowedAggregator.Event("x", 7, 1)); throw new AssertionError("capacity"); }
        catch (IllegalStateException expected) { check(bounded.openWindowCount() == 0); }
        var negative = new SlidingAggregator(10, 5, 0, 4);
        check(negative.accept(new WindowedAggregator.Event("n", -1, 1)) == 2);
        check(negative.advanceWatermark(5).size() == 2);
        System.out.println("PASS: sliding windows, lateness, negative timestamps, atomic capacity rejection");
    }
}
