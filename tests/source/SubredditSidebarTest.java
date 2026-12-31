import java.lang.ref.WeakReference;
import java.util.*;

class SubredditSidebarTest {
    static class View { String rendered; }
    static class Log { static void w(String tag, String message) { throw new AssertionError(message); } }
    static class CurrentAccount {
        static String account = "first";
        static String name() { return account; }
    }
    static class SubredditInfoInterceptor {
        static int reads;
        static String reply = "links";
        static String sidebar(String subreddit) {
            reads++;
            return reply;
        }
    }
    static class Queue extends ArrayDeque<Runnable> {
        void execute(Runnable task) { add(task); }
        void post(Runnable task) { add(task); }
        void drain() { while (!isEmpty()) remove().run(); }
    }
    static final Queue LOADER = new Queue(), MAIN = new Queue();
// include ../../../mix/extension/syncforreddit/subreddit/SubredditSidebar.java|static final String MARKER|private static final Handler
    static class SubredditSidebar {
// include ../../../mix/extension/syncforreddit/subreddit/SubredditSidebar.java|private static final Map<View|/** Replaced
        static void render(View target, String html, String id, String markdown) {
            target.rendered = html + id + markdown;
        }
    }
    public static void main(String[] args) {
        View target = new View();
        SubredditSidebar.shown(target, "native", "demo", "id");
        assert LOADER.isEmpty();
        SubredditSidebar.shown(target, "first" + MARKER, "demo", "id");
        LOADER.drain();
        SubredditSidebar.shown(target, "native", "demo", "id");
        MAIN.drain();
        assert target.rendered == null : "old sidebar overwrote newer native description";
        SubredditSidebar.shown(target, MARKER, "demo", "id");
        CurrentAccount.account = "second";
        LOADER.drain();
        assert SubredditInfoInterceptor.reads == 1;
        SubredditSidebar.shown(target, MARKER, "demo", "id");
        LOADER.drain();
        CurrentAccount.account = "first";
        MAIN.drain();
        assert target.rendered == null;
        SubredditSidebar.shown(target, "intro" + MARKER, "demo", "id");
        LOADER.drain();
        MAIN.drain();
        assert target.rendered.equals("intro" + MARKER + "idlinks");
        SubredditInfoInterceptor.reply = "";
        SubredditSidebar.shown(target, MARKER, "demo", "id");
        LOADER.drain();
        assert MAIN.isEmpty();
        System.out.println("About sidebar binding, account and empty result checks passed");
    }
}
