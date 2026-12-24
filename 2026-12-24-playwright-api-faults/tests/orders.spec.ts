import { expect, test } from '@playwright/test';

test('lists the orders from the API', async ({ page }) => {
  await page.goto('/');

  await expect(page.getByRole('list', { name: 'Orders' }).getByRole('listitem')).toHaveText([
    '#1001 Keyboard: Shipped',
    '#1002 Monitor: Processing',
  ]);
  await expect(page.getByRole('alert')).toBeHidden();
  await expect(page.getByRole('status')).toBeEmpty();
});

test('says so when there are no orders', async ({ page }) => {
  await page.route('**/api/orders', route => route.fulfill({ json: [] }));
  await page.goto('/');

  await expect(page.getByRole('status')).toHaveText('You have no orders yet.');
  await expect(page.getByRole('listitem')).toHaveCount(0);
});

test('shows HTML in API data as plain text', async ({ page }) => {
  const item = '<img src="x" onerror="document.title = \'hacked\'">';
  await page.route('**/api/orders', route => route.fulfill({ json: [{ id: 1, item, status: 'Shipped' }] }));
  await page.goto('/');

  await expect(page.getByRole('listitem')).toHaveText(`#1 ${item}: Shipped`);
  await expect(page.getByRole('listitem').locator('img')).toHaveCount(0);
  await expect(page).toHaveTitle('Orders');
});
