package airhacks.zdb.recovery.control;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import airhacks.zdb.schema.control.Rejection.Reason;

/// The file that holds, one after the other, what happened to a database: its confirmed changes, its starts and its stops.
/// Every entry carries its length and a checksum, so a start tells a write that a crash cut short from damage.
/// The file is opened for each entry, so a failure of host storage shows at the entry it hits.
public class JournalFile {

    public static final String NAME = "zdb.log";
    public static final int VERSION = 1;
    public static final byte CHANGE = 'C';
    public static final byte START = 'S';
    public static final byte STOP = 'E';
    static final byte[] MARK = { 'z', 'd', 'b', '\n' };
    static final int HEADER_LENGTH = MARK.length + Integer.BYTES;
    static final int PREFIX_LENGTH = 2 * Integer.BYTES;
    static final String UNFINISHED = ".unfinished";

    public record Entry(byte kind, byte[] payload) {

        static Entry of(byte kind) {
            return new Entry(kind, new byte[0]);
        }
    }

    /// The entries of a file and the length up to which the file is intact.
    record Content(List<Entry> entries, long intactLength, long length) {

        static Content none() {
            return new Content(List.of(), 0, 0);
        }

        boolean endsCutShort() {
            return this.intactLength < this.length;
        }
    }

    Path file;
    /// The length up to which this object wrote whole entries. What lies behind it is a part of an entry that failed.
    long intactLength;

    JournalFile(Path file) {
        this.file = file;
    }

    static JournalFile in(Path place) {
        return new JournalFile(place.resolve(NAME));
    }

    boolean exists() {
        return Files.exists(this.file);
    }

    /// Reads every entry. Rejects a file of a newer version and a damaged file; what a crash cut short at the end is not an entry.
    Content read() throws IOException {
        var bytes = Files.readAllBytes(this.file);
        var buffer = ByteBuffer.wrap(bytes);
        if (bytes.length < HEADER_LENGTH) {
            return new Content(List.of(), 0, bytes.length);
        }
        requireHeader(buffer);
        var entries = new ArrayList<Entry>();
        while (buffer.remaining() >= PREFIX_LENGTH) {
            var start = buffer.position();
            var length = buffer.getInt();
            if (buffer.getInt() != (int) checksum(lengthBytes(length))) {
                throw damaged("the length of the entry at byte %d fails its checksum".formatted(start));
            }
            if (buffer.remaining() < 1 + length + Long.BYTES) {
                return new Content(entries, start, bytes.length);
            }
            var kind = buffer.get();
            var payload = new byte[length];
            buffer.get(payload);
            if (buffer.getLong() != checksum(kind, payload)) {
                if (buffer.hasRemaining()) {
                    throw damaged("the entry at byte %d fails its checksum".formatted(start));
                }
                return new Content(entries, start, bytes.length);
            }
            entries.add(new Entry(kind, payload));
        }
        return new Content(entries, buffer.position(), bytes.length);
    }

    void requireHeader(ByteBuffer buffer) {
        var mark = new byte[MARK.length];
        buffer.get(mark);
        if (!Arrays.equals(mark, MARK)) {
            throw damaged("the file does not start as a database does");
        }
        var version = buffer.getInt();
        if (version > VERSION) {
            throw Reason.UNSUPPORTED_VERSION.of(version, VERSION);
        }
    }

    RuntimeException damaged(String cause) {
        return Reason.DAMAGED_DATA.of(this.file, cause);
    }

    /// Adds one entry and returns the bytes written, only after host storage holds them. A failure leaves no part of the entry.
    /// When storage does not even let the part be cut, no entry follows until it does: behind a part no entry can be read.
    long append(Entry entry) throws IOException {
        if (Files.size(this.file) > this.intactLength) {
            cutToIntactLength();
        }
        var bytes = framed(entry);
        try (var channel = FileChannel.open(this.file, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
            store(channel, bytes);
        } catch (IOException failure) {
            try {
                cutToIntactLength();
            } catch (IOException notCut) {
                failure.addSuppressed(notCut);
            }
            throw failure;
        }
        this.intactLength += bytes.length;
        return bytes.length;
    }

    /// A single write may take only a part of the bytes, as on storage that is nearly full.
    static void store(FileChannel channel, byte[] bytes) throws IOException {
        var remaining = ByteBuffer.wrap(bytes);
        while (remaining.hasRemaining()) {
            channel.write(remaining);
        }
        channel.force(true);
    }

    /// An interrupt closes the channel of the entry and would close this one too, so it waits until the file is cut.
    void cutToIntactLength() throws IOException {
        var interrupted = Thread.interrupted();
        try (var channel = FileChannel.open(this.file, StandardOpenOption.WRITE)) {
            channel.truncate(this.intactLength);
            channel.force(true);
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /// Replaces the file by one that holds exactly these entries. A crash or a failure leaves the earlier file or the new one, never a mix.
    void write(List<Entry> entries) throws IOException {
        var unfinished = this.file.resolveSibling(NAME + UNFINISHED);
        var bytes = new ByteArrayOutputStream();
        bytes.write(MARK);
        bytes.write(ByteBuffer.allocate(Integer.BYTES).putInt(VERSION).array());
        for (var entry : entries) {
            bytes.write(framed(entry));
        }
        try (var channel = FileChannel.open(unfinished, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            store(channel, bytes.toByteArray());
        } catch (IOException failure) {
            Files.deleteIfExists(unfinished);
            throw failure;
        }
        Files.move(unfinished, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        this.intactLength = bytes.size();
    }

    static byte[] framed(Entry entry) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            var length = entry.payload().length;
            out.writeInt(length);
            out.writeInt((int) checksum(lengthBytes(length)));
            out.writeByte(entry.kind());
            out.write(entry.payload());
            out.writeLong(checksum(entry.kind(), entry.payload()));
        }
        return bytes.toByteArray();
    }

    static byte[] lengthBytes(int length) {
        return ByteBuffer.allocate(Integer.BYTES).putInt(length).array();
    }

    static long checksum(byte[] bytes) {
        var checksum = new CRC32();
        checksum.update(bytes);
        return checksum.getValue();
    }

    static long checksum(byte kind, byte[] payload) {
        var checksum = new CRC32();
        checksum.update(kind);
        checksum.update(payload);
        return checksum.getValue();
    }
}
