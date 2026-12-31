import java.io.IOException;

class SubredditAboutTest {
    record Request(String agent) { String header(String name) { return agent; } }
    record Body(String string) {}
    record Response(boolean isSuccessful, Body body) {}
    interface Chain { Response proceed(Request request); }
    static class Responses {
        static Response replace(Response r, String text) { return new Response(true, new Body(text)); }
    }
    static class Log { static void w(String tag, String error, Exception e) { throw new AssertionError(e); } }
    static class JSONObject {
        String description;
        JSONObject(String source) { description = source; }
        JSONObject optJSONObject(String name) { return this; }
        String optString(String field) { return field.equals("description") ? description : summary; }
        void put(String name, String value) { description = value; }
        public String toString() { return description; }
    }
    static String summary = "  summary ";
    static String userAgent;
    static class SubredditSidebar { static final String MARKER = "\u2063"; }
    static String widgets(Chain chain, Request request, String subreddit) {
        throw new AssertionError("About response waited for website widgets");
    }
// include ../../../mix/extension/syncforreddit/subreddit/SubredditInfoInterceptor.java|private static Response load(|/**

    static String load(String description) throws IOException {
        return load(r -> new Response(true, new Body(description)), new Request("test"), "demo").body.string;
    }

    public static void main(String[] args) throws Exception {
        assert load("native").equals("native");
        assert load("").equals("summary\u2063");
        summary = "";
        assert load("  ").equals("\u2063");
        Response failed = new Response(false, null);
        assert load(r -> failed, new Request("test"), "demo") == failed;
        System.out.println("Subreddit About skips widgets on the feed request");
    }
}
