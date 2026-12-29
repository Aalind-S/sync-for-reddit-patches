package app.morphe.extension.syncforreddit;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class RedditVideoDownloadTest {
    private static void expect(String expected, String actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    public static void main(String[] args) {
        String directory = "https://v.redd.it/link/post/asset/audioClip/";
        String manifest = directory + "DASHPlaylist.mpd";
        byte[] xml = """
                <MPD>
                  <Period><AdaptationSet>
                    <Representation width="640" height="360" bandwidth="900">
                      <BaseURL>DASH_360.mp4?token=audio%2Bclip&amp;expires=123</BaseURL>
                    </Representation>
                    <Representation bandwidth="128">
                      <BaseURL>DASH_AUDIO_128.mp4?token=track%2Fsig</BaseURL>
                    </Representation>
                  </AdaptationSet></Period>
                </MPD>
                """.getBytes(StandardCharsets.UTF_8);
        String video = directory + "DASH_360.mp4?token=audio%2Bclip&expires=123";
        String audio = directory + "DASH_AUDIO_128.mp4?token=track%2Fsig";

        String[] links = FixRedditVideoDownloadPatch.links(xml, manifest);
        expect(video, links[0]);
        expect(audio, links[1]);
        expect(video, FixRedditVideoDownloadPatch.previewLink(xml, manifest));
        System.out.println("Reddit DASH video and audio keep their signed URLs");
    }
}
