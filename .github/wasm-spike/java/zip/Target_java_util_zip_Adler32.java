package spike.zip;

import com.oracle.svm.core.annotate.Substitute;
import com.oracle.svm.core.annotate.TargetClass;
import java.nio.ByteBuffer;

/** java.util.zip.Adler32 in pure Java: the JDK's calls native zlib, which Web Image does not have. */
@Substitute
@TargetClass(java.util.zip.Adler32.class)
final class Target_java_util_zip_Adler32 implements java.util.zip.Checksum {
    private static final int MOD = 65521;
    private int a = 1;
    private int b;

    @Substitute
    Target_java_util_zip_Adler32() {
    }

    @Substitute
    public void update(int x) {
        a = (a + (x & 0xff)) % MOD;
        b = (b + a) % MOD;
    }

    @Substitute
    public void update(byte[] data, int off, int len) {
        if (off < 0 || len < 0 || off > data.length - len) {
            throw new ArrayIndexOutOfBoundsException();
        }
        for (int i = off; i < off + len; i++) {
            a = (a + (data[i] & 0xff)) % MOD;
            b = (b + a) % MOD;
        }
    }


    @Substitute
    public void update(ByteBuffer buffer) {
        byte[] copy = new byte[buffer.remaining()];
        buffer.get(copy);
        update(copy, 0, copy.length);
    }

    @Substitute
    public void reset() {
        a = 1;
        b = 0;
    }

    @Substitute
    public long getValue() {
        return ((long) b << 16) | a;
    }
}
