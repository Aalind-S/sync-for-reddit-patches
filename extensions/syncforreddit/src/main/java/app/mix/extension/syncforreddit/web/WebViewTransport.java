/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.web;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.util.Locale;
import java.util.concurrent.locks.ReentrantLock;

import app.morphe.extension.shared.Utils;

/**
 * Uses a document on the target reddit.com host for same-origin, cookie-only fetches. Cross-origin
 * fetches are blocked by CORS, and replaying Sync's bearer alongside the cookies still gets 403.
 */
@SuppressWarnings("unused")
public final class WebViewTransport {
    private static final String TAG = "MixWebTransport";

    public static final String OAUTH_DOC = RedditWeb.OAUTH_BASE + "/api/v1/me";
    private static final String WEB_DOC = RedditWeb.WWW_BASE + "/api/me.json";
    private static final String FORM_CONTENT_TYPE = "application/x-www-form-urlencoded; charset=UTF-8";
    private static final String JSON = "application/json";
    private static final String HTML = "text/html,application/xhtml+xml";
    private static final long BEARER_MARGIN_MS = 5 * 60 * 1000L;
    private static final long PAGE_TIMEOUT_MS = 20_000L;
    private static final String FETCH_JS = """
            (function () {
              try {
                const headers = {
                  'Content-Type': %s,
                  Accept: %s
                };
                const authorization = %s;
                if (authorization !== null) headers.Authorization = authorization;
                fetch(%s, {
                  method: %s,
                  credentials: 'include',
                  headers: headers,
                  body: %s
                }).then(function (result) {
                  return result.text().then(function (body) {
                    MixWebTransportBridge.onResult(%d,
                      result.status + '|' + (result.headers.get('content-type') || '') + '|' + body);
                  });
                }).catch(function () {
                  MixWebTransportBridge.onError(%d);
                });
              } catch (error) {
                MixWebTransportBridge.onError(%d);
              }
            })();
            """;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final ReentrantLock SESSION_LOCK = new ReentrantLock();

    private static WebView view;
    // SESSION_LOCK serializes requests. UI work and callbacks use the request they were given.
    private static volatile Pending active;
    private static long nextTicket;
    private static String documentHost;

    private static final class Pending {
        final WebFetchReply reply;
        final String url;
        final String host;
        final String method;
        final String body;
        final String contentType;
        final String authorization;
        final String accept;
        boolean started; // Main thread only.

        Pending(long ticket, String url, String host, String method, String body,
                String contentType, String authorization, String accept) {
            this.reply = new WebFetchReply(ticket);
            this.url = url;
            this.host = host;
            this.method = method;
            this.body = body;
            this.contentType = contentType;
            this.authorization = authorization;
            this.accept = accept;
        }
    }

    public static final class Result {
        public final int status;
        public final String contentType;
        public final String body;

        Result(int status, String contentType, String body) {
            this.status = status;
            this.contentType = contentType;
            this.body = body;
        }
    }


    public static boolean hasSession() {
        return sessionCookie() != null;
    }

    /**
     * The selected account's website bearer token, which reaches OAuth endpoints outside the app
     * token's scopes. Null without a session for that account.
     */
    public static String accountBearer() {
        if (Looper.myLooper() == Looper.getMainLooper()) return null;
        SESSION_LOCK.lock();
        try {
            String account = WebCredentials.currentAccount();
            if (account == null || !WebSessions.activate(account) || !hasSession()) return null;
            String token = bearerCookie();
            if (token == null || WebSessions.expiry(token) < System.currentTimeMillis() + BEARER_MARGIN_MS) {
                renew(PAGE_TIMEOUT_MS);
                token = bearerCookie();
            }
            return token;
        } finally {
            SESSION_LOCK.unlock();
        }
    }

    /** Loads the home page, on which Reddit issues a fresh token_v2 (and may renew the login). */
    static void renew(long timeoutMs) {
        Result page = page(RedditWeb.WWW_BASE + "/", timeoutMs);
        Log.i(TAG, "website token renewal status=" + (page == null ? "none" : page.status));
    }

    private static String bearerCookie() {
        String cookies = CookieManager.getInstance().getCookie(RedditWeb.WWW_BASE);
        for (String item : cookies == null ? new String[0] : cookies.split(";")) {
            String cookie = item.trim();
            if (cookie.startsWith("token_v2=") && cookie.length() > "token_v2=".length())
                return cookie.substring("token_v2=".length());
        }
        return null;
    }

    /** The selected account's website cookies, for direct requests. Null without a session for it. */
    public static String accountCookies() {
        return accountCookies(RedditWeb.WWW_BASE);
    }

    static String accountCookies(String url) {
        if (Looper.myLooper() == Looper.getMainLooper()) return null;
        SESSION_LOCK.lock();
        try {
            String account = WebCredentials.currentAccount();
            if (account == null || !WebSessions.activate(account) || !hasSession()) return null;
            return CookieManager.getInstance().getCookie(url);
        } finally {
            SESSION_LOCK.unlock();
        }
    }

    static String sessionCookie() {
        String cookies = CookieManager.getInstance().getCookie(RedditWeb.WWW_BASE);
        if (cookies == null) return null;
        for (String item : cookies.split(";")) {
            String cookie = item.trim();
            if (cookie.startsWith("reddit_session=") && cookie.length() > "reddit_session=".length())
                return cookie.substring("reddit_session=".length());
        }
        return null;
    }


