import { test as base, expect, type APIRequestContext, type BrowserContext, type Page } from '@playwright/test';
import type { User } from '../app/users.ts';

type StorageState = Awaited<ReturnType<BrowserContext['storageState']>>;

interface TestFixtures {
  /** Opens a page for this user in a browser context of its own, already logged in. */
  as: (user: User) => Promise<Page>;
  /** Gives a client for the API with this user logged in. */
  apiAs: (user: User) => Promise<APIRequestContext>;
}

interface WorkerFixtures {
  /** Logs in through the API the first time, and reuses that session in the rest of the worker's tests. */
  sessionOf: (user: User) => Promise<StorageState>;
}

export const test = base.extend<TestFixtures, WorkerFixtures>({
  sessionOf: [async ({ playwright }, use, { project }) => {
    const sessions = new Map<User, Promise<StorageState>>();

    async function logIn(user: User) {
      const api = await playwright.request.newContext({ baseURL: project.use.baseURL });
      try {
        const response = await api.post('/api/login', { data: { user } });
        expect(response, `log in as ${user}`).toBeOK();
        return await api.storageState();
      } finally {
        await api.dispose();
      }
    }

    await use(user => {
      const session = sessions.get(user) ?? logIn(user);
      sessions.set(user, session);
      return session;
    });
  }, { scope: 'worker' }],

  as: async ({ browser, sessionOf }, use) => {
    const contexts: BrowserContext[] = [];
    await use(async user => {
      const context = await browser.newContext({ storageState: await sessionOf(user) });
      contexts.push(context);
      return context.newPage();
    });
    await Promise.all(contexts.map(context => context.close()));
  },

  apiAs: async ({ playwright, sessionOf, baseURL }, use) => {
    const clients: APIRequestContext[] = [];
    await use(async user => {
      const client = await playwright.request.newContext({ baseURL, storageState: await sessionOf(user) });
      clients.push(client);
      return client;
    });
    await Promise.all(clients.map(client => client.dispose()));
  },
});

export { expect };
