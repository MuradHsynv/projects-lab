# Playwright access matrix

Permission tests are easy to forget: with 3 roles and 7 endpoints there are already dozens of cases. Here one table says which role may do what, and the tests are generated from it, for both the API and the page.

## The matrix

This table comes from [`src/access.ts`](src/access.ts). `npm run readme` updates it, and a test fails if it is out of date.

<!-- matrix -->
| Endpoint | Viewer | Editor | Admin |
|---|---|---|---|
| `GET /api/me` | Yes | Yes | Yes |
| `GET /api/articles` | Yes | Yes | Yes |
| `POST /api/articles` | No | Yes | Yes |
| `PUT /api/articles/:id` | No | Own articles | Yes |
| `DELETE /api/articles/:id` | No | Own articles | Yes |
| `POST /api/articles/:id/publish` | No | No | Yes |
| `GET /api/users` | No | No | Yes |
<!-- /matrix -->

Visitors who are not logged in may do none of this.

## What is tested

- **API:** every role calls every endpoint. A refused request must answer `403`, or `401` without a login, and must not change anything.
- **Page:** each role sees only the buttons it may use, and the ones it sees work.
- **Other people's articles:** an editor can't change or delete an article by another editor.
- **Forgotten endpoints:** a test fails when the app has an endpoint that isn't in the matrix.
- **Sessions:** logging out or switching users ends the old session, and scripts can't read its cookie.

## Run it

You need Node.js 22.18 or later.

```bash
npm ci
npx playwright install chromium
npm test
```

`npm start` starts the demo app, a small newsroom, on http://127.0.0.1:4518. It has no passwords: pick a user and log in.

## Add an endpoint

1. Add it to `app/routes.ts`. The tests now fail, because it isn't in the matrix.
2. Add a row to `src/access.ts`, which creates its API tests.
3. If the page offers it, say how in `controls` in `tests/page-access.spec.ts`, which creates its page tests.
4. Run `npm run readme`.

The matrix says what the app *should* do. It doesn't use the app's own rules, or a mistake there would also be in the tests.

## Log in once

`as(user)` opens a page and `apiAs(user)` gives an API client, both already logged in. Each worker logs a user in once through the API and reuses that session, so tests with several users stay fast:

```ts
test('an editor can read the news of another editor', async ({ as, apiAs }) => {
  const eli = await apiAs('eli');
  await eli.post('/api/articles', { data: { title: 'Good news' } });

  const erin = await as('erin');
  await erin.goto('/');
  await expect(erin.getByRole('listitem').filter({ hasText: 'Good news, by eli' }).first()).toBeVisible();
});
```
