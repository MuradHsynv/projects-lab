import AxeBuilder from '@axe-core/playwright';
import { expect, type Page } from '@playwright/test';
import { test } from '../src/api-faults.ts';

const orders = '**/api/orders';

async function expectNoViolations(page: Page) {
  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations.map(({ id, help }) => `${id}: ${help}`)).toEqual([]);
}

test('the orders list is accessible', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('listitem')).toHaveCount(2);
  await expectNoViolations(page);
});

test('the loading state is accessible', async ({ page, api }) => {
  await api.hang(orders);
  await page.goto('/');
  await expect(page.getByRole('status')).toHaveText('Loading orders…');
  await expectNoViolations(page);
});

test('the error state is accessible', async ({ page, api }) => {
  await api.status(orders, 500);
  await page.goto('/');
  await expect(page.getByRole('alert')).toBeVisible();
  await expectNoViolations(page);
});

test('retrying with the keyboard keeps the focus in a useful place', async ({ page, api }) => {
  await api.status(orders, 500, { times: 2 });
  await page.goto('/');
  const retry = page.getByRole('button', { name: 'Try again' });

  await expect(retry).toBeVisible();
  await page.keyboard.press('Tab');
  await page.keyboard.press('Enter');
  await expect.poll(() => api.calls(orders)).toBe(2);
  await expect(retry).toBeFocused(); // still failing, so the user can press Enter again

  await page.keyboard.press('Enter');
  await expect(page.getByRole('listitem')).toHaveCount(2);
  await expect(page.getByRole('heading', { name: 'Orders' })).toBeFocused();
});
