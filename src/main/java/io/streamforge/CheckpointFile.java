package io.streamforge;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.zip.CRC32;

/** Bounded local checkpoint with CRC32 and atomic replacement. */
public final class CheckpointFile {
    private CheckpointFile() {}
    private static final int MAGIC = 0x53463033;
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final int MAX_WINDOWS = 100_000;

    public static void save(Path target, long size, WindowedAggregator.Checkpoint checkpoint) throws IOException {
        WindowedAggregator.restore(size, checkpoint);
        if (checkpoint.aggregates().size() > MAX_WINDOWS) throw new IOException("too many windows");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            out.writeInt(MAGIC);
            out.writeLong(size);
            out.writeLong(checkpoint.watermarkMillis());
            out.writeLong(checkpoint.allowedLatenessMillis());
            out.writeInt(checkpoint.aggregates().size());
            for (var row : checkpoint.aggregates()) {
                out.writeUTF(row.key());
                out.writeLong(row.startMillis());
                out.writeLong(row.count());
                out.writeLong(row.sum());
                if (buffer.size() > MAX_BYTES - 8) throw new IOException("checkpoint too large");
            }
        }
        byte[] bytes = buffer.toByteArray();
        CRC32 crc = new CRC32();
        crc.update(bytes);
        Path path = target.toAbsolutePath();
        Path temp = Files.createTempFile(path.getParent(), "streamforge-", ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temp))) {
                out.write(bytes);
                out.writeLong(crc.getValue());
            }
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static WindowedAggregator load(Path source) throws IOException {
        byte[] bytes;
        try (InputStream in = Files.newInputStream(source)) {
            bytes = in.readNBytes(MAX_BYTES + 1);
        }
        if (bytes.length < 40 || bytes.length > MAX_BYTES) throw new IOException("invalid checkpoint size");
        int length = bytes.length - 8;
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, length);
        try (DataInputStream trailer = new DataInputStream(new ByteArrayInputStream(bytes, length, 8));
             DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes, 0, length))) {
            if (trailer.readLong() != crc.getValue() || in.readInt() != MAGIC) throw new IOException("invalid checkpoint CRC or magic");
            long size = in.readLong(), watermark = in.readLong(), lateness = in.readLong();
            int count = in.readInt();
            if (count < 0 || count > MAX_WINDOWS) throw new IOException("invalid window count");
            var rows = new ArrayList<WindowedAggregator.AggregateSnapshot>();
            for (int i = 0; i < count; i++) rows.add(new WindowedAggregator.AggregateSnapshot(
                in.readUTF(), in.readLong(), in.readLong(), in.readLong()));
            if (in.read() != -1) throw new IOException("trailing checkpoint bytes");
            try {
                return WindowedAggregator.restore(size, new WindowedAggregator.Checkpoint(watermark, lateness, rows));
            } catch (IllegalArgumentException | ArithmeticException e) {
                throw new IOException("invalid checkpoint state", e);
            }
        }
    }
}
