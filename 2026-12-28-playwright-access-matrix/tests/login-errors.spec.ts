import type { Route } from '@playwright/test';
import { expect, test } from '../src/users.ts';

const failures = {
  'the server has a problem': route => route.fulfill({ status: 500, json: {} }),
  'the connection is lost': route => route.abort(),
} satisfies Record<string, (route: Route) => Promise<void>>;

for (const [problem, fail] of Object.entries(failures)) {
  test(`says so when ${problem} during login, and works on the next try`, async ({ page }) => {
    await page.route('**/api/login', fail, { times: 1 });
    await page.goto('/');
    const logIn = page.getByRole('button', { name: 'Log in' });

    await logIn.click();
    await expect(page.getByRole('alert')).toHaveText('That didn\'t work. Please try again.');

    await logIn.click();
    await expect(page.getByText('Logged in as vera')).toBeVisible();
    await expect(page.getByRole('alert')).toBeEmpty();
  });

  test(`stays logged in and says so when ${problem} during logout`, async ({ page }) => {
    await page.request.post('/api/login', { data: { user: 'vera' } });
    await page.route('**/api/logout', fail, { times: 1 });
    await page.goto('/');

    await page.getByRole('button', { name: 'Log out' }).click();
    await expect(page.getByRole('alert')).toHaveText('That didn\'t work. Please try again.');
    await expect(page.getByText('Logged in as vera')).toBeVisible();
  });
}
