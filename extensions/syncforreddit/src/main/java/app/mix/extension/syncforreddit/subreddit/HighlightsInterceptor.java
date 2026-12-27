/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.subreddit;

import app.morphe.extension.syncforreddit.settings.SyncUpSettings;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** Puts a subreddit's community highlights atop the first page of its hot feed, as pinned posts. */
@SuppressWarnings("unused")
public final class HighlightsInterceptor implements Interceptor {
    public static OkHttpClient.Builder install(OkHttpClient.Builder builder) {
        return builder.addInterceptor(new HighlightsInterceptor());
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request request = chain.request();
        String subreddit = SubredditPage.subreddit(request, "hot.json");
        if (!SyncUpSettings.flag("morphe_feature_subreddit_highlights", true) || subreddit == null
                || request.url().queryParameter("after") != null) {
            return chain.proceed(request);
        }
        Response response = chain.proceed(request);
        if (!response.isSuccessful() || response.body() == null) return response;
        String body = response.body().string();
        SubredditPage page = SubredditPage.get(subreddit);
        if (page == null || page.highlights.isEmpty()) return Responses.replace(response, body);
        try {
            JSONObject listing = new JSONObject(body);
            JSONObject data = listing.optJSONObject("data");
            JSONArray children = data == null ? null : data.optJSONArray("children");
            if (children == null) return Responses.replace(response, body);
            Map<String, JSONObject> posts = new LinkedHashMap<>();
            Map<String, JSONObject> promoted = new LinkedHashMap<>();
            for (int i = 0; i < children.length(); i++) {
                JSONObject child = children.optJSONObject(i);
                JSONObject post = child == null ? null : child.optJSONObject("data");
                if (post != null && "t3".equals(child.optString("kind"))) {
                    posts.putIfAbsent(post.optString("id"), child);
                }
            }
            JSONArray ordered = new JSONArray();
            for (String id : page.highlights) {
                JSONObject child = posts.get(id);
                if (child == null) {
                    if (chain.call().isCanceled()) return Responses.replace(response, body);
                    try {
                        child = post(chain, request, id, subreddit);
                    } catch (IOException | org.json.JSONException lookupFailed) {
                        continue;
                    }
                }
                JSONObject post = child == null ? null : child.optJSONObject("data");
                if (post == null) continue;
                post.put("stickied", true);
                promoted.put(id, child);
                ordered.put(child);
            }
            if (promoted.isEmpty()) return Responses.replace(response, body);
            for (int i = 0; i < children.length(); i++) {
                Object child = children.opt(i);
                // Preserve unfamiliar rows and native order. Move only the exact promoted object.
                if (child instanceof JSONObject) {
                    JSONObject post = ((JSONObject) child).optJSONObject("data");
                    if (post != null && promoted.get(post.optString("id")) == child) continue;
                }
                ordered.put(child);
            }
            data.put("children", ordered);
            return Responses.replace(response, listing.toString());
        } catch (Exception error) {
            Log.w("MixSync", "Subreddit highlights failed for " + subreddit, error);
            return Responses.replace(response, body);
        }
    }

    /** A highlight outside the feed's first page, read the way the post's own page reads it. */
    private static JSONObject post(Chain chain, Request request, String id, String subreddit)
            throws IOException, org.json.JSONException {
        String thread = Responses.get(chain, request, "/comments/" + id + ".json", "limit=1");
        JSONObject child = thread == null ? null : new JSONArray(thread).getJSONObject(0)
                .getJSONObject("data").getJSONArray("children").optJSONObject(0);
        JSONObject data = child == null ? null : child.optJSONObject("data");
        return data != null && "t3".equals(child.optString("kind")) && id.equals(data.optString("id"))
                && subreddit.equalsIgnoreCase(data.optString("subreddit")) ? child : null;
    }
}
