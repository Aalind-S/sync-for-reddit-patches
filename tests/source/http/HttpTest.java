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
    public static void main(String[] args) throws Exception {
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
