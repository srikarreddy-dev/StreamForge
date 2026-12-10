package io.streamforge;
import java.util.Set;
public final class PartitionedAggregatorTest {
    private static void check(boolean ok) {if(!ok)throw new AssertionError("partition invariant");}
    public static void main(String[] args) {
        var a=new PartitionedAggregator(100,0,Set.of("p0","p1"));
        check(a.accept("p0",new WindowedAggregator.Event("x",10,3)));
        check(a.accept("p1",new WindowedAggregator.Event("x",20,7)));
        check(a.advance("p0",100).isEmpty());
        check(a.advance("p1",50).isEmpty());
        var summary=PartitionDiagnostics.summarize(a.snapshot());
        check(summary.active()==2&&summary.minimum().orElseThrow()==50);
        check(summary.skewMillis().equals(java.math.BigInteger.valueOf(50)));
        var initial=PartitionDiagnostics.summarize(new PartitionedAggregator(100,0,Set.of("x")).snapshot());
        check(initial.uninitialized()==1&&initial.minimum().isEmpty());
        check(PartitionDiagnostics.gate(a.snapshot(),java.math.BigInteger.valueOf(50),0).passed());
        check(PartitionDiagnostics.gate(a.snapshot(),java.math.BigInteger.valueOf(49),0)
                .findings().equals(java.util.List.of("skew_limit")));
        var emptyGate=PartitionDiagnostics.gate(new PartitionedAggregator(100,0,Set.of("x")).snapshot(),
                java.math.BigInteger.ZERO,1);
        check(!emptyGate.passed()&&emptyGate.findings().contains("no_initialized_watermarks"));
        var profile=new PartitionDiagnostics.Profile(1,"ops",2,java.math.BigInteger.valueOf(49),0);
        var review=PartitionDiagnostics.review(a.snapshot(),profile);
        check(review.profile().equals(profile)&&!review.gate().passed());
        check(review.gate().findings().equals(java.util.List.of("skew_limit")));
        var evidence=PartitionDiagnostics.evidence(a.snapshot(),profile);
        check(evidence.equals(PartitionDiagnostics.evidence(a.snapshot(),profile)));
        check(!evidence.sha256().equals(PartitionDiagnostics.evidence(a.snapshot(),
                new PartitionDiagnostics.Profile(1,"ops",3,java.math.BigInteger.valueOf(49),0)).sha256()));
        try { new PartitionDiagnostics.Profile(2,"ops",1,java.math.BigInteger.ZERO,0);
            throw new AssertionError("invalid schema"); }
        catch (IllegalArgumentException expected) { /* expected */ }
        var saved=a.snapshot();
        var restored=PartitionedAggregator.restore(saved);
        check(restored.snapshot().equals(saved));
        var rows=restored.idle("p1");
        check(rows.size()==1&&rows.get(0).sum()==10);
        check(!restored.accept("p0",new WindowedAggregator.Event("x",20,1)));
        try{restored.activate("p1",99);throw new AssertionError("regression");}catch(IllegalArgumentException expected){/* expected */}
        restored.activate("p1",100);
        check(restored.stats().active()==2&&restored.stats().late()==1);
        check(restored.idle("p0").isEmpty());
        check(restored.idle("p1").isEmpty());
        check(restored.stats().watermark()==100);
        check(!PartitionDiagnostics.gate(restored.snapshot(),java.math.BigInteger.ZERO,0).passed());
        System.out.println("PASS: partition minimum, idleness, restore and late events");
    }
}
