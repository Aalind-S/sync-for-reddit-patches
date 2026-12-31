/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.subreddit;

import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import app.mix.extension.syncforreddit.CurrentAccount;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A subreddit's weekly visitors and contributions, drawn beside its member count. They may arrive after
 * the header is on screen, which is then drawn again. Used on the main thread only.
 */
@SuppressWarnings("unused")
public final class WeeklyStats {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<TextView, Header> HEADERS = new WeakHashMap<>();

    private static final class Header {
        final String subreddit;
        final String account = CurrentAccount.name();
        int visitors, contributions;
        int members;
        boolean waiting;
        WeakReference<CharSequence> displayed;

        Header(String subreddit) {
            this.subreddit = subreddit;
        }
    }

    private WeeklyStats() {
    }

    /** Names the subreddit whose counts the header is about to draw. */
    public static void bind(TextView view, String subreddit) {
        HEADERS.remove(view);
        if (subreddit == null || subreddit.isEmpty()) return;
        HEADERS.put(view, new Header(subreddit));
        // Cached About responses need not have reached the HTTP interceptor.
        SubredditPage.prepare(subreddit);
    }

    /** Whether the weekly counts can be drawn now. If not, the header is drawn again once they load. */
    public static boolean ready(TextView view, int members) {
        Header header = HEADERS.get(view);
        if (header == null || header.account == null
                || !header.account.equalsIgnoreCase(CurrentAccount.name())) return false;
        header.members = members;
        SubredditPage page = SubredditPage.ready(header.subreddit);
        header.waiting = page == null;
        if (page == null || page.visitors < 0 || page.contributions < 0) return false;
        // Use the same snapshot for both counts, even at the cache expiry boundary.
        header.visitors = page.visitors;
        header.contributions = page.contributions;
        return true;
    }

    public static int visitors(TextView view) {
        return HEADERS.get(view).visitors;
    }

    public static int contributions(TextView view) {
        return HEADERS.get(view).contributions;
    }

    // Other toolbar modes can replace the text without binding subreddit counts.
    public static void drawn(TextView view) {
        Header header = HEADERS.get(view);
        if (header != null && header.waiting) header.displayed = new WeakReference<>(view.getText());
    }

    static void loaded(String account, String subreddit) {
        MAIN.post(() -> {
            if (!account.equalsIgnoreCase(CurrentAccount.name())) return;
            for (Map.Entry<TextView, Header> entry : new HashMap<>(HEADERS).entrySet()) {
                Header header = entry.getValue();
                if (header.waiting && account.equalsIgnoreCase(header.account)
                        && header.subreddit.equalsIgnoreCase(subreddit)
                        && HEADERS.get(entry.getKey()) == header && header.displayed != null
                        && header.displayed.get() == entry.getKey().getText()
                        && SubredditPage.ready(subreddit) != null) {
                    draw(entry.getKey(), header.members, 0);
                }
            }
        });
    }

    /** Replaced by the patch with Sync's own drawing method. */
    private static void draw(TextView view, int members, int online) {
        throw new IllegalStateException();
    }
}
