import type { APIRequestContext, Locator, Page } from '@playwright/test';
import type { Role } from '../app/users.ts';
import { accessMatrix, userWith, type Access, type Endpoint } from '../src/access.ts';
import { expect, test } from '../src/users.ts';

interface Control {
  /** Where the page offers this action, for the article with the given title. */
  find: (page: Page, article: Locator) => Locator;
  /** Uses the control and checks the result. Not needed when showing something is all it does. */
  use?: (page: Page, article: Locator, title: string) => Promise<void>;
}

/** How the page offers each action of the matrix. */
const controls: Partial<Record<Endpoint, Control>> = {
  'POST /api/articles': {
    find: page => page.getByRole('button', { name: 'Add article' }),
    use: async (page, _, title) => {
      await page.getByLabel('Title').fill(`New: ${title}`);
      await page.getByRole('button', { name: 'Add article' }).click();
      await expect(page.getByRole('listitem').filter({ hasText: `New: ${title}` })).toBeVisible();
    },
  },
  'PUT /api/articles/:id': {
    find: (_, article) => article.getByRole('button', { name: 'Rename' }),
    use: async (page, article, title) => {
      page.once('dialog', dialog => dialog.accept(`${title} (renamed)`));
      await article.getByRole('button', { name: 'Rename' }).click();
      await expect(article).toContainText(`${title} (renamed)`);
    },
  },
  'DELETE /api/articles/:id': {
    find: (_, article) => article.getByRole('button', { name: 'Delete' }),
    use: async (_, article) => {
      await article.getByRole('button', { name: 'Delete' }).click();
      await expect(article).toHaveCount(0);
    },
  },
  'POST /api/articles/:id/publish': {
    find: (_, article) => article.getByRole('button', { name: 'Publish' }),
    use: async (_, article) => {
      await article.getByRole('button', { name: 'Publish' }).click();
      await expect(article).toContainText('published');
      await expect(article.getByRole('button', { name: 'Publish' })).toHaveCount(0);
    },
  },
  'GET /api/users': {
    find: page => page.getByRole('region', { name: 'Users' }).getByText('ada (admin)'),
  },
};

for (const [endpoint, { find, use }] of Object.entries(controls) as [Endpoint, Control][]) {
  for (const [role, allowed] of Object.entries(accessMatrix[endpoint]) as [Role, Access][]) {
    test(`the page ${allowed ? 'lets' : 'does not let'} the ${role} ${endpoint}`, async ({ as, apiAs }) => {
      const { page, article, title } = await openWithArticleByEli(await as(userWith[role]), await apiAs('eli'));

      await expect(find(page, article)).toHaveCount(allowed ? 1 : 0);
      if (allowed) await use?.(page, article, title);
    });
  }

  if (accessMatrix[endpoint].editor === 'own') {
    test(`the page does not let an editor ${endpoint} for an article by someone else`, async ({ as, apiAs }) => {
      const { page, article } = await openWithArticleByEli(await as('erin'), await apiAs('eli'));
      await expect(find(page, article)).toHaveCount(0);
    });
  }
}

test('shows no articles or users to visitors who are not logged in', async ({ page, apiAs }) => {
  await (await apiAs('eli')).post('/api/articles', { data: { title: 'Secret plans' } });
  await page.goto('/');

  await expect(page.getByRole('button', { name: 'Log in' })).toBeVisible();
  await expect(page.getByRole('listitem')).toHaveCount(0);
  await expect(page.getByRole('region', { name: 'Users' })).toHaveCount(0);
});

test('takes away the admin parts after logging out', async ({ page }) => {
  await page.request.post('/api/login', { data: { user: 'ada' } });
  await page.goto('/');
  await expect(page.getByRole('region', { name: 'Users' })).toBeVisible();

  await page.getByRole('button', { name: 'Log out' }).click();
  await expect(page.getByRole('button', { name: 'Log in' })).toBeVisible();
  expect(await page.content()).not.toContain('ada (admin)');
});

async function openWithArticleByEli(page: Page, eli: APIRequestContext) {
  const title = `Article ${crypto.randomUUID()}`;
  await eli.post('/api/articles', { data: { title } });
  await page.goto('/');
  const article = page.getByRole('listitem').filter({ hasText: title }).filter({ hasNotText: 'New: ' });
  await expect(article).toContainText('by eli'); // the list has loaded, so a missing button is really missing
  return { page, article, title };
}
