package spike.zip;

import com.oracle.svm.core.annotate.Substitute;
import com.oracle.svm.core.annotate.TargetClass;
import java.nio.ByteBuffer;

/** java.util.zip.CRC32 in pure Java: the JDK's calls native zlib, which Web Image does not have. */
@Substitute
@TargetClass(java.util.zip.CRC32.class)
final class Target_java_util_zip_CRC32 implements java.util.zip.Checksum {
    private static final int[] TABLE = new int[256];

    static {
        for (int n = 0; n < 256; n++) {
            int c = n;
            for (int k = 0; k < 8; k++) {
                c = (c & 1) != 0 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1;
            }
            TABLE[n] = c;
        }
    }

    private int crc;

    @Substitute
    Target_java_util_zip_CRC32() {
    }

    @Substitute
    public void update(int b) {
        crc = ~crc;
        crc = TABLE[(crc ^ b) & 0xff] ^ (crc >>> 8);
        crc = ~crc;
    }

    @Substitute
    public void update(byte[] b, int off, int len) {
        if (off < 0 || len < 0 || off > b.length - len) {
            throw new ArrayIndexOutOfBoundsException();
        }
        int c = ~crc;
        for (int i = off; i < off + len; i++) {
            c = TABLE[(c ^ b[i]) & 0xff] ^ (c >>> 8);
        }
        crc = ~c;
    }


    @Substitute
    public void update(ByteBuffer buffer) {
        byte[] copy = new byte[buffer.remaining()];
        buffer.get(copy);
        update(copy, 0, copy.length);
    }

    @Substitute
    public void reset() {
        crc = 0;
    }

    @Substitute
    public long getValue() {
        return crc & 0xffffffffL;
    }
}
