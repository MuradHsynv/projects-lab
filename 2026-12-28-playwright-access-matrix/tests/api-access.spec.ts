import type { APIRequestContext } from '@playwright/test';
import { routes } from '../app/routes.ts';
import type { Role } from '../app/users.ts';
import { accessMatrix, userWith, type Access, type Endpoint } from '../src/access.ts';
import { expect, test } from '../src/users.ts';

/** These work without a role, and login.spec.ts and session.spec.ts test them. */
const withoutRole = ['POST /api/login', 'POST /api/logout'];

test('the matrix covers every endpoint of the app', () => {
  expect(Object.keys(accessMatrix).sort()).toEqual(routes.filter(route => !withoutRole.includes(route)).sort());
});

for (const [endpoint, access] of Object.entries(accessMatrix) as [Endpoint, Record<Role, Access>][]) {
  for (const [role, allowed] of Object.entries(access) as [Role, Access][]) {
    test(`${role} ${allowed ? 'can' : 'cannot'} ${endpoint}`, async ({ apiAs }) => {
      const { response, changed } = await call(endpoint, await apiAs(userWith[role]), await apiAs('ada'));
      if (allowed) {
        expect(response).toBeOK();
        expect(changed).toBe(!endpoint.startsWith('GET'));
      } else {
        expect(response.status()).toBe(403);
        expect(changed, 'a refused request must not change anything').toBe(false);
      }
    });
  }

  if (access.editor === 'own') {
    test(`editor cannot ${endpoint} for an article by someone else`, async ({ apiAs }) => {
      const { response, changed } = await call(endpoint, await apiAs('erin'), await apiAs('ada')); // the article is eli's
      expect(response.status()).toBe(403);
      expect(changed).toBe(false);
    });
  }

  test(`nobody can ${endpoint} without logging in`, async ({ apiAs, request }) => {
    const { response, changed } = await call(endpoint, request, await apiAs('ada'));
    expect(response.status()).toBe(401);
    expect(changed).toBe(false);
  });
}

/** Calls the endpoint for a new article by eli, and looks as an admin whether that changed anything. */
async function call(endpoint: Endpoint, api: APIRequestContext, admin: APIRequestContext) {
  // Other tests run at the same time, so each looks only at its own articles
  const title = `Article ${crypto.randomUUID()}`;
  const eli = await admin.post('/api/articles', { data: { title, author: 'eli' } });
  const { id } = await eli.json();
  const ownArticles = async () =>
    (await (await admin.get('/api/articles')).json()).filter((article: { title: string }) => article.title.startsWith(title));

  const before = await ownArticles();
  expect(before).toEqual([{ id, title, author: 'eli', published: false }]);
  const [method, path] = endpoint.split(' ');
  const response = await api.fetch(path.replace(':id', id), {
    method,
    data: ['POST', 'PUT'].includes(method) ? { title: `${title} (changed)` } : undefined,
  });
  const after = await ownArticles();
  return { response, changed: JSON.stringify(after) !== JSON.stringify(before) };
}
