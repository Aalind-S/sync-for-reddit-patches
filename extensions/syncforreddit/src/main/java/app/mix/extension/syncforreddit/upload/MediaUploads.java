/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.upload;

import app.morphe.extension.syncforreddit.settings.SyncUpSettings;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import com.android.volley.Response;
import com.android.volley.VolleyError;

import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.mix.extension.syncforreddit.CurrentAccount;
import app.mix.extension.syncforreddit.web.WebUploads;

@SuppressWarnings("unused")
public final class MediaUploads {
    private static final String TAG = "MixSyncUpload";
    private static final String VIDEO_NOT_ALLOWED = "This community doesn't allow videos in comments.";
    private static final String COMMENT_MEDIA_LIMIT = "A comment can contain only one video and no other media.";
    private static final String ACCOUNT_CHANGED = "The selected account changed during upload.";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile WeakReference<View> composeView = new WeakReference<>(null);
    private static volatile String composeSubreddit;
    private static volatile boolean composeEditing;

    public static boolean isPatchIncluded() {
        return false; // Patched only when the video option is selected.
    }

    public static boolean enabled() {
        return isPatchIncluded() && SyncUpSettings.flag("morphe_feature_video_upload", true);
    }

    public static boolean take(Context context, Uri uri, Response.Listener<String> done,
                               Response.ErrorListener failed) {
        if (!isPatchIncluded()) return false;
        String type;
        try {
            type = context.getContentResolver().getType(uri);
        } catch (RuntimeException unavailable) {
            if (failed != null) failed.onErrorResponse(new VolleyError("Cannot read the selected file"));
            return true;
        }
        if (type == null) type = android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(android.webkit.MimeTypeMap.getFileExtensionFromUrl(uri.toString())
                        .toLowerCase(java.util.Locale.ROOT));
        if (type == null || !type.startsWith("video/")) return false;
        if (!enabled()) {
            if (failed != null) failed.onErrorResponse(new VolleyError("MP4 uploads are off in Morphe Settings"));
            return true;
        }
        // An editor can close while the picker is open. Never pass its video to Imgur.
        if (!commentEditor() || composeEditing || !"video/mp4".equals(type)) {
            if (failed != null) failed.onErrorResponse(new VolleyError("Select an MP4 in a new comment"));
            return true;
        }
        String account = CurrentAccount.name();
        String subreddit = composeSubreddit;
        View editor = composeView.get();
        String draft = editor == null ? null : editorText(editor);
        Context application = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                if (!enabled()) throw new IllegalStateException("MP4 uploads are off in Morphe Settings");
                if (!RedditMediaUpload.sameAccount(account)) throw new IllegalStateException(ACCOUNT_CHANGED);
                if (draft == null || draft.contains(RedditMediaUpload.PREFIX)
                        || draft.contains(app.morphe.extension.syncforreddit.api.RedditUploads.BUCKET))
                    throw new IllegalStateException(COMMENT_MEDIA_LIMIT);
                if (!WebUploads.allowsVideoComments(subreddit)) throw new IllegalStateException(VIDEO_NOT_ALLOWED);
                String marker = RedditMediaUpload.uploadWebVideo(application, uri, account);
                MAIN.post(() -> {
                    if (enabled() && editor == composeView.get() && commentEditor() && RedditMediaUpload.sameAccount(account)) {
                        done.onResponse(marker);
                    } else if (failed != null) {
                        failed.onErrorResponse(new VolleyError(ACCOUNT_CHANGED));
                    }
                });
            } catch (Exception error) {
                String message = error instanceof IllegalStateException ? error.getMessage() : "Video upload failed. Check your web session and MP4 file.";
                if (failed != null) MAIN.post(() -> failed.onErrorResponse(new VolleyError(message)));
            }
        });
        return true;
    }

    private static String editorText(View editor) {
        int id = editor.getResources().getIdentifier("editor_input", "id", editor.getContext().getPackageName());
        View input = editor.findViewById(id);
        return input instanceof TextView ? ((TextView) input).getText().toString() : null;
    }

    /** Records the comment or message editor Sync just opened; {@code thing} is null for messages. */
    public static void composing(View root, Object thing, boolean editing, String subredditGetter) {
        composeView = new WeakReference<>(root);
        composeEditing = editing;
        String subreddit = null;
        if (thing != null) {
            try {
                subreddit = (String) thing.getClass().getMethod(subredditGetter).invoke(thing);
            } catch (ReflectiveOperationException | ClassCastException error) {
                Log.w(TAG, "editor community unavailable: " + error.getClass().getSimpleName());
            }
        }
        composeSubreddit = subreddit;
    }
    public static void editorPicker(Intent intent, boolean systemPicker) {
        if (!enabled() || !commentEditor() || composeEditing) return;
        // An image-only top-level type overrides EXTRA_MIME_TYPES on many pickers.
        intent.setDataAndType(intent.getData(), systemPicker ? null : "*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/mp4"});
    }

    private static boolean commentEditor() {
        View view = composeView.get();
        return view != null && view.isAttachedToWindow() && composeSubreddit != null;
    }

}
