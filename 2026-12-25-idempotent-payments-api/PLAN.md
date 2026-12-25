# Idempotent payments API

A small payments API that never charges twice when a client repeats a request, and the API tests that prove it.

| Step | Goal | Status |
|------|------|--------|
| 1 | Create and read payments, validation, API tests and CI | Done |
| 2 | `Idempotency-Key` header: replay the first answer, reject a key reused for another payment | To do |
| 3 | Identical requests at the same moment create one payment | To do |
| 4 | Keys expire, README | To do |
