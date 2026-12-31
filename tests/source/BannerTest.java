import java.io.ByteArrayOutputStream;
import java.util.*;

class BannerTest {
    record Bitmap(int getAllocationByteCount) {}
    static class BitmapFactory {
        static Bitmap decodeByteArray(byte[] data, int offset, int length) {
            assert offset == 0 && length == 3 && data.length > length;
            assert data[0] == 7 && data[1] == 0 && data[2] == -1;
            return new Bitmap(length);
        }
    }
// include ui/banner/SubredditBanners.java|private static final long DRAWN_BYTES|/** Borrowed

    public static void main(String[] args) {
        PictureBytes input = new PictureBytes();
        input.writeBytes(new byte[] {7, 0, -1});
        assert input.decode().getAllocationByteCount() == 3;
        for (int i = 0; i < 9; i++) remember("r" + i, new Bitmap(1));
        assert drawn.size() == 8 && !drawn.containsKey("r0");
        drawn.clear();
        Bitmap visible = new Bitmap(4 << 20);
        remember("a", visible);
        remember("b", new Bitmap(4 << 20));
        assert drawn.get("a") == visible;
        remember("c", new Bitmap(1));
        assert drawn.size() == 2 && !drawn.containsKey("b");
        remember("c", new Bitmap(5 << 20));
        assert drawn.size() == 1 && drawn.containsKey("c");
        Bitmap huge = new Bitmap(10 << 20);
        remember("large", huge);
        assert drawn.size() == 1 && drawn.get("large") == huge;
        remember("small", visible);
        assert drawn.size() == 1 && drawn.get("small") == visible;
        System.out.println("Banner cache and decode range passed");
    }
}
