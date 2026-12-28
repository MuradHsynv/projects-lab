import { users, type User } from '../app/users.ts';
import { expect, test } from '../src/users.ts';

for (const [user, role] of Object.entries(users) as [User, string][]) {
  test(`opens the page as ${user}, who is logged in as ${role}`, async ({ as }) => {
    const page = await as(user);
    await page.goto('/');
    await expect(page.getByText(`Logged in as ${user} (${role})`)).toBeVisible();
  });
}

test('keeps two users apart in one test', async ({ as }) => {
  const [vera, ada] = await Promise.all([as('vera'), as('ada')]);
  await Promise.all([vera.goto('/'), ada.goto('/')]);
  await expect(vera.getByText('Logged in as vera')).toBeVisible();
  await expect(ada.getByText('Logged in as ada')).toBeVisible();
});

test('logs in once and reuses the session', async ({ sessionOf }) => {
  const [first, second] = [await sessionOf('eli'), await sessionOf('eli')];
  expect(first.cookies).toHaveLength(1);
  expect(second).toBe(first);
});

test('logs in and out through the page', async ({ page }) => {
  await page.goto('/');
  await page.getByLabel('User').selectOption('erin');
  await page.getByRole('button', { name: 'Log in' }).click();
  await expect(page.getByText('Logged in as erin (editor)')).toBeVisible();

  const [cookie] = await page.context().cookies();
  await page.getByRole('button', { name: 'Log out' }).click();
  await expect(page.getByRole('button', { name: 'Log in' })).toBeVisible();

  // The server must forget the session too, or a stolen cookie would still work
  const response = await page.request.get('/api/me', { headers: { Cookie: `session=${cookie.value}` } });
  expect(response.status()).toBe(401);
});

for (const user of ['nobody', 'constructor', '', null]) {
  test(`refuses to log in as ${JSON.stringify(user)}`, async ({ request }) => {
    const response = await request.post('/api/login', { data: { user } });
    expect(response.status()).toBe(400);
    expect(response.headers()).not.toHaveProperty('set-cookie');
  });
}
