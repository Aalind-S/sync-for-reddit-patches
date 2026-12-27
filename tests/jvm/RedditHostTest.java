package app.mix.extension.syncforreddit.web;

public final class RedditHostTest {
    public static void main(String[] args) {
        check(RedditWeb.isRedditHost("reddit.com"));
        check(RedditWeb.isRedditHost("oauth.reddit.com"));
        check(RedditWeb.isRedditHost("www.reddit.com"));
        check(!RedditWeb.isRedditHost(null));
        check(!RedditWeb.isRedditHost("otherreddit.com"));
        check(!RedditWeb.isRedditHost("reddit.com.example"));
        System.out.println("RedditWeb: domain and subdomain checks passed.");
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Unexpected Reddit host match");
    }
}
