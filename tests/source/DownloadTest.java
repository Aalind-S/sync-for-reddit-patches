import java.io.File;

class DownloadTest {
    static class Uri {
        final java.net.URI value;
        Uri(String s) { value = java.net.URI.create(s); }
        static Uri parse(String s) { return new Uri(s); }
        String getScheme() { return value.getScheme(); }
        String getAuthority() { return value.getAuthority(); }
        String getPath() { return value.getPath(); }
        String getEncodedPath() { return value.getRawPath(); }
        String getQuery() { return value.getQuery(); }
        String getFragment() { return value.getFragment(); }
    }
    static class Intent {
        String uri;
        String getStringExtra(String key) { return uri; }
        int getIntExtra(String key, int fallback) { return 7; }
    }
    static class NotificationManager {
        boolean cancelled;
        void cancel(String tag, int id) { assert id == 7; cancelled = true; }
    }
    static class Context {
        static final String NOTIFICATION_SERVICE = "notifications";
        final NotificationManager manager = new NotificationManager();
        final ContentResolver resolver = new ContentResolver();
        Object getSystemService(String key) { return manager; }
        ContentResolver getContentResolver() { return resolver; }
    }
    static class ContentResolver {
        int calls, result;
        String getType(Uri uri) {
            if (uri.getPath().endsWith("/missing")) return null;
            return uri.getPath().endsWith("/directory") ? DocumentsContract.Document.MIME_TYPE_DIR : "image/jpeg";
        }
        int delete(Uri uri, Object selection, Object args) {
            calls++;
            if (result < 0) throw new SecurityException();
            return result;
        }
    }
    static class DocumentsContract {
        static class Document { static final String MIME_TYPE_DIR = "vnd.android.document/directory"; }
        static boolean isDocumentUri(Context c, Uri uri) { return "docs".equals(uri.getAuthority()); }
        static boolean deleteDocument(ContentResolver r, Uri uri) { return r.delete(uri, null, null) == 1; }
    }
    static class Logger { static void printInfo(java.util.function.Supplier<String> s) {} }
    static String message;
    static class gb { static class p { static void d(String text) { message = text; } } }
    static class OnScreen { static String said(String text) { return text; } }
// include ui/notifications/DeleteDownload.java|public static void received|
    static void check(String uri, int result, int calls, boolean success) {
        Context c = new Context();
        c.resolver.result = result;
        Intent i = new Intent();
        i.uri = uri;
        message = null;
        received(c, i);
        assert c.resolver.calls == calls : uri;
        assert c.manager.cancelled == success : uri;
        assert (success ? "Deleted" : "Could not delete the file").equals(message) : uri;
    }
    public static void main(String[] args) throws Exception {
        String item = "content://media/external/images/media/123";
        check(item, 1, 1, true);
        check(item, 0, 1, false);
        check(item, -1, 1, false);
        check("content://docs/document/missing", 1, 0, false);
        check("content://docs/document/directory", 1, 0, false);
        check("content://docs/document/a", 0, 1, false);
        check("content://docs/document/a", -1, 1, false);
        check("content://docs/document/a", 1, 1, true);
        check("content://media/external/images/media", 1, 0, false);
        check("content://other/folder/same.jpg", 1, 0, false);
        java.nio.file.Path temp = java.nio.file.Files.createTempDirectory("delete-fixture");
        try {
            File target = temp.resolve("same.jpg").toFile();
            check(target.toURI().toString(), 0, 0, false);
            assert target.createNewFile();
            java.nio.file.Path other = java.nio.file.Files.createDirectory(temp.resolve("other")).resolve("same.jpg");
            java.nio.file.Files.createFile(other);
            check(temp.toUri().toString(), 0, 0, false);
            check(target.toURI().toString(), 0, 0, true);
            assert !target.exists() && java.nio.file.Files.exists(other);
            check(target.toURI().toString(), 0, 0, false);
            assert java.nio.file.Files.exists(other);
        } finally {
            java.nio.file.Files.deleteIfExists(temp.resolve("other/same.jpg"));
            java.nio.file.Files.deleteIfExists(temp.resolve("other"));
            java.nio.file.Files.deleteIfExists(temp.resolve("same.jpg"));
            java.nio.file.Files.delete(temp);
        }
        check(null, 1, 0, false);
        System.out.println("Download receiver passed");
    }
}
