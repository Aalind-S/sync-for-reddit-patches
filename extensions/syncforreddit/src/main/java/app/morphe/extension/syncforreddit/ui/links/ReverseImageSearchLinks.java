/*
 * Adapted from RashKash103/sync-up, commit 3103c8e73b9641ed4463b8a7e16faad13f0f544c.
 * Distributed under GPL-3.0, see notices/sync-up-dev.
 */
package app.morphe.extension.syncforreddit.ui.links;

import java.net.URI;
import java.util.Locale;

/** Detects reverse-image search pages before Sync classifies their embedded URLs as media. */
public final class ReverseImageSearchLinks {
    private ReverseImageSearchLinks() {}

    public static boolean isPage(String address) {
        if (address == null || address.indexOf('?') < 0) return false;
        URI uri;
        try {
            uri = URI.create(address);
        } catch (IllegalArgumentException invalid) {
            return false;
        }

        String host = uri.getHost();
        String path = uri.getRawPath();
        String query = uri.getRawQuery();
        if (host == null || query == null || uri.getRawUserInfo() != null) return false;
        String scheme = uri.getScheme();
        if (scheme != null && !scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http")) {
            return false;
        }
        query = query.toLowerCase(Locale.ROOT);
        if (!query.contains("http://") && !query.contains("https://")
                && !query.contains("http%3a") && !query.contains("https%3a")) {
            return false;
        }

        host = host.toLowerCase(Locale.ROOT);
        if (host.startsWith("www.")) host = host.substring(4);
        // Limit this to search endpoints so image proxies can still carry the same URL parameters.
        switch (host) {
            case "tineye.com":
                return path.equals("/search");
            case "google.com":
            case "images.google.com":
                return path.equals("/searchbyimage");
            case "lens.google.com":
                return path.equals("/uploadbyurl") || path.equals("/search");
            case "saucenao.com":
                return path.equals("/search.php");
            case "iqdb.org":
            case "3d.iqdb.org":
                return path.isEmpty() || path.equals("/");
            case "yandex.com":
            case "yandex.ru":
            case "bing.com":
                return path.equals("/images/search");
            default:
                return false;
        }
    }
}
