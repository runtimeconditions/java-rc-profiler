package spike.zip;

import com.jcraft.jzlib.JZlib;
import com.jcraft.jzlib.ZStream;
import com.oracle.svm.core.annotate.Substitute;
import com.oracle.svm.core.annotate.TargetClass;
import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;

/**
 * java.util.zip.Inflater, reimplemented on JZlib, a pure-Java port of zlib: Web Image has no native zlib. Only the
 * WebAssembly build uses it; the bytes inflated are the same, since both are the same algorithm on the same input.
 */
@Substitute
@TargetClass(java.util.zip.Inflater.class)
@SuppressWarnings("deprecation") // ZStream is JZlib's low-level API, the one that mirrors zlib's z_stream.
final class Target_java_util_zip_Inflater {
    private final boolean nowrap;
    private ZStream z;
    private boolean finished;
    private boolean needDict;
    private boolean ended;

    @Substitute
    Target_java_util_zip_Inflater(boolean nowrap) {
        this.nowrap = nowrap;
        start();
    }

    @Substitute
    Target_java_util_zip_Inflater() {
        this(false);
    }

    private void start() {
        z = new ZStream();
        z.inflateInit(nowrap);
        z.next_in = new byte[0];
        finished = false;
        needDict = false;
    }

    private void open() {
        if (ended) {
            throw new NullPointerException("Inflater has been closed");
        }
    }

    @Substitute
    public void setInput(byte[] input, int off, int len) {
        if (off < 0 || len < 0 || off > input.length - len) {
            throw new ArrayIndexOutOfBoundsException();
        }
        open();
        z.next_in = input;
        z.next_in_index = off;
        z.avail_in = len;
    }

    @Substitute
    public void setInput(byte[] input) {
        setInput(input, 0, input.length);
    }

    @Substitute
    public void setInput(ByteBuffer input) {
        byte[] copy = new byte[input.remaining()];
        input.get(copy);
        setInput(copy, 0, copy.length);
    }

    @Substitute
    public void setDictionary(byte[] dictionary, int off, int len) {
        open();
        byte[] copy = java.util.Arrays.copyOfRange(dictionary, off, off + len);
        if (z.inflateSetDictionary(copy, len) != JZlib.Z_OK) {
            throw new IllegalArgumentException(z.msg);
        }
        needDict = false;
    }

    @Substitute
    public void setDictionary(byte[] dictionary) {
        setDictionary(dictionary, 0, dictionary.length);
    }

    @Substitute
    public void setDictionary(ByteBuffer dictionary) {
        byte[] copy = new byte[dictionary.remaining()];
        dictionary.get(copy);
        setDictionary(copy, 0, copy.length);
    }

    @Substitute
    public int getRemaining() {
        open();
        return z.avail_in;
    }

    @Substitute
    public boolean needsInput() {
        open();
        return z.avail_in <= 0;
    }

    @Substitute
    public boolean needsDictionary() {
        open();
        return needDict;
    }

    @Substitute
    public boolean finished() {
        return finished;
    }

    @Substitute
    public int inflate(byte[] output, int off, int len) throws DataFormatException {
        if (off < 0 || len < 0 || off > output.length - len) {
            throw new ArrayIndexOutOfBoundsException();
        }
        open();
        if (len == 0 || finished || needDict) {
            return 0;
        }
        z.next_out = output;
        z.next_out_index = off;
        z.avail_out = len;
        long before = z.total_out;
        int status = z.inflate(JZlib.Z_PARTIAL_FLUSH);
        switch (status) {
            case JZlib.Z_STREAM_END -> finished = true;
            case JZlib.Z_NEED_DICT -> needDict = true;
            case JZlib.Z_OK, JZlib.Z_BUF_ERROR -> { }
            default -> throw new DataFormatException(z.msg);
        }
        return (int) (z.total_out - before);
    }

    @Substitute
    public int inflate(byte[] output) throws DataFormatException {
        return inflate(output, 0, output.length);
    }

    @Substitute
    public int inflate(ByteBuffer output) throws DataFormatException {
        byte[] buffer = new byte[output.remaining()];
        int n = inflate(buffer, 0, buffer.length);
        output.put(buffer, 0, n);
        return n;
    }

    @Substitute
    public int getAdler() {
        open();
        return (int) z.getAdler();
    }

    @Substitute
    public int getTotalIn() {
        return (int) getBytesRead();
    }

    @Substitute
    public long getBytesRead() {
        open();
        return z.total_in;
    }

    @Substitute
    public int getTotalOut() {
        return (int) getBytesWritten();
    }

    @Substitute
    public long getBytesWritten() {
        open();
        return z.total_out;
    }

    @Substitute
    public void reset() {
        open();
        z.inflateEnd();
        start();
    }

    @Substitute
    public void end() {
        if (!ended) {
            z.inflateEnd();
            z = null;
            ended = true;
        }
    }

    @Substitute
    public void close() {
        end();
    }

    @Substitute
    boolean hasPendingOutput() {
        return false;
    }
}
