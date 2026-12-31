import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

class FeedQueueTest {
    record JSONArray(String... ids) {
        int length() { return ids.length; }
        String optString(int i) { return ids[i]; }
    }
    static String user = "one";
    static String account() { return user; }
// include ../../../mix/extension/syncforreddit/restore/LazyFeedRestore.java|private static final ThreadPoolExecutor worker|private static final Handler
// include ../../../mix/extension/syncforreddit/restore/LazyFeedRestore.java|private static synchronized void enqueue|private static void resolve
// include ../../../mix/extension/syncforreddit/restore/LazyFeedRestore.java|private static synchronized long activate|private static void refreshWhenIdle

    public static void main(String[] args) throws Exception {
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        List<String> seen = new ArrayList<>();
        JSONArray ids = new JSONArray("same");
        try {
            long first = activate("home", user, false);
            enqueue(first, ids, () -> {
                started.countDown();
                try { release.await(5, TimeUnit.SECONDS); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                if (current(first, "one")) seen.add("stale");
            });
            assert started.await(3, TimeUnit.SECONDS);
            for (int i = 0; i < 8; i++) enqueue(first, ids, () -> seen.add("old"));
            assert worker.getQueue().size() == 8;
            long second = activate("home", user, true);
            assert worker.getQueue().isEmpty() && !isRestoring("same");
            enqueue(second, ids, () -> seen.add("replaced"));
            long third = activate("other", user, false);
            assert worker.getQueue().isEmpty();
            enqueue(third, ids, () -> seen.add("wrong account"));
            user = "two";
            long active = activate("other", user, false);
            enqueue(third, ids, () -> seen.add("late"));
            assert worker.getQueue().isEmpty();
            enqueue(active, ids, () -> seen.add("first:" + pendingIds.get("same")));
            enqueue(activate("other", user, false), ids, () -> seen.add("next:" + pendingIds.get("same")));
            assert isRestoring("same") && worker.getQueue().size() == 2;
            release.countDown();
            worker.submit(() -> {}).get(3, TimeUnit.SECONDS);
            assert seen.equals(List.of("first:2", "next:1")) : seen;
            assert !isRestoring("same");
            System.out.println("Feed queue releases stale pages and preserves active FIFO counts");
        } finally {
            release.countDown();
            worker.shutdownNow();
        }
    }
}
