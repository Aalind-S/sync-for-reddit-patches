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
    private static volatile Editor compose;
    private static volatile Editor pickerOwner;

    private static final class Editor {
        final WeakReference<View> root;
        final String subreddit;
        final String account;
        final boolean editing;

        Editor(View root, String subreddit, String account, boolean editing) {
            this.root = new WeakReference<>(root);
            this.subreddit = subreddit;
            this.account = account;
            this.editing = editing;
        }

        boolean acceptsVideo(View view) {
            return view != null && view.isAttachedToWindow() && subreddit != null
                    && account != null && !editing && RedditMediaUpload.sameAccount(account);
        }
    }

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
        Editor pickedFor = pickerOwner;
        pickerOwner = null;
        View editor = pickedFor == null ? null : pickedFor.root.get();
        // The result belongs to the editor which opened the picker.
        if (pickedFor == null || pickedFor != compose || !pickedFor.acceptsVideo(editor)
                || !"video/mp4".equals(type)) {
            if (failed != null) failed.onErrorResponse(new VolleyError("Select an MP4 in the current new comment"));
            return true;
        }
        String account = pickedFor.account;
        String subreddit = pickedFor.subreddit;
        String draft = editorText(editor);
        Context application = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                if (!enabled()) throw new IllegalStateException("MP4 uploads are off in Morphe Settings");
                if (!RedditMediaUpload.sameAccount(account)) throw new IllegalStateException(ACCOUNT_CHANGED);
                if (!acceptsAttachment(draft))
                    throw new IllegalStateException(COMMENT_MEDIA_LIMIT);
                if (!WebUploads.allowsVideoComments(account, subreddit)) throw new IllegalStateException(VIDEO_NOT_ALLOWED);
                String marker = RedditMediaUpload.uploadWebVideo(application, uri, account);
                MAIN.post(() -> {
                    if (enabled() && pickedFor == compose && pickedFor.acceptsVideo(editor)
                            && acceptsAttachment(editorText(editor))) {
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

    private static boolean acceptsAttachment(String draft) {
        return draft != null && !draft.contains(RedditMediaUpload.PREFIX)
                && !draft.contains(app.morphe.extension.syncforreddit.api.RedditUploads.BUCKET);
    }

    private static String editorText(View editor) {
        int id = editor.getResources().getIdentifier("editor_input", "id", editor.getContext().getPackageName());
        View input = editor.findViewById(id);
        return input instanceof TextView ? ((TextView) input).getText().toString() : null;
    }

    /** Records the comment or message editor Sync just opened; {@code thing} is null for messages. */
    public static void composing(View root, Object thing, boolean editing, String subredditGetter) {
        String subreddit = null;
        if (thing != null) {
            try {
                subreddit = (String) thing.getClass().getMethod(subredditGetter).invoke(thing);
            } catch (ReflectiveOperationException | ClassCastException error) {
                Log.w(TAG, "editor community unavailable: " + error.getClass().getSimpleName());
            }
        }
        compose = new Editor(root, subreddit, CurrentAccount.name(), editing);
    }

    public static void editorPicker(Intent intent, boolean systemPicker) {
        pickerOwner = null;
        Editor current = compose;
        if (!enabled() || current == null || !current.acceptsVideo(current.root.get())) return;
        pickerOwner = current;
        // An image-only top-level type overrides EXTRA_MIME_TYPES on many pickers.
        intent.setDataAndType(intent.getData(), systemPicker ? null : "*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/mp4"});
    }

}
