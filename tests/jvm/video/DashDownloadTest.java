package app.morphe.extension.syncforreddit;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class DashDownloadTest {
    private static final String ROOT = "https://v.redd.it/abc/";
    private static final String URL = ROOT + "DASHPlaylist.mpd";

    public static void main(String[] args) {
        String video = track("video", 200, "video.mp4");
        String audio = track("audio", 20, "audio.mp4");
        String other = track("video", 100, "other.mp4") + track("audio", 40, "otherAudio.mp4");
        String first = "<d:Period>" + other + "</d:Period>";
        String second = "<d:Period>" + audio + video + "</d:Period>";
        check("<Period>" + audio + "</Period>", null, ROOT + "audio.mp4");
        check(first + second, ROOT + "video.mp4", ROOT + "audio.mp4");
        check("<Period>" + video + "</Period>" + first, ROOT + "video.mp4", null);
        for (String segments : new String[] {"<SegmentTemplate media='part-$Number$.m4s'/>", "<SegmentList/>"}) {
            String segmented = "<Period>" + segments + other + "</Period>";
            check(segmented, null, null);
            check(segmented + second, ROOT + "video.mp4", ROOT + "audio.mp4");
            String preview = FixRedditVideoDownloadPatch.previewLink(manifest(segmented + second), URL);
            if (!(ROOT + "video.mp4").equals(preview)) throw new AssertionError("Preview " + preview);
        }
        check("<Period>" + other + video + audio + "</Period>", ROOT + "video.mp4", ROOT + "otherAudio.mp4");
        System.out.println("DASH period boundaries, audio pairing and previews passed.");
    }

    private static String track(String type, int rate, String file) {
        return "<AdaptationSet contentType='" + type + "'><Representation bandwidth='" + rate
                + "'><BaseURL>" + file + "</BaseURL></Representation></AdaptationSet>";
    }

    private static byte[] manifest(String periods) {
        return ("<MPD xmlns='urn:mpeg:dash:schema:mpd:2011' xmlns:d='urn:mpeg:dash:schema:mpd:2011'>" + periods + "</MPD>")
                .getBytes(StandardCharsets.UTF_8);
    }

    private static void check(String periods, String video, String audio) {
        String[] links = FixRedditVideoDownloadPatch.links(manifest(periods), URL);
        if (!Arrays.equals(links, new String[] {video, audio})) throw new AssertionError(Arrays.toString(links));
    }
}
