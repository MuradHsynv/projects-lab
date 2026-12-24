import { expect } from '@playwright/test';
import { ApiFaults, test } from '../src/api-faults.ts';

test('reports faults that no request has hit', async ({ page }) => {
  const faults = new ApiFaults(page);
  await faults.status('**/api/orders', 500);
  await faults.disconnect('**/api/oders');
  await page.goto('/');
  await expect(page.getByRole('alert')).toBeVisible();

  expect(faults.unused()).toEqual(['**/api/oders']);
});

test('fails a test whose fault was never used', async ({ page, api }) => {
  test.fail(); // the fixture reports the typo when the test ends
  await api.status('**/api/oders', 500);
  await page.goto('/');
});

test('can break one HTTP method and leave the others working', async ({ page, api }) => {
  await api.status('**/api/orders', 500, { method: 'POST' });
  await page.goto('/');
  await expect(page.getByRole('listitem')).toHaveCount(2);

  const status = await page.evaluate(async () => (await fetch('/api/orders', { method: 'POST' })).status);

  expect(status).toBe(500);
  expect(api.calls('**/api/orders', { method: 'POST' })).toBe(1);
});

test('names the method of an unused fault', async ({ page }) => {
  const faults = new ApiFaults(page);
  await faults.hang('**/api/orders', { method: 'DELETE' });
  await page.goto('/');
  await expect(page.getByRole('listitem')).toHaveCount(2);

  expect(faults.unused()).toEqual(['DELETE **/api/orders']);
});
