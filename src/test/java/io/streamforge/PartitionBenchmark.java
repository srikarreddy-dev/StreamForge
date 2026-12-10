package io.streamforge;
import java.util.Set;
public final class PartitionBenchmark {
    public static void main(String[] args) {
        var a=new PartitionedAggregator(1000,0,Set.of("a","b","c","d"));
        String[] partitions={"a","b","c","d"};
        long start=System.nanoTime();
        for(int i=0;i<100000;i++) if(!a.accept(partitions[i%4],new WindowedAggregator.Event("key"+(i%20),i,1))) throw new AssertionError("unexpected late event");
        long count=0;
        for(String partition:partitions) for(var row:a.advance(partition,100000)) count+=row.count();
        if(count!=100000)throw new AssertionError("lost events");
        System.out.printf(java.util.Locale.ROOT,"events=%d partitions=4 accounted=%d total_ms=%.3f%n",100000,count,(System.nanoTime()-start)/1e6);
    }
}
