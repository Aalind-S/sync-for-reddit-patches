package app.mix.extension.syncforreddit.restore;

import java.io.IOException;
import java.net.SocketTimeoutException;

import app.mix.extension.reddit.ArchiveLookupFailure;

public final class CommentRestoreFeedbackTest {
    public static void main(String[] args) {
        String retry = " Try again later.";
        String failed = "Arctic Shift lookup failed." + retry;
        String timedOut = "Arctic Shift timed out." + retry;

        expect(new CommentRestoreFeedback.NoArchiveCopy(),
                "The archive has no usable copy of this comment.");
        expect(new ArchiveLookupFailure(429), "Arctic Shift rate-limited." + retry);
        expect(new ArchiveLookupFailure(422), timedOut);
        expect(new SocketTimeoutException("Read timed out"), timedOut);
        expect(new ArchiveLookupFailure(301), "Arctic Shift lookup failed (HTTP 301)." + retry);
        expect(new ArchiveLookupFailure(500), "Arctic Shift lookup failed (HTTP 500)." + retry);
        expect(new ArchiveLookupFailure(0), failed);
        expect(new IOException("Network unavailable"), failed);
        System.out.println("Comment restore: empty archive, rate limit, timeout, redirect, server and network failures passed.");
    }

    private static void expect(Exception failure, String expected) {
        String actual = CommentRestoreFeedback.message(failure);
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
