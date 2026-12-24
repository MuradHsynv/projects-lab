import { expect, type Page } from '@playwright/test';
import { test } from '../src/api-faults.ts';

const orders = '**/api/orders';

async function expectErrorOnly(page: Page) {
  await expect(page.getByRole('alert')).toContainText("We couldn't load your orders.");
  await expect(page.getByRole('button', { name: 'Try again' })).toBeVisible();
  await expect(page.getByRole('listitem')).toHaveCount(0);
  await expect(page.getByRole('status')).toBeEmpty();
}

for (const code of [401, 404, 429, 500, 503]) {
  test(`shows an error for HTTP ${code}`, async ({ page, api }) => {
    await api.status(orders, code);
    await page.goto('/');
    await expectErrorOnly(page);
  });
}

test('trusts the status code even when the error body looks like valid data', async ({ page, api }) => {
  await api.status(orders, 500, { body: [] });
  await page.goto('/');
  await expectErrorOnly(page);
});

test('shows an error when the connection is lost', async ({ page, api }) => {
  await api.disconnect(orders);
  await page.goto('/');
  await expectErrorOnly(page);
});

test('shows an error when the JSON is cut off', async ({ page, api }) => {
  await api.brokenJson(orders);
  await page.goto('/');
  await expectErrorOnly(page);
});

test('shows a loading message while a slow response arrives', async ({ page, api }) => {
  await api.slow(orders, 1000);
  await page.goto('/');

  await expect(page.getByRole('status')).toHaveText('Loading orders…');
  await expect(page.getByRole('listitem')).toHaveCount(2);
  await expect(page.getByRole('status')).toBeEmpty();
});

test('gives up when the API never answers', async ({ page, api }) => {
  await api.hang(orders);
  await page.goto('/');

  await expect(page.getByRole('status')).toHaveText('Loading orders…');
  await expectErrorOnly(page); // the page stops waiting after 3 seconds
});

for (const [name, body] of Object.entries({ null: null, 'an object': {}, 'an order without fields': [{}] })) {
  test(`shows an error when the API sends ${name} instead of orders`, async ({ page, api }) => {
    await api.status(orders, 200, { body });
    await page.goto('/');
    await expectErrorOnly(page);
  });
}

test('says how long to wait when the API limits requests', async ({ page, api }) => {
  await api.status(orders, 429, { headers: { 'Retry-After': '30' } });
  await page.goto('/');
  await expectErrorOnly(page);
  await expect(page.getByRole('alert')).toContainText('Please wait 30 seconds before trying again.');
});

test('leaves out the waiting time when the API does not send one', async ({ page, api }) => {
  await api.status(orders, 429);
  await page.goto('/');
  await expectErrorOnly(page);
  await expect(page.getByRole('alert')).not.toContainText('Please wait');
});
