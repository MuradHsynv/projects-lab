import { expect, test } from '../src/users.ts';

test('an article belongs to the user who wrote it', async ({ apiAs }) => {
  const response = await (await apiAs('erin')).post('/api/articles', { data: { title: 'News' } });
  expect(response.status()).toBe(201);
  expect(await response.json()).toEqual({ id: expect.any(String), title: 'News', author: 'erin', published: false });
});

test('only an admin can write in the name of someone else', async ({ apiAs }) => {
  const response = await (await apiAs('erin')).post('/api/articles', { data: { title: 'News', author: 'ada' } });
  expect(response.status()).toBe(403);
});

for (const data of [{}, { title: ' ' }, { title: 5 }, { title: 'News', author: 'nobody' }]) {
  test(`refuses the article ${JSON.stringify(data)}`, async ({ apiAs }) => {
    const response = await (await apiAs('ada')).post('/api/articles', { data });
    expect(response.status()).toBe(400);
  });
}

test('answers 404 for an article that does not exist', async ({ apiAs }) => {
  const response = await (await apiAs('ada')).delete('/api/articles/unknown');
  expect(response.status()).toBe(404);
});
