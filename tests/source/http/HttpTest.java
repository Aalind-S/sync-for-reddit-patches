import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.regex.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import okhttp3.Interceptor.Chain;
import org.json.*;

class HttpTest {
    @interface NonNull {}
    static class Logger {
        static void printInfo(java.util.function.Supplier<String> s, Throwable... ignored) {}
        static void printException(java.util.function.Supplier<String> s, Throwable t) {}
    }
    static class RedgifsTokenManager {
        static int calls;
        static class RedgifsToken { String getAccessToken() { return "fixture"; } }
        static RedgifsToken refreshToken(String ua, boolean force) {
            calls++;
            assert "fixture-agent".equals(ua);
            return new RedgifsToken();
        }
        static String getEmulatedOAuthResponseBody(RedgifsToken t) { return "{}"; }
    }
    static class Api implements Interceptor {
        String getDefaultUserAgent() { return "fixture-agent"; }
        public Response intercept(Chain c) throws IOException { return doIntercept(c); }
// include BaseFixRedgifsApiPatch|public Response doIntercept|
    }

    static Response reply(Request request, int code, String body, String type) {
        return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .header("Content-Type", type).body(ResponseBody.create(body, MediaType.get(type))).build();
    }

    // The final application interceptor answers every request locally before network dispatch.
    static class InboxRequests {
        static boolean isListing(Request request) {
            return "oauth.reddit.com".equals(request.url().host())
                    && "GET".equals(request.method())
                    && "/message/inbox".equals(request.url().encodedPath());
        }
    }

    static class InlineCommentMediaPatch {
        static boolean on;
        static boolean inlineEverything() { return on; }
        static void awaitMeasures(long timeout) {}
    }

    static class InboxMedia implements Interceptor {
        public Response intercept(Chain chain) throws IOException { return doIntercept(chain); }
        boolean isPatchIncluded() { return true; }
        static boolean worthReading(HttpUrl url) { return false; }
        static int read(String body) { return 0; }
// include CommentMediaSizes|private static final String THE_SIZES|    @Override
// include CommentMediaSizes|    protected Response doIntercept|    /** @return Whether this is something comments
    }

    static JSONObject inboxItem(String kind, boolean reply, String context, String body) {
        return new JSONObject().put("kind", kind).put("data",
                new JSONObject().put("was_comment", reply).put("context", context).put("body", body));
    }

    static void inboxImages(boolean enabled) throws IOException {
        InlineCommentMediaPatch.on = enabled;
        String marker = "Before ![img](abc123def4567) after";
        String context = "/r/pics/comments/post123/some_title/reply45/?context=3";
        JSONArray children = new JSONArray()
                .put(inboxItem("t1", false, context, marker))
                .put(inboxItem("t4", true, context, marker))
                .put(inboxItem("t4", false, context, marker))
                .put(inboxItem("t1", false, "https://example.com/comments/post123/_/reply45/", marker))
                .put(inboxItem("t1", false, "/comments/post123/_/reply45/", "![ordinary](https://i.redd.it/a.png)"));
        String body = new JSONObject().put("data",
                new JSONObject().put("children", children).put("after", "next")).toString();
        int[] calls = {0};
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(new InboxMedia())
                .addInterceptor(chain -> {
                    assert ++calls[0] == 1 : "rewriting the listing needs no other request";
                    return reply(chain.request(), 200, body, "application/json").newBuilder()
                            .header("Content-Length", String.valueOf(body.length())).build();
                }).build();
        Request request = new Request.Builder().url("https://oauth.reddit.com/message/inbox").build();
        try (Response response = client.newCall(request).execute()) {
            JSONObject data = new JSONObject(response.body().string()).getJSONObject("data");
            JSONArray items = data.getJSONArray("children");
            String expected = enabled
                    ? "Before [Image](https://www.reddit.com/comments/post123/_/reply45/) after"
                    : marker;
            for (int i = 0; i < 2; i++) {
                assert expected.equals(items.getJSONObject(i).getJSONObject("data").getString("body"))
                        : "an Inbox reply should get a link only when inline media is enabled";
            }
            for (int i = 2; i < children.length(); i++) {
                assert items.getJSONObject(i).similar(children.getJSONObject(i));
            }
            assert "next".equals(data.getString("after"));
            assert (response.header("Content-Length") == null) == enabled;
        }
        assert calls[0] == 1;
    }

