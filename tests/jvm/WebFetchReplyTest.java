package app.mix.extension.syncforreddit.web;

public final class WebFetchReplyTest {
    public static void main(String[] args) throws Exception {
        WebFetchReply timedOut = new WebFetchReply(17);
        check(!timedOut.await(0), "request timed out");

        WebFetchReply next = new WebFetchReply(18);
        // A delivery that had already captured the previous slot cannot affect the next slot.
        timedOut.deliver(17, "old response");
        next.deliver(17, "also old");
        check(!next.await(0), "old ticket did not complete new request");

        Thread callback = new Thread(() -> next.deliver(18, "current response"));
        callback.start();
        check(next.await(2000), "matching callback completed the request");
        callback.join();
        next.deliver(18, "duplicate");
        check("current response".equals(next.response()), "first completion wins");

        WebFetchReply failed = new WebFetchReply(19);
        failed.deliver(19, null);
        failed.deliver(19, "unexpected retry");
        check(failed.await(0) && failed.response() == null, "failure remains a completion");
        System.out.println("WebFetchReply: timeout, wrong ticket, concurrent delivery and duplicate checks passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
