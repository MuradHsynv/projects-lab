package webhooks;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.util.List;

/** Sends webhooks and keeps the ones that could not be delivered, to send them again later. */
public class Outbox {

    private final RetryingSender sender;
    private final UndeliveredStore store;
    private final Clock clock;

    public Outbox(RetryingSender sender, UndeliveredStore store, Clock clock) {
        this.sender = sender;
        this.store = store;
        this.clock = clock;
    }

    public RetryingSender.Report send(URI receiver, Webhook webhook) throws IOException, InterruptedException {
        RetryingSender.Report report = sender.deliver(receiver, webhook);
        if (!report.delivered()) {
            store.save(new Undelivered(receiver, webhook, report.last().result(), report.attempts(), clock.instant()));
        }
        return report;
    }

    public List<Undelivered> undelivered() throws IOException {
        return store.list();
    }

    /** @return how many of the kept webhooks were delivered this time */
    public int resendUndelivered() throws IOException, InterruptedException {
        int delivered = 0;
        for (Undelivered undelivered : store.list()) {
            if (send(undelivered.receiver(), undelivered.webhook()).delivered()) {
                store.remove(undelivered);
                delivered++;
            }
        }
        return delivered;
    }
}
