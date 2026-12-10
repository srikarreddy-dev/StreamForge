package io.streamforge;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Set;

/** Local, caller-driven partition watermark coordinator. */
public final class PartitionedAggregator {
    public record Partition(long watermark, boolean active) {}
    public record Snapshot(long size, WindowedAggregator.Checkpoint aggregate, Map<String,Partition> partitions) {
        public Snapshot { partitions=Map.copyOf(partitions); }
    }
    public record Stats(long accepted, long late, int partitions, int active, long watermark) {}
    private final long size;
    private final WindowedAggregator engine;
    private final Map<String,Partition> partitions=new TreeMap<>();
    private long accepted,late;

    public PartitionedAggregator(long size,long lateness,Set<String> names) {
        if (names.isEmpty() || names.size()>1024 || names.stream().anyMatch(String::isBlank))
            throw new IllegalArgumentException("invalid partitions");
        this.size=size;
        this.engine=new WindowedAggregator(size,lateness);
        for (String name:names) partitions.put(name,new Partition(Long.MIN_VALUE,true));
    }

    private Partition require(String name) {
        Partition p=partitions.get(name);
        if (p==null) throw new IllegalArgumentException("unknown partition");
        return p;
    }

    public synchronized boolean accept(String name,WindowedAggregator.Event event) {
        if (!require(name).active()) throw new IllegalStateException("inactive partition");
        boolean ok=engine.accept(event);
        if(ok) accepted++; else late++;
        return ok;
    }

    public synchronized List<WindowedAggregator.WindowResult> advance(String name,long watermark) {
        Partition p=require(name);
        if (!p.active()||watermark<p.watermark()) throw new IllegalArgumentException("inactive partition or watermark regression");
        partitions.put(name,new Partition(watermark,true));
        return advanceGlobal();
    }

    public synchronized List<WindowedAggregator.WindowResult> idle(String name) {
        Partition p=require(name);
        partitions.put(name,new Partition(p.watermark(),false));
        return advanceGlobal();
    }

    public synchronized void activate(String name,long watermark) {
        Partition p=require(name);
        if (p.active()||watermark<Math.max(p.watermark(),engine.watermarkMillis()))
            throw new IllegalArgumentException("activation must not regress watermark");
        // If every partition was idle, activating one does not implicitly emit results.
        // Caller explicitly advances to flush after activation.
        partitions.put(name,new Partition(watermark,true));
    }

    private List<WindowedAggregator.WindowResult> advanceGlobal() {
        var minimum=partitions.values().stream().filter(Partition::active)
            .mapToLong(Partition::watermark).min();
        return minimum.isPresent()?engine.advanceWatermark(minimum.getAsLong()):List.of();
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(size,engine.checkpoint(),partitions);
    }

    private PartitionedAggregator(Snapshot snapshot) {
        size=snapshot.size();
        engine=WindowedAggregator.restore(size,snapshot.aggregate());
        if (snapshot.partitions().isEmpty()||snapshot.partitions().size()>1024)
            throw new IllegalArgumentException("invalid partition snapshot");
        for(var entry:snapshot.partitions().entrySet()){
            if(entry.getKey().isBlank()||(entry.getValue().active()&&entry.getValue().watermark()<engine.watermarkMillis()))
                throw new IllegalArgumentException("invalid partition state");
            partitions.put(entry.getKey(),entry.getValue());
        }
    }

    public static PartitionedAggregator restore(Snapshot snapshot) {
        return new PartitionedAggregator(snapshot);
    }

    public synchronized Stats stats() {
        return new Stats(accepted,late,partitions.size(),(int)partitions.values().stream().filter(Partition::active).count(),engine.watermarkMillis());
    }
}
