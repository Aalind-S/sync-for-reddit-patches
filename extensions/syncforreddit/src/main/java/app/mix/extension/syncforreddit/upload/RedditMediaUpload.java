/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.upload;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.util.Log;
import android.webkit.MimeTypeMap;


import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.mix.extension.syncforreddit.CurrentAccount;
import app.mix.extension.syncforreddit.web.WebUploads;

/**
 * Reddit's REST media upload: lease an asset, then POST the file to the storage form it returns.
 * Uploads are remembered for this launch so submits and comments can refer to their asset IDs.
 */
final class RedditMediaUpload {
    static final String PREFIX = "https://video-comment.invalid/";
    static Staged claim(String marker) {
        synchronized (STAGED) {
            Staged item = STAGED.get(marker);
            return item != null && sameAccount(item.owner) ? STAGED.remove(marker) : null;
        }
    }

    /** Restores a claimed attachment only after a submission that did not post. */
    static void allowRetry(String marker, Staged video) {
        STAGED.putIfAbsent(marker, video);
    }

    private static final String TAG = "MixSyncUpload";
    private static final int TIMEOUT_MS = 30_000;
    private static final int POSTER_QUALITY = 90;
    private static final Pattern LOCATION = Pattern.compile("<Location>([^<]+)</Location>");
    private static final Pattern ERROR_CODE = Pattern.compile("<Code>([^<]+)</Code>");
    private static final Pattern ERROR_MESSAGE = Pattern.compile("<Message>([^<]+)</Message>");

