import java.util.*;
import java.util.concurrent.*;

class ToolbarAvatarTest {
    record Bitmap(int getAllocationByteCount) {
        boolean isRecycled() { return false; }
    }
    static class ImageView { Bitmap shown; }
    static void drawInto(ImageView target, Bitmap image) { target.shown = image; }
    static final BlockingQueue<Runnable> ui = new LinkedBlockingQueue<>();
    static class Main { void post(Runnable task) { ui.add(task); } }
    static final Main main = new Main();
    static final CountDownLatch started = new CountDownLatch(2);
    static final CountDownLatch release = new CountDownLatch(1);
    static final List<String> calls = Collections.synchronizedList(new ArrayList<>());
    static final Bitmap old = new Bitmap(1), fresh = new Bitmap(2);
    static Bitmap fetch(String address) {
        calls.add(address);
        started.countDown();
        try {
            if (address.equals("old")) {
                if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError();
                return old;
            }
            return address.equals("failed") ? null : fresh;
        } catch (InterruptedException ex) { throw new AssertionError(ex); }
    }
    static void complete() throws Exception {
        Runnable task = ui.poll(3, TimeUnit.SECONDS);
        assert task != null;
        task.run();
    }

// include mirrored/MirroredToolbar.java|static void fetchInto|private static Bitmap fetch(
// include mirrored/MirroredToolbar.java|private static final class FaceRequest|private static void drawInto

    public static void main(String[] args) throws Exception {
        ImageView first = new ImageView(), second = new ImageView(), third = new ImageView();
        try {
            fetchInto(first, "old");
            fetchInto(second, "old");
            fetchInto(first, "new");
            assert started.await(3, TimeUnit.SECONDS);
            fetchInto(third, "obsolete");
            fetchInto(third, "active");
            assert running == 2 && calls.size() == 2 && loading.size() == 3;
            complete();
            assert first.shown == fresh && second.shown == null;
            complete();
            assert third.shown == fresh && !calls.contains("obsolete");
            release.countDown();
            complete();
            assert first.shown == fresh && second.shown == old;
            assert Collections.frequency(calls, "old") == 1;
            fetchInto(third, "old");
            assert third.shown == old && calls.size() == 3;
            fetchInto(first, "failed");
            complete();
            fetchInto(first, "failed");
            complete();
            assert Collections.frequency(calls, "failed") == 2;
            assert bindings.isEmpty() && loading.isEmpty() && running == 0;
            kept.clear();
            keep("a", new Bitmap(2 << 20));
            keep("b", new Bitmap(2 << 20));
            kept.get("a");
            keep("c", fresh);
            assert kept.containsKey("a") && !kept.containsKey("b");
            Bitmap huge = new Bitmap(5 << 20);
            keep("huge", huge);
            assert kept.isEmpty() && second.shown == old;
            for (int i = 0; i < 17; i++) keep("key" + i, fresh);
            assert kept.size() == 16 && !kept.containsKey("key0");
            System.out.println("Toolbar deduplication, rebind, queue pruning, retry and LRU passed");
        } finally {
            release.countDown();
            faces.shutdownNow();
        }
    }
}
