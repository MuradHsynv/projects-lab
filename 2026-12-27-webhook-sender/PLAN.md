# Webhook sender

Delivers webhooks reliably: signed, retried when the receiver has problems, and tested against a receiver that misbehaves on purpose.

| Step | Goal | Status |
|------|------|--------|
| 1 | Send a signed webhook, verify signatures, tests and CI | Done |
| 2 | Retry with growing waits, only when a retry can help | To do |
| 3 | Respect `Retry-After`, and keep webhooks that could not be delivered | To do |
| 4 | Runnable demo with a failing receiver, README | To do |
