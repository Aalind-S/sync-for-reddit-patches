import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

class ArchiveTest {
    static class ArchiveResponseCache {
        static final ArchiveResponseCache FILES = new ArchiveResponseCache();
        int maxEntryBytes() { return 65536; }
    }

    static class ResponseBody {
        final byte[] data;
        final long length;
        boolean fallback;
        ResponseBody(byte[] data, long length) {
            this.data = data;
            this.length = length;
        }
        long contentLength() { return length; }
        byte[] bytes() { fallback = true; return data.clone(); }
        InputStream byteStream() {
            return new ByteArrayInputStream(data) {
                public synchronized int read(byte[] b, int off, int len) {
                    return super.read(b, off, Math.min(len, 73));
                }
            };
        }
    }

// include ../../../mix/extension/reddit/WaybackArchive.java|private static byte[] replayBytes|private static void saveFile
// include ../../../mix/extension/reddit/ArchiveResponseCache.java|private static void writePayload|private File fileFor

    public static void main(String[] args) throws IOException {
        for (int size : new int[]{0, 1, 8193, 65536, 65537}) {
            byte[] data = new byte[size];
            for (int i = 0; i < size; i++) data[i] = (byte) i;
            for (long length : new long[]{size, -1}) {
                ResponseBody body = new ResponseBody(data, length);
                assert Arrays.equals(data, replayBytes(body));
                assert body.fallback == (length < 0 || size > 65536);
            }
            for (byte[] header : new byte[][]{null, "image/png\n".getBytes(StandardCharsets.UTF_8)}) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                writePayload(new DataOutputStream(out), header, data);
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(out.toByteArray()));
                assert in.readInt() == size + (header == null ? 0 : header.length);
                if (header != null) assert Arrays.equals(header, in.readNBytes(header.length));
                assert Arrays.equals(data, in.readAllBytes());
            }
        }
        for (long length : new long[]{1, 3}) {
            try {
                replayBytes(new ResponseBody(new byte[2], length));
                throw new AssertionError("mismatched length accepted");
            } catch (IOException expected) {}
        }
        System.out.println("Archive replay and cache framing passed");
    }
}
