import java.io.IOException;
import java.util.*;

class SubredditResponseTest {
    @interface NonNull {}
    record Request(String path, String after) {
        Request url() { return this; }
        String queryParameter(String key) { return after; }
    }
    static class Response {
        boolean isSuccessful() { return true; }
        Response body() { return this; }
        String string() { throw new AssertionError("response consumed while the page was pending"); }
    }
    interface Chain {
        default Chain call() { return this; }
        default boolean isCanceled() { return false; }
        Request request();
        Response proceed(Request request);
    }
    static class SyncUpSettings {
        static boolean enabled = true;
        static boolean flag(String key, boolean fallback) { return enabled; }
    }
    static class CurrentAccount { static String name() { return "user"; } }
    static class SubredditPage {
        static int started;
        List<String> highlights = List.of();
        static String subreddit(Request request, String resource) {
            return request.path.equals(resource) ? "demo" : null;
        }
        static void prepare(String subreddit) { if (subreddit != null) started++; }
        static SubredditPage ready(String subreddit) { return null; }
        static SubredditPage get(String subreddit) { throw new AssertionError("blocking page wait"); }
    }
    static class Weekly {
// include ../../../mix/extension/syncforreddit/subreddit/WeeklyStatsInterceptor.java|public Response intercept|
    }
    static class Hot {
// include ../../../mix/extension/syncforreddit/subreddit/HighlightsInterceptor.java|public Response intercept|String body =
        throw new AssertionError("consumed pending listing");
        }
    }
    static Chain chain(String path, String after) {
        return new Chain() {
            public Request request() { return new Request(path, after); }
            public Response proceed(Request r) { return original; }
        };
    }
    static final Response original = new Response();
    public static void main(String[] args) throws Exception {
        assert new Weekly().intercept(chain("about.json", null)) == original;
        assert SubredditPage.started == 1;
        assert new Hot().intercept(chain("about.json", null)) == original;
        assert new Hot().intercept(chain("hot.json", null)) == original;
        assert SubredditPage.started == 3;
        assert new Hot().intercept(chain("hot.json", "next")) == original;
        assert new Hot().intercept(chain("new.json", null)) == original;
        SyncUpSettings.enabled = false;
        assert new Hot().intercept(chain("hot.json", null)) == original;
        assert new Hot().intercept(chain("about.json", null)) == original;
        assert SubredditPage.started == 3;
        System.out.println("Pending stats and highlights preserve original responses");
    }
}