    static void auth(int... codes) throws IOException {
        RedgifsTokenManager.calls = 0;
        int[] n = {0};
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(new Api()).addInterceptor(chain -> {
            Request sent = chain.request();
            assert "fixture-agent".equals(sent.header("User-Agent"));
            if (n[0] > 0) assert "Bearer fixture".equals(sent.header("Authorization"));
            assert n[0] < codes.length : "unexpected retry after " + codes[0];
            return reply(sent, codes[n[0]++], "{}", "application/json");
        }).build();
        Request request = new Request.Builder().url("https://api.redgifs.com/v2/gifs/demo")
                .header("Authorization", "Bearer previous").build();
        try (Response r = client.newCall(request).execute()) {
            assert r.code() == codes[codes.length - 1] && n[0] == codes.length;
            assert RedgifsTokenManager.calls == codes.length - 1;
        }
    }
    static class ClientSettings { static String userAgent() { return "fixture-agent"; } }
    static class SystemClock { static long elapsedRealtime() { return 1; } }
    static class LruCache<K,V> extends HashMap<K,V> { LruCache(int size) {} }
    static class RedgifsLookup {
// include RedgifsLookup|private static final LruCache|
    }
    static final String SD = "https://media.example/demo.mp4?sig=sd";
    static final String HD = "https://media.example/demo.mp4?sig=hd";
    static RedgifsLookup urls;
    static void metadata(String hd) {
        JSONObject fields = new JSONObject().put("sd", SD).put("hd", hd)
                .put("poster", "https://media.example/demo.jpg");
        urls = RedgifsLookup.found("demo", fields);
        assert RedgifsLookup.get("DEMO") == urls && urls.poster.endsWith(".jpg");
    }
    static RedgifsLookup redgifsUrls(Chain chain, String id) { return urls; }
// include MediaFallbackInterceptor|private static Response redgifsVideo|private static String archivedGfycatVideo
// include MediaFallbackInterceptor|private static boolean isVideo|private static boolean isImage
    static void playback(int code, String type, int expected, String range) throws IOException {
        String initial = urls.proxyVideo();
        int[] calls = {0};
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(chain -> redgifsVideo(chain, chain.request(), "demo"))
                .addInterceptor(chain -> {
                    Request sent = chain.request();
                    assert range.equals(sent.header("Range"));
                    assert "fixture-agent".equals(sent.header("User-Agent"));
                    assert sent.header("Cookie") == null && sent.header("Authorization") == null;
                    boolean first = calls[0]++ == 0;
                    assert sent.url().toString().equals(first ? initial : urls.hd);
                    return first ? reply(sent, code, "fixture", type)
                            : reply(sent, 206, "fixture", "video/mp4");
                }).build();
        Request request = new Request.Builder().url("https://proxy.example/demo")
                .header("Range", range).header("Cookie", "local")
                .header("Authorization", "fixture").build();
        try (Response r = client.newCall(request).execute()) {
            assert r.code() == 206 && r.request().url().equals(request.url());
            assert expected > 0;
        } catch (IOException failure) {
            if (expected > 0) throw failure;
        } finally {
            assert calls[0] == Math.abs(expected);
        }
    }
    static class Thumbnails implements Interceptor {
        Map<String,String> previewLinks = new HashMap<>();
        boolean enabled() { return true; }
        String imageFor(String link) throws IOException { return link; }
        public Response intercept(Chain chain) throws IOException { return doIntercept(chain); }
// include RecoverThumbnailsPatch|protected Response doIntercept|/**
    }
    static void preview(String replacement, boolean fail, int expected) throws IOException {
        String original = "https://preview.example/fixture.gif";
        Thumbnails recovery = new Thumbnails();
        recovery.previewLinks.put("preview.example/fixture.gif", replacement);
        int[] count = {0};
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(recovery).addInterceptor(chain -> {
            if (++count[0] == 1) {
                ResponseBody body = ResponseBody.create(okio.Okio.buffer(okio.Okio.source(
                        new java.io.ByteArrayInputStream(new byte[]{42}))), null, 1);
                return reply(chain.request(), 404, "", "image/gif").newBuilder().body(body).build();
            }
            if (fail) throw new IOException("missing fixture");
            return reply(chain.request(), 200, "GIF89a", "image/gif");
        }).build();
        try (Response r = client.newCall(new Request.Builder().url(original).build()).execute()) {
            assert !fail : "replacement failed but returned a spent response";
            assert r.body().bytes().length > 0;
            assert r.code() == (expected == 1 ? 404 : 200);
        } catch (IOException failure) {
            if (!fail) throw failure;
        }
        assert count[0] == expected;
    }
    enum Method { GET }
    static final Method GET = Method.GET;
    static final String GET_TEMPORARY_TOKEN = "https://token.invalid/fixture";
    static class URL {
        URL(String ignored) {}
        HttpURLConnection openConnection() { return fixture; }
    }
    static class FixtureConnection extends HttpURLConnection {
        boolean closed;
        FixtureConnection(int code) throws Exception {
            super(java.net.URI.create(GET_TEMPORARY_TOKEN).toURL());
            responseCode = code;
        }
        public int getResponseCode() { return responseCode; }
        public boolean usingProxy() { return false; }
        public void connect() {}
        public void disconnect() { closed = true; }
    }
    static FixtureConnection fixture;
    static class Requester {
        static JSONObject parseJSONObject(HttpURLConnection c) {
            return new JSONObject().put("token", "local");
        }
    }
// include shared/library/src/main/java/app/morphe/extension/shared/fixes/redgifs/RedgifsTokenManager|private static String getToken|/**
    static void token(int status) throws Exception {
        fixture = new FixtureConnection(status);
        try {
            String value = getToken("agent");
            assert status == 200 && "local".equals(value);
        } catch (IOException e) {
            assert status != 200;
        }
        assert fixture.closed : "token connection left open";
        assert fixture.getReadTimeout() > 0 && fixture.getConnectTimeout() > 0;
        assert "agent".equals(fixture.getRequestProperty("User-Agent"));
    }
// include RedgifsLinkCompat|public static String normalize|
    static class Log {
        static void w(String tag, String msg, Throwable... ignored) {}
    }
    static class SyncUpSettings {
        static boolean flag(String key, boolean fallback) { return fallback; }
    }
    static class CurrentAccount {
        static String user = "one";
        static String name() { return user; }
    }
    static class SubredditPage {
        static final String HOST = "oauth.reddit.com";
        static SubredditPage result;
        List<String> highlights = List.of();
// include SubredditPage|static String subreddit(|/** The subreddit's page can be prepared
        static void prepare(String subreddit) {}
        static SubredditPage ready(String subreddit) { return result; }
    }
    static class Responses {
// include Responses|static final MediaType JSON|
    }
    static class Hot implements Interceptor {
// include HighlightsInterceptor|public Response intercept|
    }

