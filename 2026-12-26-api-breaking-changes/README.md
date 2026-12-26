# API breaking changes

Compares two versions of an OpenAPI 3 file and lists the changes that would break existing clients. Run it in CI to catch them before a release.

## Run it

You need Node.js 22.18 or later.

```bash
npm ci
node src/cli.ts samples/v1.yaml samples/v2.yaml
```

Files can be YAML or JSON. Output for the samples:

```
Breaking changes: 4

- GET /orders: 200 response field [].status can now be "returned"
- GET /orders: 200 response field [].note was removed
- POST /orders: request body field quantity is now required
- DELETE /orders/{id}: was removed
```

| Exit code | Meaning |
|----------:|---------|
| 0 | No breaking changes |
| 1 | Breaking changes found |
| 2 | Wrong arguments, or a file that can't be used |

## What counts as breaking

Requests and responses follow opposite rules. A request may accept more than before, but not less. A response may promise more than before, but not less.

| Change | In a request | In a success response |
|--------|--------------|-----------------------|
| Field or parameter added | Only if it is required | No |
| Field removed | No | Yes |
| Field becomes required | Yes | No |
| Field becomes optional | No | Yes |
| `integer` becomes `number` | No | Yes |
| `number` becomes `integer` | Yes | No |
| Enum value added | No | Yes |
| Enum value removed | Yes | No |

Removed endpoints and success statuses are always reported. Error responses are not compared, and renaming a path parameter is fine, because clients never see its name.

## Limits

- `allOf`, `oneOf` and `anyOf` are not compared, so changes inside them are missed.
- References must point within the same file.
- Limits such as `maxLength` and `pattern` are not compared.

## Tests

`npm test` runs the tests with Node's own test runner: `endpoints`, `requests`, `responses` and `cli`.
