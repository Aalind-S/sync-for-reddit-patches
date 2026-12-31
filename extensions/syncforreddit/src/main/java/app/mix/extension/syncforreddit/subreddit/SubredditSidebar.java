/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.subreddit;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.mix.extension.syncforreddit.CurrentAccount;

/**
 * Adds the sidebar widgets to an open About sheet. They are only looked up once the sheet is shown,
 * since the header needs the same about response and Sync shows no posts before it.
 */
@SuppressWarnings("unused")
public final class SubredditSidebar {
    /** An invisible character ending the description of a subreddit whose sidebar is in widgets. */
    static final String MARKER = "\u2063";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor();
    private static final Map<View, Object> SHOWN = new WeakHashMap<>();

    private SubredditSidebar() {
    }

    /** Called on the main thread after the sheet shows a subreddit's description. */
    public static void shown(View content, String html, String subreddit, String id) {
        // A refresh can bind a new description for the same subreddit and view.
        SHOWN.remove(content);
        if (html == null || !html.contains(MARKER) || subreddit == null || subreddit.isEmpty()) return;
        String account = CurrentAccount.name();
        if (account == null) return;
        Object binding = new Object();
        SHOWN.put(content, binding);
        WeakReference<View> target = new WeakReference<>(content);
        LOADER.execute(() -> {
            if (target.get() == null || !account.equalsIgnoreCase(CurrentAccount.name())) return;
            String sidebar;
            try {
                sidebar = SubredditInfoInterceptor.sidebar(subreddit);
            } catch (Exception error) {
                Log.w("MixSync", "Subreddit sidebar failed: " + error.getClass().getSimpleName());
                return;
            }
            if (sidebar.isEmpty()) return;
            MAIN.post(() -> {
                View view = target.get();
                if (view == null || SHOWN.get(view) != binding) return;
                SHOWN.remove(view);
                if (account.equalsIgnoreCase(CurrentAccount.name())) render(view, html, id, sidebar);
            });
        });
    }

    /** Replaced by the patch to show the markdown below the HTML with Sync's own formatting. */
    private static void render(View content, String html, String id, String markdown) {
        throw new IllegalStateException();
    }
}
