# Idempotent payments API

A small Spring Boot API that never charges twice when a client repeats a request, and the API tests that prove it.

If a payment request times out, the client can't know whether it went through. With an `Idempotency-Key` header it can safely send the same request again: the API recognises the key and returns the first payment instead of creating another.

## Run it

You need Java 21 and Maven.

```bash
mvn verify             # run the tests
mvn spring-boot:run    # start the API on http://localhost:8080
```

Send this twice. The second answer has the same `id` and an `Idempotency-Replayed: true` header.

```bash
curl -i http://localhost:8080/payments \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: order-1001' \
  -d '{"amount": 25.50, "currency": "EUR"}'
```

## API

| Request | Answer |
|---------|--------|
| `POST /payments` with a new key | `201` and the new payment |
| `POST /payments` with the same key and payment | `201`, the first payment and `Idempotency-Replayed: true` |
| `POST /payments` with the same key and another payment | `422` |
| `POST /payments` without a key, or with invalid data | `400`, with a message for each invalid field |
| `GET /payments/{id}` | `200`, or `404` if there is no such payment |

- Errors use the `application/problem+json` format (RFC 9457).
- Amounts follow the decimals of their currency: none in JPY, two in EUR, three in KWD.
- A rejected payment doesn't use up its key.
- Keys expire after 24 hours. Change `payments.key-lifetime` in `application.properties` to use another time.

Payments and keys are kept in memory, so a restart clears them and several copies of the app don't share them. A real service would keep both in a database, with a unique constraint on the key.

## Tests

| File | Checks |
|------|--------|
| `PaymentsApiTest` | Creating and reading payments, and validation (REST Assured) |
| `IdempotencyTest` | Repeated requests, reused keys, and missing or invalid keys (REST Assured) |
| `ConcurrencyTest` | 20 clients sending the same key at the same moment, repeated 20 times |
| `KeyExpiryTest` | Expiry and clean-up, with a clock the test controls |

`ConcurrencyTest` found a real bug. The first version looked up the key and then saved it in two separate steps, so simultaneous requests could create up to three payments. The lookup and the save now happen as one atomic step.
