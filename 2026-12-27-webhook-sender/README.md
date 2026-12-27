# Webhook sender

Delivers webhooks reliably, in plain Java with no libraries. A webhook is a call one system makes to tell another that something happened, such as "order paid".

- **Signed:** the receiver can check who sent a webhook, that nobody changed it, and that it isn't an old one sent again.
- **Retried:** temporary problems are tried again with growing, slightly random waits. The sender also waits as long as `Retry-After` asks.
- **Not lost:** each webhook is saved to disk before the first attempt, and removed once it is delivered.

## Run the demo

You need Java 21 and Maven.

```bash
mvn package
java -jar target/webhook-sender.jar
```

It sends three webhooks to a local receiver that has problems:

```
Sending order-1
  receiver: order-1, signature valid, answers 503
  receiver: order-1, signature valid, answers 200
  delivered after 2 attempt(s)
Sending order-2
  receiver: order-2, signature valid, answers 400
  not delivered after 1 attempt(s)
Sending order-3
  receiver: order-3, signature valid, answers 500
  receiver: order-3, signature valid, answers 500
  receiver: order-3, signature valid, answers 500
  not delivered after 3 attempt(s)
Kept for later: order-2, order-3
The receiver is fixed, so sending them again
  receiver: order-2, signature valid, answers 200
  receiver: order-3, signature valid, answers 200
Delivered: 2, still kept: 0
```

## Use it

```java
var signature = new Signature(secret, Duration.ofMinutes(5));
var policy = new RetryPolicy(5, Duration.ofSeconds(1), Duration.ofMinutes(1));
var clock = Clock.systemUTC();
var sender = new RetryingSender(new WebhookSender(signature, clock), policy);
var outbox = new Outbox(sender, new UndeliveredStore(Path.of("undelivered")), clock);

outbox.resendUndelivered(); // when the app starts, and then from time to time
outbox.send(receiver, new Webhook("evt-1", "order.paid", "{\"order\": 1001}"));
```

`send` waits until the webhook is delivered or given up, so call it from a background thread.

The receiver checks each webhook with `signature.isValid(header, body, clock.instant())`. A webhook can arrive twice, for example if the receiver's answer gets lost, so it should ignore a `Webhook-Id` it has already handled.

To change the secret, let the receiver accept both for a while with `new Signature(List.of(newSecret, oldSecret), tolerance)`.

## When it tries again

| Answer | What happens |
|--------|--------------|
| `2xx` | Delivered |
| `408`, `425`, `429`, `5xx`, no answer, or a timeout | Tried again |
| `Retry-After` longer than the maximum wait | Kept for later |
| Anything else, such as `400` or a redirect | Kept, but not tried again until `resendUndelivered` |

## What the tests found

The tests use a real HTTP server that misbehaves on purpose, and a clock that moves only when the sender waits. They confirmed two serious bugs, now fixed:

- A receiver that started its answer and never finished it blocked the sender forever, because Java's request timeout stops at the headers.
- A webhook waiting for its next attempt was lost when the app stopped.