    public static Result fetch(String url, String method, String body, String contentType,
            String authorization, long timeoutMs) {
        return fetch(url, method, body, contentType, authorization, JSON, timeoutMs);
    }

    /** Refuse queued page loads if Sync has switched accounts while waiting. */
    public static Result pageForAccount(String account, String url, long timeoutMs) {
        return getForAccount(account, url, HTML, timeoutMs);
    }

    static Result jsonForAccount(String account, String url, long timeoutMs) {
        return getForAccount(account, url, JSON, timeoutMs);
    }

    private static Result getForAccount(String account, String url, String accept, long timeoutMs) {
        if (Looper.myLooper() == Looper.getMainLooper()) return null;
        SESSION_LOCK.lock();
        try {
            if (account == null || !account.equalsIgnoreCase(WebCredentials.currentAccount())
                    || !WebSessions.activate(account) || !hasSession()) return null;
            Result result = fetchLocked(url, "GET", null, null, null, accept, timeoutMs);
            return account.equalsIgnoreCase(WebCredentials.currentAccount()) ? result : null;
        } finally {
            SESSION_LOCK.unlock();
            WebSessionSettingsUi.refresh();
        }
    }

    /** A website page as the browser loads it, for data Reddit only renders into its pages. */
    public static Result page(String url, long timeoutMs) {
        return fetch(url, "GET", null, null, null, HTML, timeoutMs);
    }

    private static Result fetch(String url, String method, String body, String contentType,
            String authorization, String accept, long timeoutMs) {
        if (Looper.myLooper() == Looper.getMainLooper()) return null;
        SESSION_LOCK.lock();
        try {
            if (!hasSession()) return null;
            return fetchLocked(url, method, body, contentType, authorization, accept, timeoutMs);
        } finally {
            SESSION_LOCK.unlock();
            WebSessionSettingsUi.refresh();
        }
    }

    private static Result fetchLocked(String url, String method, String body, String contentType,
            String authorization, String accept, long timeoutMs) {
        String host = redditHost(Uri.parse(url));
        if (host == null) return null;
        Pending request = new Pending(++nextTicket, url, host, method, body, contentType, authorization, accept);
        active = request;
        try {
            MAIN.post(() -> {
                if (active != request) return;
                try {
                    ensureView();
                    if (host.equals(documentHost)) {
                        runFetch(request);
                    } else {
                        documentHost = null;
                        view.loadUrl(RedditWeb.OAUTH_HOST.equals(host) ? OAUTH_DOC : WEB_DOC);
                    }
                } catch (RuntimeException error) {
                    Log.w(TAG, "transport failed to start: " + error.getClass().getSimpleName());
                    request.reply.deliver(request.reply.ticket, null);
                }
            });
            if (!request.reply.await(timeoutMs)) {
                Log.w(TAG, "transport timed out for " + Uri.parse(url).getEncodedPath());
                return null;
            }
            return parse(request.reply.response());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            active = null;
        }
    }

    private static String redditHost(Uri uri) {
        String host = uri == null ? null : uri.getHost();
        if (uri == null || !"https".equals(uri.getScheme()) || uri.getUserInfo() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)) return null;
        return RedditWeb.OAUTH_HOST.equals(host) || RedditWeb.WWW_HOST.equals(host) ? host : null;
    }

    private static Result parse(String raw) {
        if (raw == null) return null;
        int first = raw.indexOf('|');
        int second = first < 0 ? -1 : raw.indexOf('|', first + 1);
        if (second < 0) return null;
        try {
            int status = Integer.parseInt(raw.substring(0, first));
            return new Result(status, raw.substring(first + 1, second), raw.substring(second + 1));
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private static void runFetch(Pending request) {
        if (active != request || request.started) return;
        request.started = true;
        long ticket = request.reply.ticket;
        view.evaluateJavascript(String.format(Locale.ROOT, FETCH_JS,
                JSONObject.quote(request.contentType == null ? FORM_CONTENT_TYPE : request.contentType),
                JSONObject.quote(request.accept),
                request.authorization == null ? "null" : JSONObject.quote(request.authorization),
                JSONObject.quote(request.url), JSONObject.quote(request.method),
                request.body == null ? "null" : JSONObject.quote(request.body), ticket, ticket, ticket), null);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private static void ensureView() {
        if (view != null) return;
        WebView webView = new WebView(Utils.getContext());
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                return redditHost(request.getUrl()) == null;
            }

            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap favicon) {
                documentHost = null;
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                String currentUrl = v.getUrl();
                if (!url.equals(currentUrl)) return;
                documentHost = redditHost(Uri.parse(url));
                Pending request = active;
                if (request != null && request.host.equals(documentHost)) {
                    try {
                        runFetch(request);
                    } catch (RuntimeException error) {
                        request.reply.deliver(request.reply.ticket, null);
                    }
                }
            }
        });
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        webView.addJavascriptInterface(new Bridge(), "MixWebTransportBridge");
        view = webView;
    }

    private static void deliver(long ticket, String raw) {
        Pending request = active;
        if (request != null) request.reply.deliver(ticket, raw);
    }

    private static final class Bridge {
        @JavascriptInterface
        public void onResult(long ticket, String raw) {
            MAIN.post(() -> deliver(ticket, raw));
        }

        @JavascriptInterface
        public void onError(long ticket) {
            Log.w(TAG, "in-WebView fetch failed");
            MAIN.post(() -> deliver(ticket, null));
        }
    }
}
