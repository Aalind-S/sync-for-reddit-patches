package app.morphe.extension.syncforreddit.ui.feedback.record;

import java.util.Arrays;
import java.util.List;

public final class ScrubTest {
    public static void main(String[] args) {
        Scrub scrub = new Scrub(Arrays.asList("prefix-demo.test-suffix", "abcdef", "defghi", "ghijkl"),
                Arrays.asList("reader"), Arrays.asList("demo.test"));
        check(scrub, "before prefix-demo.test-suffix after", "before [removed] after");
        check(scrub, "abcdefghijkl", "[removed]");
        check(scrub, "demo.test reader abcdef", "[your server] [you] [removed]");
        check(scrub, "abcdefdemo.test", "[removed][your server]");
        check(scrub, "readership", "readership");
        check(scrub, "DEMO.TEST and demo.test", "[your server] and [your server]");
        check(new Scrub(Arrays.asList("abcabc"), null, null), "abcabcabc", "[removed]");
        if (!"Cookie: [removed]".equals(scrub.clean("Cookie: abcdef; more"))) {
            throw new AssertionError("Header redaction changed");
        }
        System.out.println("Feedback report and screen redaction passed.");
    }

    private static void check(Scrub scrub, String input, String expected) {
        String report = scrub.clean(input);
        StringBuilder screen = new StringBuilder(input);
        List<Scrub.Edit> edits = scrub.edits(input);
        for (int i = edits.size() - 1; i >= 0; i--) {
            Scrub.Edit edit = edits.get(i);
            screen.replace(edit.start, edit.end, edit.with);
        }
        if (!expected.equals(report) || !expected.contentEquals(screen)) {
            throw new AssertionError("Report [" + report + "], screen [" + screen + "]");
        }
    }
}
