import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;

class MediaTest {
    interface Spanned extends CharSequence { int getSpanStart(Object span); }
    static class Renderer {
        CharSequence current;
        CharSequence text(Object owner) { return current; }
    }
    static Renderer renderer = new Renderer();
// include InlineMediaFallback.java|public static boolean current|public static Drawable failed
// include ui/video/GifDuration.java|static int duration|
    public static void main(String[] args) {
        Object span = new Object();
        Object owner = new Object();
        WeakReference<Object> ref = new WeakReference<>(owner);
        renderer.current = new Spanned() {
            public int getSpanStart(Object candidate) { return candidate == span ? 0 : -1; }
            public int length() { return 1; }
            public char charAt(int i) { return 'x'; }
            public CharSequence subSequence(int i, int j) { return "x"; }
        };
        assert current(span, ref);
        renderer.current = "recycled";
        assert !current(span, ref);
        ref.clear();
        assert !current(span, ref);
        for (String bad : new String[]{"", "GIF89a", "not an MP4", "<html>removed</html>"}) {
            byte[] data = bad.getBytes(StandardCharsets.UTF_8);
            assert duration(data, data.length) == 0;
        }
        System.out.println("Recycled inline spans and malformed native preview prefixes passed");
    }
}
