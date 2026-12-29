/* Adapted from TheLastWallaby/revanced-redditsync's VideoDownloadManifest and DashManifest (GPL-3.0); see notices/revanced-redditsync-main. */
package app.morphe.extension.syncforreddit;

import app.mix.extension.syncforreddit.media.video.RedditVideoLinkExtension;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Chooses the files Sync's Reddit video download saves from the video's DASH manifest.
 *
 * <p>Sync 23033's native parser can throw on missing or invalid bandwidth or BaseURL. The
 * unified Fix video downloads patch calls
 * {@link #links} before any of that.
 *
 * <p>The manifest must be well-formed XML with an MPD root (no DOCTYPE). Representations are read
 * with {@link DashManifest}, shared with comment video posters: any namespace prefix, video or audio
 * from mimeType or contentType on the Representation or its AdaptationSet. Each track takes the
 * representation with the highest valid bandwidth (for video without one, the largest picture).
 * Audio must belong to the selected video's Period.
 * Only single-file representations count: a SegmentTemplate or SegmentList cannot be saved as one
 * file. BaseURLs are resolved against the manifest URL; their own query (a signature) is kept and
 * only HTTPS results are used.
 */
public final class FixRedditVideoDownloadPatch {
    static int MAX_MANIFEST_BYTES = 1024 * 1024;

    private static final Pattern DOCTYPE = Pattern.compile("<!(?:DOCTYPE|ENTITY)", Pattern.CASE_INSENSITIVE);

    private FixRedditVideoDownloadPatch() {}

    /**
     * {video, audio} as absolute HTTPS URLs. Video is null when the manifest has no single-file
     * video track (audio is then ignored by the patch); audio is null for silent videos. Null when
     * the data is not a usable DASH manifest (malformed, oversized, DOCTYPE, not an MPD).
     */
    public static String[] links(byte[] data, String manifestUrl) {
        try {
            String text = manifestText(data);
            if (text == null) return null;
            return select(text, manifestUrl);
        } catch (RuntimeException | LinkageError | StackOverflowError unusable) {
            return null;
        }
    }

    /** Smallest single-file video rendition for an inline native thumbnail; never chooses audio. */
    public static String previewLink(byte[] data, String manifestUrl) {
        try {
            String text = manifestText(data);
            if (text == null) return null;
            String identity = RedditVideoLinkExtension.videoPath(manifestUrl);
            if (identity == null) return null;
            String result = null;
            long bestArea = Long.MAX_VALUE, bestRate = Long.MAX_VALUE;
            for (DashManifest.Representation rep : DashManifest.representations(text)) {
                if (rep.segmented || rep.base == null) continue;
                String url = resolve(manifestUrl, rep.base);
                if (url == null || !"video".equals(kind(rep, url))
                        || !identity.equals(RedditVideoLinkExtension.videoPath(url))
                        || !new URI(url).getPath().toLowerCase(Locale.ROOT).endsWith(".mp4")) continue;
                long area = (long) dimension(rep.attribute("width")) * dimension(rep.attribute("height"));
                if (area <= 0) area = Long.MAX_VALUE;
                long rate = bandwidth(rep);
                if (rate <= 0) rate = Long.MAX_VALUE;
                if (result == null || area < bestArea || (area == bestArea && rate < bestRate)) {
                    result = url;
                    bestArea = area;
                    bestRate = rate;
                }
            }
            return result;
        } catch (RuntimeException | URISyntaxException | LinkageError | StackOverflowError unusable) {
            return null;
        }
    }

    private static String manifestText(byte[] data) {
        if (data == null || data.length > MAX_MANIFEST_BYTES) return null;
        String text = new String(data, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        return isManifest(text) ? text : null;
    }

    static String[] select(String manifest, String manifestUrl) {
        String video = null, audio = null;
        long videoRate = -1, videoArea = -1, audioRate = -1;
        List<DashManifest.Representation> tracks = DashManifest.representations(manifest);
        int videoPeriod = -1;
        for (DashManifest.Representation track : tracks) {
            if (track.segmented || track.base == null) continue;
            String url = resolve(manifestUrl, track.base);
            if (url == null || !"video".equals(kind(track, url))) continue;
            long rate = bandwidth(track);
            long area = (long) dimension(track.attribute("width")) * dimension(track.attribute("height"));
            if (video == null || rate > videoRate || (rate == videoRate && area > videoArea)) {
                video = url;
                videoRate = rate;
                videoArea = area;
                videoPeriod = track.period;
            }
        }
        // Audio may precede video in the manifest. Keep the existing audio-only fallback.
        for (DashManifest.Representation track : tracks) {
            if (video != null && track.period != videoPeriod) continue;
            if (track.segmented || track.base == null) continue;
            String url = resolve(manifestUrl, track.base);
            if (url == null || !"audio".equals(kind(track, url))) continue;
            long rate = bandwidth(track);
            if (audio == null || rate > audioRate) {
                audio = url;
                audioRate = rate;
            }
        }
        return new String[] {video, audio};
    }

    /** "video", "audio" or null; the Representation's own type wins over its AdaptationSet's. */
    private static String kind(DashManifest.Representation representation, String url) {
        String kind = kind(representation.attributes.get("mimeType"), representation.attributes.get("contentType"));
        if (kind == null && representation.set != null)
            kind = kind(representation.set.get("mimeType"), representation.set.get("contentType"));
        if (kind != null) return kind.isEmpty() ? null : kind;
        // Some Reddit manifests declare no type. Only the filename is an audio hint.
        String path = URI.create(url).getRawPath();
        String filename = path.substring(path.lastIndexOf('/') + 1);
        if (filename.toLowerCase(Locale.ROOT).contains("audio")) return "audio";
        return dimension(representation.attribute("width")) > 0 && dimension(representation.attribute("height")) > 0 ? "video" : null;
    }

    /** "video", "audio", "" for another declared type (subtitles), or null when undeclared. */
    private static String kind(String mime, String content) {
        if (mime != null) {
            String value = mime.trim().toLowerCase(Locale.ROOT);
            return value.startsWith("video/") ? "video" : value.startsWith("audio/") ? "audio" : "";
        }
        if (content != null) {
            String value = content.trim().toLowerCase(Locale.ROOT);
            return value.equals("video") || value.equals("audio") ? value : "";
        }
        return null;
    }

    /** A positive bandwidth in bits per second, or -1 when missing or invalid. */
    static long bandwidth(DashManifest.Representation representation) {
        String value = representation.attributes.get("bandwidth");
        if (value == null || !value.trim().matches("[0-9]{1,18}")) return -1;
        long rate = Long.parseLong(value.trim());
        return rate > 0 ? rate : -1;
    }

    private static int dimension(String value) {
        if (value == null || !value.trim().matches("[0-9]{1,5}")) return 0;
        return Integer.parseInt(value.trim());
    }

    /** The BaseURL against the manifest URL: an absolute HTTPS URL without fragment, or null. */
    static String resolve(String manifestUrl, String base) {
        if (base == null || base.isEmpty()) return null;
        for (int n = 0; n < base.length(); n++) if (base.charAt(n) <= ' ') return null;
        try {
            URI reference = new URI(base);
            URI resolved;
            if (reference.isAbsolute()) {
                resolved = reference;
            } else {
                if (manifestUrl == null) return null;
                URI manifest = new URI(manifestUrl);
                if (!"https".equalsIgnoreCase(manifest.getScheme()) || manifest.getHost() == null) return null;
                resolved = manifest.resolve(reference);
            }
            if (!"https".equalsIgnoreCase(resolved.getScheme()) || resolved.getHost() == null || resolved.getHost().isEmpty()
                    || resolved.getRawUserInfo() != null) return null;
            String url = resolved.toString();
            int fragment = url.indexOf('#');
            return fragment >= 0 ? url.substring(0, fragment) : url;
        } catch (URISyntaxException | IllegalArgumentException invalid) {
            return null;
        }
    }

    /** Well-formed XML whose root element is MPD, under any namespace; no DOCTYPE or entities. */
    static boolean isManifest(String text) {
        if (DOCTYPE.matcher(text).find()) return false;
        final String[] root = {null};
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.newSAXParser().parse(new InputSource(new StringReader(text)), new DefaultHandler() {
                @Override public void startElement(String uri, String local, String qualified, Attributes attributes) {
                    if (root[0] != null) return;
                    String name = local != null && !local.isEmpty() ? local : qualified;
                    int colon = name == null ? -1 : name.indexOf(':');
                    root[0] = colon >= 0 ? name.substring(colon + 1) : name;
                }
            });
        } catch (SAXException | IOException | ParserConfigurationException malformed) {
            return false;
        }
        return "MPD".equals(root[0]);
    }
}
