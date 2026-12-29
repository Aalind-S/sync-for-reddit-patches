package app.morphe.extension.syncforreddit.ui.notifications;

import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.File;

import app.morphe.extension.shared.Logger;

/**
 * Stands in for Sync's {@code DeleteReceiver}, the Delete button on a finished download.
 *
 * <p>Sync deletes the saved file as a document whatever its address is. The address it is handed
 * is often the media library's, which is not a document, so nothing is deleted, and Sync says
 * "Deleted!" anyway because it never looks at the answer. This tries the ways that address can
 * really be deleted, and says whether it was.
 *
 * @noinspection unused
 */
public final class DeleteDownload {
    private DeleteDownload() {}

    /** Overridden by the patch. */
    public static boolean isPatchIncluded() {
        return false;
    }

    /** From the first instruction of {@code DeleteReceiver.onReceive}. */
    public static void received(Context context, Intent intent) {
        boolean deleted = false;
        try {
            String address = intent.getStringExtra("uri");
            if (address != null) deleted = delete(context, Uri.parse(address));
        } catch (Throwable ex) {
            Logger.printInfo(() -> "delete download: failed: " + ex);
        }
        try {
            int id = intent.getIntExtra("id", -1);
            NotificationManager notifications =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (deleted && notifications != null) notifications.cancel("final", id);
        } catch (Throwable ex) {
            Logger.printInfo(() -> "delete download: could not take the notification away: " + ex);
        }
        gb.p.d(app.morphe.extension.syncforreddit.ui.feedback.record.OnScreen.said(
                deleted ? "Deleted" : "Could not delete the file"));
    }

    private static boolean delete(Context context, Uri uri) throws java.io.FileNotFoundException {
        if ("file".equals(uri.getScheme())) {
            String path = uri.getPath();
            if (path == null || uri.getAuthority() != null && !uri.getAuthority().isEmpty()) return false;
            File target = new File(path);
            return target.isAbsolute() && target.isFile() && target.delete();
        }
        if (!"content".equals(uri.getScheme())) return false;
        ContentResolver resolver = context.getContentResolver();
        if (DocumentsContract.isDocumentUri(context, uri)) {
            // A document URI may name an entire directory, including all its children.
            String type = resolver.getType(uri);
            if (type == null || DocumentsContract.Document.MIME_TYPE_DIR.equals(type)) return false;
            return DocumentsContract.deleteDocument(resolver, uri);
        }
        // A collection delete can remove multiple files. Never guess by display name
        // across persisted folder grants when a scoped-storage operation fails.
        String path = uri.getEncodedPath();
        if (!"media".equals(uri.getAuthority()) || path == null
                || !path.matches("/[a-zA-Z0-9_-]+/(?:(?:images|video|audio)/media|downloads|file)/[0-9]+")) {
            return false;
        }
        return resolver.delete(uri, null, null) == 1;
    }
}
