import { expect, test } from '../src/users.ts';

test('ends the old session when someone else logs in', async ({ request }) => {
  await request.post('/api/login', { data: { user: 'eli' } });
  const old = (await request.storageState()).cookies[0].value;
  await request.post('/api/login', { data: { user: 'ada' } });

  expect(await (await request.get('/api/me')).json()).toEqual({ name: 'ada', role: 'admin' });
  const withOldCookie = await request.get('/api/me', { headers: { Cookie: `session=${old}` } });
  expect(withOldCookie.status()).toBe(401);
});

test('keeps the session when a login fails', async ({ request }) => {
  await request.post('/api/login', { data: { user: 'eli' } });
  await request.post('/api/login', { data: { user: 'nobody' } });

  expect(await (await request.get('/api/me')).json()).toMatchObject({ name: 'eli' });
});

test('hides the session cookie from scripts and from other sites', async ({ as }) => {
  const page = await as('vera');
  await page.goto('/');

  expect(await page.evaluate(() => document.cookie)).toBe('');
  expect(await page.context().cookies()).toEqual([
    expect.objectContaining({ name: 'session', httpOnly: true, sameSite: 'Strict' }),
  ]);
});

for (const session of ['', 'unknown', 'eli']) {
  test(`does not accept ${JSON.stringify(session)} as a session`, async ({ request }) => {
    const response = await request.get('/api/me', { headers: { Cookie: `session=${session}` } });
    expect(response.status()).toBe(401);
  });
}
