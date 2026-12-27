package app.mix.extension.syncforreddit.web;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** One completion slot for a WebView request, owned by that request even if it times out. */
final class WebFetchReply {
    final long ticket;
    private final CountDownLatch ready = new CountDownLatch(1);
    private String response;

    WebFetchReply(long ticket) {
        this.ticket = ticket;
    }

    synchronized void deliver(long deliveredTicket, String raw) {
        if (deliveredTicket != ticket || ready.getCount() == 0) return;
        response = raw;
        ready.countDown();
    }

    boolean await(long timeoutMs) throws InterruptedException {
        return ready.await(timeoutMs, TimeUnit.MILLISECONDS);
    }

    String response() {
        return response;
    }
}
