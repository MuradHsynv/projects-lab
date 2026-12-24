import { expect } from '@playwright/test';
import { test } from '../src/api-faults.ts';

const orders = '**/api/orders';

test('loads the orders when a retry succeeds', async ({ page, api }) => {
  await api.status(orders, 503, { times: 2 });
  await page.goto('/');
  const alert = page.getByRole('alert');
  const retry = page.getByRole('button', { name: 'Try again' });

  await expect(alert).toBeVisible();
  await retry.click();
  await expect.poll(() => api.calls(orders)).toBe(2);
  await expect(alert).toBeVisible();
  await retry.click();

  await expect(page.getByRole('listitem')).toHaveCount(2);
  await expect(alert).toBeHidden();
  expect(api.calls(orders)).toBe(3);
});

test('recovers from different faults in a row', async ({ page, api }) => {
  // The fault added last is used first
  await api.brokenJson(orders, { times: 1 });
  await api.disconnect(orders, { times: 1 });
  await page.goto('/');

  for (const calls of [1, 2]) {
    await expect(page.getByRole('alert')).toBeVisible();
    expect(api.calls(orders)).toBe(calls);
    await page.getByRole('button', { name: 'Try again' }).click();
  }
  await expect(page.getByRole('listitem')).toHaveCount(2);
});

test('does not call a failing API again until the user asks', async ({ page, api }) => {
  await page.clock.install();
  await api.status(orders, 500);
  await page.goto('/');
  await expect(page.getByRole('alert')).toBeVisible();

  await page.clock.runFor('01:00');

  expect(api.calls(orders)).toBe(1);
});
