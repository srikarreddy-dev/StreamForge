package io.streamforge;
import java.io.IOException;
import java.nio.file.Files;

public final class CheckpointFileTest {
    public static void main(String[] args) throws IOException {
        var path = Files.createTempFile("streamforge-test-", ".bin");
        try {
            var a = new WindowedAggregator(1000, 200);
            a.accept(new WindowedAggregator.Event("orders", 100, 7));
            a.advanceWatermark(1050);
            CheckpointFile.save(path, 1000, a.checkpoint());
            var restored = CheckpointFile.load(path);
            if (!restored.checkpoint().equals(a.checkpoint())) throw new AssertionError("round trip");
            if (restored.advanceWatermark(1200).get(0).sum() != 7) throw new AssertionError("emission");
            byte[] bytes = Files.readAllBytes(path);
            bytes[10] ^= 1;
            Files.write(path, bytes);
            try { CheckpointFile.load(path); throw new AssertionError("corrupt accepted"); }
            catch (IOException expected) { /* expected */ }
            System.out.println("PASS: disk checkpoint and CRC rejection");
        } finally { Files.deleteIfExists(path); }
    }
}