    private static final int MAX_STAGED = 256;
    private static final Map<String, Staged> STAGED = Collections.synchronizedMap(
            new LinkedHashMap<String, Staged>(MAX_STAGED + 1, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, Staged> eldest) {
                    return size() > MAX_STAGED;
                }
            });
    static final class Staged {
        final String assetId;
        final String location;
        final String mimeType;
        final String owner;
        String posterLocation;
        /** Set for uploads leased through the website, which only its comment route accepts. */
        String webPosterId;
        int width;
        int height;
        long size;

        Staged(String assetId, String location, String mimeType, String owner) {
            this.assetId = assetId;
            this.location = location;
            this.mimeType = mimeType;
            this.owner = owner;
        }

        boolean video() {
            return mimeType.startsWith("video/");
        }

        boolean web() {
            return webPosterId != null;
        }

    }

    private RedditMediaUpload() {
    }

    static boolean sameAccount(String owner) {
        String current = CurrentAccount.name();
        return owner != null && current != null && owner.equalsIgnoreCase(current);
    }

    static String uploadWebVideo(Context context, Uri uri, String owner) throws IOException {
        if (!sameAccount(owner)) throw new IOException("The selected account changed during upload");
        ContentResolver resolver = context.getContentResolver();
        String mimeType = mimeType(resolver, uri);
        if (!"video/mp4".equals(mimeType)) throw new IOException("Comment videos must be MP4");
        File file = copy(context, resolver, uri);
        try {
            WebUploads.Lease video = WebUploads.lease(owner, "MP4");
            Staged staged = new Staged(video.mediaId, store(video.url, video.fields, file, "upload.mp4", mimeType),
                    mimeType, owner);
            staged.size = file.length();
            Poster poster = poster(context, file, Bitmap.CompressFormat.PNG);
            try {
                WebUploads.Lease image = WebUploads.lease(owner, "PNG");
                staged.posterLocation = store(image.url, image.fields, poster.file, "poster.png", "image/png");
                staged.webPosterId = image.mediaId;
                staged.width = poster.width;
                staged.height = poster.height;
            } finally {
                //noinspection ResultOfMethodCallIgnored
                poster.file.delete();
            }
            Log.i(TAG, "uploaded web " + mimeType);
            if (!sameAccount(staged.owner)) throw new IOException("The selected account changed during upload");
            String marker = PREFIX + UUID.randomUUID();
            STAGED.put(marker, staged);
            return marker;
        } finally {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static String store(String action, Map<String, String> fields, File file, String filename,
                                String mimeType) throws IOException {
        String boundary = "----MixSync" + UUID.randomUUID();
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        for (Map.Entry<String, String> field : fields.entrySet()) {
            head.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field.getKey()
                    + "\"\r\n\r\n" + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        head.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                + filename + "\"\r\nContent-Type: " + mimeType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);

        HttpURLConnection connection = open(action, null);
        try {
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            connection.setFixedLengthStreamingMode(head.size() + file.length() + tail.length);
            try (OutputStream output = connection.getOutputStream(); InputStream input = new FileInputStream(file)) {
                head.writeTo(output);
                copy(input, output);
                output.write(tail);
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String xml = stream == null ? "" : read(stream);
            Matcher location = LOCATION.matcher(xml);
            if (status >= 200 && status < 300 && location.find()) {
                return URLDecoder.decode(location.group(1), "UTF-8");
            }
            Matcher code = ERROR_CODE.matcher(xml);
            Matcher message = ERROR_MESSAGE.matcher(xml);
            throw new IOException("Reddit media storage rejected the upload: "
                    + (code.find() ? code.group(1) : "HTTP " + status)
                    + (message.find() ? " (" + message.group(1) + ")" : ""));
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection open(String url, String userAgent) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        if (!"https".equals(connection.getURL().getProtocol())) throw new IOException("Invalid storage URL");
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        if (userAgent != null && !userAgent.isEmpty()) connection.setRequestProperty("User-Agent", userAgent);
        return connection;
    }

    private static String mimeType(ContentResolver resolver, Uri uri) {
        String type = resolver.getType(uri);
        if (type == null || type.isEmpty() || type.endsWith("/*")) {
            String extension = MimeTypeMap.getFileExtensionFromUrl(uri.toString());
            type = extension == null ? null
                    : MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.toLowerCase(Locale.ROOT));
        }
        if (type == null) return "image/jpeg";
        return "image/jpg".equals(type) ? "image/jpeg" : type;
    }

    private static File copy(Context context, ContentResolver resolver, Uri uri) throws IOException {
        File file = File.createTempFile("upload", null, context.getCacheDir());
        try (InputStream input = "content".equals(uri.getScheme()) || "file".equals(uri.getScheme())
                ? resolver.openInputStream(uri) : new FileInputStream(uri.toString());
             OutputStream output = new FileOutputStream(file)) {
            if (input == null) throw new IOException("Cannot open the selected file");
            copy(input, output);
        } catch (IOException | RuntimeException error) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            throw error;
        }
        return file;
    }

    private static final class Poster {
        final File file;
        final int width;
        final int height;

        Poster(File file, int width, int height) {
            this.file = file;
            this.width = width;
            this.height = height;
        }
    }

    private static Poster poster(Context context, File video, Bitmap.CompressFormat format) throws IOException {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(video.getAbsolutePath());
            Bitmap frame = retriever.getFrameAtTime(0);
            if (frame == null) throw new IOException("Cannot read a frame from the video");
            File file = File.createTempFile("poster", null, context.getCacheDir());
            try {
                try (OutputStream output = new FileOutputStream(file)) {
                    if (!frame.compress(format, POSTER_QUALITY, output)) {
                        throw new IOException("Cannot encode the video poster");
                    }
                }
                return new Poster(file, frame.getWidth(), frame.getHeight());
            } catch (IOException | RuntimeException error) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
                throw error;
            } finally {
                frame.recycle();
            }
        } catch (RuntimeException error) {
            throw new IOException("Cannot read a frame from the video", error);
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
                // Releasing a retriever that failed to open can throw on some devices.
            }
        }
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        int read;
        while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
    }

    private static String read(InputStream input) throws IOException {
        try (InputStream stream = input) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] bytes = new byte[8192];
            int count;
            while ((count = stream.read(bytes)) != -1) {
                if (output.size() + count > 262144) throw new IOException("Storage response too large");
                output.write(bytes, 0, count);
            }
            return output.toString("UTF-8");
        }
    }
}
