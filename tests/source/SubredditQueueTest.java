import java.util.*;
import java.util.concurrent.*;
import java.lang.ref.WeakReference;

class SubredditQueueTest {
    static class CurrentAccount {
        static volatile String user = "one";
        static String name() { return user; }
    }
    static class SystemClock {
        static volatile long now;
        static long elapsedRealtime() { return now; }
    }
    static class ClientHooks { static boolean useWeeklyStatsInterceptor() { return true; } }
    static class TextView {
        String text = "members";
        String getText() { return text; }
    }
    static class Handler extends ConcurrentLinkedQueue<Runnable> {
        void post(Runnable task) { add(task); }
        void drain() { while (!isEmpty()) remove().run(); }
    }
    static class WeeklyStats {
        static Handler MAIN = new Handler();
// include ../../../mix/extension/syncforreddit/subreddit/WeeklyStats.java|private static final Map<TextView|/** Replaced
        static void draw(TextView view, int members, int online) {
            if (ready(view, members)) view.text = members + "/" + visitors(view) + "/" + contributions(view);
        }
    }
    static final CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
    static class SubredditPage {
        static int reads;
        final int visitors = 42, contributions = 0;
// include ../../../mix/extension/syncforreddit/subreddit/SubredditPage.java|private static final long TTL_MS|// Cards
// include ../../../mix/extension/syncforreddit/subreddit/SubredditPage.java|private static final long FAILURE_MS|final int visitors;
// include ../../../mix/extension/syncforreddit/subreddit/SubredditPage.java|static void prepare(|private static SubredditPage load(
// include ../../../mix/extension/syncforreddit/subreddit/SubredditPage.java|private static final class Load|
        static SubredditPage load(String account, String subreddit) {
            reads++;
            started.countDown();
            try { assert release.await(4, TimeUnit.SECONDS); }
            catch (InterruptedException e) { throw new AssertionError(e); }
            return subreddit.equals("failed") ? null : new SubredditPage();
        }
        static void settle() throws Exception {
            LOADER.submit(() -> {}).get(2, TimeUnit.SECONDS);
            WeeklyStats.MAIN.drain();
        }
    }
    static TextView waiting() {
        TextView target = new TextView();
        WeeklyStats.bind(target, "Demo");
        assert !WeeklyStats.ready(target, 33);
        WeeklyStats.drawn(target);
        return target;
    }
    public static void main(String[] args) throws Exception {
        try {
            SubredditPage.prepare("demo");
            assert started.await(2, TimeUnit.SECONDS);
            assert SubredditPage.ready("demo") == null;
            TextView active = waiting(), rebound = waiting(), profile = waiting();
            WeeklyStats.bind(rebound, null);
            profile.text = "profile";
            release.countDown();
            SubredditPage.settle();
            assert SubredditPage.reads == 1;
            assert active.text.equals("33/42/0");
            assert rebound.text.equals("members") && profile.text.equals("profile");
            CurrentAccount.user = "two";
            assert SubredditPage.ready("demo") == null && !WeeklyStats.ready(active, 33);
            SubredditPage.prepare("demo");
            SubredditPage.settle();
            assert SubredditPage.reads == 2 && SubredditPage.ready("DEMO") != null;
            SubredditPage.prepare("failed");
            SubredditPage.settle();
            SubredditPage.prepare("failed");
            SubredditPage.settle();
            assert SubredditPage.reads == 3 && SubredditPage.ready("failed") == null;
            SystemClock.now = 30001;
            SubredditPage.prepare("failed");
            SubredditPage.settle();
            assert SubredditPage.reads == 4;
            SystemClock.now = 600001;
            assert SubredditPage.ready("demo") == null;
            System.out.println("Weekly redraw, page sharing, isolation and TTL checks passed");
        } finally {
            release.countDown();
            SubredditPage.LOADER.shutdownNow();
        }
    }
}
