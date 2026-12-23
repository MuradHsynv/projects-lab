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