    static String hot(String body, boolean switchAccount) throws IOException {
        Request r = new Request.Builder().url("https://oauth.reddit.com/r/demo/hot.json").build();
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(new Hot()).addInterceptor(chain -> {
            assert chain.request().url().encodedPath().endsWith("/hot.json");
            if (switchAccount) CurrentAccount.user = "two";
            return reply(chain.request(), 200, body, "application/json");
        }).build();
        try (Response response = client.newCall(r).execute()) {
            return response.body().string();
        }
    }

    static void checkHighlights() throws IOException {
        JSONArray rows = new JSONArray();
        for (String id : List.of("a", "b", "c"))
            rows.put(new JSONObject().put("kind", "t3").put("data", new JSONObject().put("id", id)));
        rows.put("unknown");
        String original = new JSONObject().put("data", new JSONObject().put("children", rows)).toString();
        assert hot(original, false).equals(original);
        SubredditPage.result = new SubredditPage();
        assert hot(original, false).equals(original);
        SubredditPage.result.highlights = List.of("c", "a");
        JSONArray promoted = new JSONObject(hot(original, false)).getJSONObject("data").getJSONArray("children");
        assert promoted.length() == 4 && promoted.getString(3).equals("unknown");
        for (int i = 0; i < 3; i++) {
            JSONObject data = promoted.getJSONObject(i).getJSONObject("data");
            assert data.getString("id").equals(List.of("c", "a", "b").get(i));
            assert data.optBoolean("stickied") == (i < 2);
        }
        assert hot(original, true).equals(original);
    }

