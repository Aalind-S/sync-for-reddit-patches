package app.morphe.extension.syncforreddit.ui.youtube;

public final class YouTubeLinksTest {
    public static void main(String[] args) {
        String embed = "www.youtube-nocookie.com/embed/AbCdEf12345?origin=https://example.org&start=42";
        String watch = "https://www.youtube.com/watch?v=AbCdEf12345&t=42";
        for (String prefix : new String[] {"", "//", "HTTPS://"}) {
            check(prefix + embed, watch);
        }
        check("youtu.be/AbCdEf12345#https://example.org", "https://youtu.be/AbCdEf12345#https://example.org");
        check("ftp://youtube.com/watch?v=AbCdEf12345", null);
        check("example.org/?next=https://youtu.be/AbCdEf12345", null);
        check("https://user@youtube.com/watch?v=AbCdEf12345", null);
        System.out.println("YouTube link classification and external URLs passed.");
    }

    private static void check(String input, String expected) {
        String actual = YouTubeLinks.appUrl(input);
        if (!java.util.Objects.equals(expected, actual)
                || YouTubeLinks.isVideoLink(input) != (expected != null)) {
            throw new AssertionError(input + " produced " + actual);
        }
    }
}
