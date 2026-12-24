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