    @interface Nullable {}

    static class GalleryRepair {
        static boolean expired(String url) { return false; }
    }

    static class GalleryPeekMetadata {
// include GalleryPeekMetadata|    private static final int MAX_ITEMS|
    }

    static JSONObject staticGallery(JSONObject metadata, String suffix) {
        JSONArray items = new JSONArray();
        for (String id : List.of("first", "second")) {
            items.put(new JSONObject().put("media_id", id));
            metadata.put(id, new JSONObject().put("e", "Image")
                    .put("s", new JSONObject().put("u", "https://i.redd.it/" + id + suffix)));
        }
        return new JSONObject().put("gallery_data", new JSONObject().put("items", items))
                .put("media_metadata", metadata);
    }

    static void galleryObservationOrder(boolean complete) throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        JSONObject oldMetadata = new JSONObject() {
            @Override public JSONObject optJSONObject(String key) {
                entered.countDown();
                try {
                    assert resume.await(5, TimeUnit.SECONDS) : "old gallery was not released";
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(interrupted);
                }
                return super.optJSONObject(key);
            }
        };
        String post = complete ? "postcomplete" : "postincomplete";
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            JSONObject old = staticGallery(oldMetadata, ".jpg");
            Future<?> pending = worker.submit(() -> GalleryPeekMetadata.note(old, post));
            assert entered.await(5, TimeUnit.SECONDS) : "old gallery did not start parsing";
            JSONObject newMetadata = new JSONObject();
            JSONObject newer = staticGallery(newMetadata, ".png");
            if (!complete) newMetadata.remove("second");
            GalleryPeekMetadata.note(newer, post);
            List<String> expected = complete
                    ? List.of("https://i.redd.it/first.png", "https://i.redd.it/second.png") : null;
            assert Objects.equals(expected, GalleryPeekMetadata.get(post));
            resume.countDown();
            pending.get(5, TimeUnit.SECONDS);
            assert Objects.equals(expected, GalleryPeekMetadata.get(post))
                    : "an older parse must not replace a newer gallery observation";
        } finally {
            resume.countDown();
            worker.shutdownNow();
        }
    }

    static class ContentValues {
        final String id;
        ContentValues(String id) { this.id = id; }
        String getAsString(String key) { return "_id".equals(key) ? id : null; }
    }

    static class TextUtils {
        static String htmlEncode(String text) { return text; }
    }

    static class DateUtils {
        static final long MINUTE_IN_MILLIS = 60_000;
        static CharSequence getRelativeTimeSpanString(long when, long now, long interval) { return ""; }
    }

    static class RichContent {
        static String open(String type, String data) { return ""; }
        static String close() { return ""; }
    }

    static class Polls {
        static class Logger extends HttpTest.Logger {
            static void printDebug(java.util.function.Supplier<String> ignored) {}
        }
// include Polls|    private static final int MOST_OPTIONS|    private static String linkTo
        private static String linkTo(JSONObject post, JSONObject poll) {
            return POLL_LINK + post.optString("id");
        }
// include Polls|    private static String where|
    }

    static JSONObject poll(String id, String selection) {
        JSONArray options = new JSONArray()
                .put(new JSONObject().put("id", "tea").put("text", "Tea").put("vote_count", 3))
                .put(new JSONObject().put("id", "coffee").put("text", "Coffee").put("vote_count", 2));
        return new JSONObject().put("id", id).put("poll_data",
                new JSONObject().put("options", options).put("user_selection", selection));
    }

    static void pollBinding() throws Exception {
        String original = "<p>Body</p>";
        ContentValues a = new ContentValues("pollone");
        ContentValues b = new ContentValues("polltwo");
        CurrentAccount.user = "fixture-one";
        Polls.notice(poll(a.id, "tea"));
        assert Polls.body(a, original).contains("<strong>Tea</strong>");
        CurrentAccount.user = "fixture-two";
        assert original.equals(Polls.body(a, original))
                : "a previous account's selection must not render after switching accounts";

        Polls.notice(poll(a.id, "coffee"));
        Polls.notice(poll(b.id, "tea"));
        assert Polls.body(a, original).contains("<strong>Coffee</strong>");
        assert Polls.body(b, original).contains("<strong>Tea</strong>");
        Polls.notice(new JSONObject().put("id", a.id));
        assert original.equals(Polls.body(a, original))
                : "missing poll data must clear the earlier block for that post";
        Polls.notice(poll(a.id, "coffee"));
        Polls.notice(new JSONObject().put("id", a.id).put("poll_data", new JSONObject()));
        assert original.equals(Polls.body(a, original))
                : "an invalid poll must clear its earlier result";

        CountDownLatch firstNotice = new CountDownLatch(1);
        CountDownLatch secondNotice = new CountDownLatch(1);
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<String> first = worker.submit(() -> {
                Polls.notice(poll(a.id, "tea"));
                firstNotice.countDown();
                assert secondNotice.await(5, TimeUnit.SECONDS);
                return Polls.body(a, original);
            });
            assert firstNotice.await(5, TimeUnit.SECONDS);
            Polls.notice(poll(a.id, "coffee"));
            assert Polls.body(a, original).contains("<strong>Coffee</strong>");
            secondNotice.countDown();
            assert first.get(5, TimeUnit.SECONDS).contains("<strong>Tea</strong>")
                    : "a parallel parse must keep its own poll body";
        } finally {
            secondNotice.countDown();
            worker.shutdownNow();
            CurrentAccount.user = "one";
        }
    }

    public static void main(String[] args) throws Exception {
        checkHighlights();
        assert normalize("https://www.redgifs.com/watch/demo/?92#anchor")
                .equals("https://www.redgifs.com/watch/demo");
        assert normalize("https://example.org/demo/?92").equals("https://example.org/demo/?92");
        assert !Api.worthAnotherToken(reply(new Request.Builder().url("https://cdn.example/test").build(),
                403, "{}", "application/json"));
        token(403);
        token(200);
        preview("not a URL", false, 1);
        preview("https://archive.example/demo.gif", true, 2);
        preview("https://archive.example/demo.gif", false, 2);
        preview("https://preview.example/fixture.gif", false, 1);
        metadata(HD);
        playback(206, "video/mp4", 1, "bytes=10-");
        playback(403, "text/html", 2, "bytes=0-");
        assert HD.equals(urls.proxyVideo());
        playback(206, "video/mp4", 1, "bytes=10-");
        metadata(HD);
        playback(200, "text/html", 2, "bytes=0-");
        metadata(HD);
        playback(403, "text/html", -1, "bytes=10-");
        playback(429, "text/html", -1, "bytes=0-");
        metadata("http://media.example/invalid.mp4");
        assert SD.equals(urls.hd);
        playback(403, "text/html", -1, "bytes=0-");
        auth(200);
        auth(401, 200);
        auth(403, 403);
        auth(404);
        auth(410);
        auth(429);
        auth(302);
        inboxImages(false);
        inboxImages(true);
        galleryObservationOrder(true);
        galleryObservationOrder(false);
        pollBinding();
        System.out.println("Synthetic HTTP checks passed");
    }
}
