import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

class ChatImageTest {
    static class View {
        interface OnAttachStateChangeListener {
            void onViewDetachedFromWindow(View view);
            void onViewAttachedToWindow(View view);
        }
    }
    static class ImageView extends View {
        OnAttachStateChangeListener listener;
        Drawable shown;
        void setImageDrawable(Drawable result) { shown = result; }
        void addOnAttachStateChangeListener(OnAttachStateChangeListener l) { listener = l; }
        void removeOnAttachStateChangeListener(OnAttachStateChangeListener l) {
            assert listener == l;
            listener = null;
        }
    }
    record Bitmap(int size) {}
    static class Drawable { boolean started; }
    static class BitmapDrawable extends Drawable {
        final Bitmap bitmap;
        BitmapDrawable(Object resources, Bitmap bitmap) { this.bitmap = bitmap; }
        Bitmap getBitmap() { return bitmap; }
    }
    static class Utils {
        static Utils getContext() { return new Utils(); }
        Object getResources() { return null; }
    }
    static class CurrentAccount {
        static volatile String user = "A";
        static String name() { return user; }
    }
    record Session(String account, String accessToken) {}
    static Session session = new Session("A", "fixture");
// include ../../../mix/extension/syncforreddit/chat/data/ChatRepository.java|static String mediaToken(String account)|public static void rooms(

    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    static final Queue<Runnable> ui = new ConcurrentLinkedQueue<>();
    static class Handler { void post(Runnable r) { ui.add(r); } }
    static final Handler MAIN = new Handler();
    static final Map<String, Bitmap> STILLS = new ConcurrentHashMap<>();
    static final Map<String, byte[]> CACHE = new ConcurrentHashMap<>();
    static final CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
    static final AtomicInteger reads = new AtomicInteger(), decodes = new AtomicInteger();
    static class ChatAvatars {
        static byte[] bytes(String url, String account) {
            reads.incrementAndGet();
            if (url.equals("shared")) {
                entered.countDown();
                try { assert release.await(4, TimeUnit.SECONDS); }
                catch (InterruptedException ex) { throw new AssertionError(ex); }
            }
            if (url.equals("fail")) return null;
            return new byte[]{(byte) (url.equals("animated") ? 1 : 0)};
        }
    }
    static Drawable decode(byte[] data, int size) {
        decodes.incrementAndGet();
        if (size == 13) throw new IllegalArgumentException();
        return data[0] == 1 ? new Drawable() : new BitmapDrawable(null, new Bitmap(size));
    }
    static void startAnimation(Drawable result) { result.started = true; }
// include ../../../mix/extension/syncforreddit/chat/data/ChatImages.java|private static final Map<ImageView, Binding>|private static void startAnimation

    static class ChatImages { static final int CACHE_KB = 1; }
    record ResponseBody(byte[] data, long contentLength) {
        InputStream byteStream() { return new ByteArrayInputStream(data); }
        byte[] bytes() { return data.clone(); }
    }
// include ../../../mix/extension/syncforreddit/chat/data/ChatAvatars.java|private static byte[] readBody|/** Reddit chat media

    static void settle() throws Exception {
        IO.submit(() -> {}).get(3, TimeUnit.SECONDS);
        while (!ui.isEmpty()) ui.remove().run();
        assert pending.isEmpty();
    }

    public static void main(String[] args) throws Exception {
        try {
            ImageView a = new ImageView(), b = new ImageView(), c = new ImageView();
            load(a, "shared", 48);
            assert entered.await(3, TimeUnit.SECONDS);
            load(b, "shared", 48);
            load(c, "shared", 96);
            ImageView detached = new ImageView();
            load(detached, "shared", 32);
            detached.listener.onViewDetachedFromWindow(detached);
            release.countDown();
            settle();
            assert reads.get() == 1 && decodes.get() == 2;
            assert a.shown != b.shown;
            assert ((BitmapDrawable) a.shown).bitmap == ((BitmapDrawable) b.shown).bitmap;
            assert ((BitmapDrawable) c.shown).bitmap.size == 96;
            assert detached.shown == null;
            detached.listener.onViewAttachedToWindow(detached);
            settle();
            assert detached.shown != null && detached.listener == null;
            load(a, "animated", 24);
            load(b, "animated", 24);
            settle();
            assert a.shown != b.shown && a.shown.started && b.shown.started;
            assert reads.get() == 2 && decodes.get() == 5;
            load(a, "animated", 24);
            IO.submit(() -> {}).get();
            load(a, "shared", 48);
            settle();
            assert a.shown instanceof BitmapDrawable;
            ImageView stale = new ImageView();
            load(stale, "animated", 24);
            IO.submit(() -> {}).get();
            assert mediaToken("A").equals("fixture") && mediaToken("B") == null;
            CurrentAccount.user = "B";
            assert mediaToken("A") == null && mediaToken("B") == null;
            settle();
            assert stale.shown == null;
            load(stale, "shared", 48);
            settle();
            assert stale.shown != null && reads.get() == 3;
            load(a, "fail", 8);
            settle();
            load(a, "fail", 8);
            settle();
            assert reads.get() == 5;
            load(a, "bad", 13);
            settle();
            assert a.listener == null && bindings.isEmpty();
            for (int n : new int[]{0, 1, 1024, 1025}) {
                byte[] data = new byte[n];
                new Random(5).nextBytes(data);
                for (long len : new long[]{n, -1})
                    assert Arrays.equals(data, readBody(new ResponseBody(data, len)));
            }
            for (long len : new long[]{1, 3}) {
                try {
                    readBody(new ResponseBody(new byte[2], len));
                    throw new AssertionError("bad length accepted");
                } catch (IOException expected) {}
            }
            System.out.println("Chat image sharing, lifecycle, account, retry and byte checks passed");
        } finally {
            release.countDown();
            IO.shutdownNow();
        }
    }
}
