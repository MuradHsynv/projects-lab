# Playwright API faults

Playwright fixtures that make an API fail on purpose, to check that a web page handles errors, slow responses and broken data well. The project includes a small orders page to test against.

## Run it

You need Node.js 22.18 or later.

```bash
npm ci
npx playwright install chromium
npm test
```

`npm start` opens the demo page on http://127.0.0.1:4517. Set `PORT` to use another port.

## Use the fixture

```ts
import { expect } from '@playwright/test';
import { test } from '../src/api-faults.ts';

test('loads the orders when a retry succeeds', async ({ page, api }) => {
  await api.status('**/api/orders', 503, { times: 1 });
  await page.goto('/');

  await page.getByRole('button', { name: 'Try again' }).click();

  await expect(page.getByRole('listitem')).toHaveCount(2);
  expect(api.calls('**/api/orders')).toBe(2);
});
```

| Method | What the page gets |
|--------|--------------------|
| `api.status(url, code, { body, headers })` | An HTTP status, with a JSON body and headers of your choice |
| `api.disconnect(url)` | A dropped connection |
| `api.brokenJson(url)` | Status 200 with JSON that stops halfway |
| `api.slow(url, milliseconds)` | The real response, after a delay |
| `api.hang(url)` | No answer at all |
| `api.calls(url)` | Nothing: returns how many requests matched a URL that has a fault |

- Every fault takes `{ times: n }` to fail only the first `n` requests and let the rest through.
- Every fault takes `{ method: 'POST' }` to break only that HTTP method. Pass the same option to `api.calls`.
- With several faults on one URL, the one added last is used first.
- A test fails if one of its faults was never used. Otherwise a typo in the URL would leave the API working, and the test would prove nothing.

## What the tests found

Writing these tests turned up three problems in the demo page, all fixed:

- An order with missing fields was shown as "#undefined undefined".
- Keyboard users lost their place after pressing "Try again", because the focused button disappeared.
- The page had no main landmark for screen readers.

## Tests

| File | Checks |
|------|--------|
| `orders.spec.ts` | The page when the API works, including HTML in the data |
| `faults.spec.ts` | Each kind of fault |
| `retry.spec.ts` | Recovery, and that the page never retries by itself |
| `accessibility.spec.ts` | axe rules in each state, and keyboard focus |
| `fixture.spec.ts` | The fixture itself |
