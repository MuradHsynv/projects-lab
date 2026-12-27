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

    /** Saves the webhook before the first attempt, so it isn't lost if the app stops while sending. */
    public RetryingSender.Report send(URI receiver, Webhook webhook) throws IOException, InterruptedException {
        Undelivered pending = new Undelivered(receiver, webhook, "Not delivered yet", 0, clock.instant());
        store.save(pending);

        RetryingSender.Report report = sender.deliver(receiver, webhook);
        if (report.delivered()) {
            store.remove(pending);
        } else {
            store.save(new Undelivered(receiver, webhook, report.last().result(), report.attempts(), clock.instant()));
        }
        return report;
    }

    /** Includes the webhooks that are being sent right now. */
    public List<Undelivered> undelivered() throws IOException {
        return store.list();
    }

    /**
     * Call this when the app starts, and then from time to time. A webhook that is being sent at the same moment can
     * arrive twice, always with the same id.
     *
     * @return how many of the kept webhooks were delivered this time
     */
    public int resendUndelivered() throws IOException, InterruptedException {
        int delivered = 0;
        for (Undelivered undelivered : store.list()) {
            if (send(undelivered.receiver(), undelivered.webhook()).delivered()) {
                delivered++;
            }
        }
        return delivered;
    }
}
