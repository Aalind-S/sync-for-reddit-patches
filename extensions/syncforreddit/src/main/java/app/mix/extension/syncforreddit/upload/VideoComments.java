/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.upload;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Map;

import app.mix.extension.syncforreddit.upload.RedditMediaUpload.Staged;
import app.mix.extension.syncforreddit.web.WebUploads;
import app.mix.extension.syncforreddit.fixes.CommentSubmission;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VideoComments {
    private static final String TAG = "MixSyncUpload";
    private static final MediaType JSON = MediaType.get("application/json");
    private static final Pattern MARKER = Pattern.compile(Pattern.quote(RedditMediaUpload.PREFIX) + "[0-9a-f-]{36}");

    // Called by the existing picture interceptor before Markdown conversion.
    public static Response submit(Request request, String text, String parent) {
        if (!MediaUploads.isPatchIncluded() || text == null || !text.contains(RedditMediaUpload.PREFIX)) return null;
        if (!MediaUploads.enabled()) return error(request, "MP4 uploads are off in Morphe Settings.");
        if (!"POST".equals(request.method()) || !"/api/comment".equals(request.url().encodedPath())
                || parent == null || !parent.matches("t[13]_[a-zA-Z0-9]+"))
            return error(request, "Videos require a new comment.");
        Matcher match = MARKER.matcher(text);
        if (!match.find() || text.indexOf(RedditMediaUpload.PREFIX) != text.lastIndexOf(RedditMediaUpload.PREFIX)
                || text.contains(app.morphe.extension.syncforreddit.api.RedditUploads.BUCKET))
            return error(request, "Use one video and no other uploads.");
        String marker = match.group();
        // Consume before the write. A timeout or a transport retry must never post twice.
        Staged video = RedditMediaUpload.claim(marker);
        if (video == null) return error(request, "Video unavailable for this account. Check the thread before uploading again.");
        Map<String, Staged> staged = Collections.singletonMap(marker, video);
        try {
            JSONObject thing = WebUploads.comment(video.owner, parent,
                    richText(text, staged).toString(), media(video).toString());
            return posted(request, thing);
        } catch (WebUploads.CommentUnconfirmed error) {
            Log.w(TAG, "video comment unconfirmed: " + error.getMessage());
            return error(request, CommentSubmission.VIDEO_UNCONFIRMED);
        } catch (IOException | JSONException error) {
            // Payload construction and definite refusals leave the draft safe to retry.
            RedditMediaUpload.allowRetry(marker, video);
            Log.w(TAG, "video comment failed: " + error.getClass().getSimpleName());
            return error(request, error.getMessage() == null ? "Video comment failed" : error.getMessage());
        }
    }

    private static Response posted(Request request, JSONObject thing) {
        if (thing != null) {
            try {
                return response(request, wrapThing(new JSONObject().put("kind", "t1").put("data", thing)));
            } catch (JSONException ignored) {
                // Reddit already confirmed the write even if Sync can't use the returned row.
            }
        }
        return response(request, "{\"json\":{\"errors\":[]}}")
                .newBuilder().header(CommentSubmission.POSTED_HEADER, "true").build();
    }

    private static JSONArray media(Staged video) throws JSONException {
        return new JSONArray().put(new JSONObject()
                .put("id", video.assetId).put("type", "video").put("mimetype", video.mimeType)
                .put("url", video.location).put("uploadedUrl", video.location).put("videoUploadedUrl", video.location)
                .put("poster", video.posterLocation).put("posterUploadedUrl", video.posterLocation)
                .put("width", video.width).put("height", video.height).put("size", video.size));
    }

    private static Response error(Request request, String message) {
        try {
            JSONObject json = new JSONObject().put("json", new JSONObject().put("errors",
                    new JSONArray().put(new JSONArray().put("VIDEO_COMMENT").put(message).put("text"))));
            return response(request, json.toString());
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static Response response(Request request, String body) {
        return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(ResponseBody.create(body, JSON)).build();
    }
    private static Pattern uploads(Map<String, Staged> staged) {
        StringBuilder urls = new StringBuilder();
        for (String location : staged.keySet()) {
            if (urls.length() > 0) urls.append('|');
            urls.append(Pattern.quote(location));
        }
        return Pattern.compile("!?\\[([^\\]\\n]*)\\]\\((" + urls + ")\\)|(" + urls + ")");
    }
    static String wrapThing(JSONObject thing) throws JSONException {
        JSONObject data = new JSONObject().put("things", new JSONArray().put(thing));
        // Sync looks for this exact spacing before parsing.
        return "{\"json\": {\"errors\": [], \"data\": " + data + "}}";
    }
    static JSONObject richText(String text, Map<String, Staged> staged) throws JSONException {
        Matcher matcher = uploads(staged).matcher(text);
        JSONArray blocks = new JSONArray();
        int cursor = 0;
        while (matcher.find()) {
            Staged item = staged.get(matcher.group(2) != null ? matcher.group(2) : matcher.group(3));
            paragraph(blocks, text.substring(cursor, matcher.start()));
            JSONObject block = new JSONObject().put("e", item.video() ? "video" : "img").put("id", item.assetId);
            if (item.web()) block.put("p", new JSONObject().put("e", "img").put("id", item.webPosterId));
            else block.put("c", "");
            blocks.put(block);
            cursor = matcher.end();
        }
        paragraph(blocks, text.substring(cursor));
        return new JSONObject().put("document", blocks);
    }

    private static void paragraph(JSONArray blocks, String text) throws JSONException {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return;
        blocks.put(new JSONObject().put("e", "par")
                .put("c", new JSONArray().put(new JSONObject().put("e", "text").put("t", trimmed))));
    }

}
