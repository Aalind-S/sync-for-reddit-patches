import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.regex.Pattern;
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
    record Streams(String sd, String hd) {}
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
    public static void main(String[] args) throws Exception {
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
        System.out.println("Synthetic HTTP checks passed");
    }
}
