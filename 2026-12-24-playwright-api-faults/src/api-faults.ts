import { test as base, type Page, type Route } from '@playwright/test';
import { setTimeout as wait } from 'node:timers/promises';

type Url = string | RegExp;

/** Makes matching API requests from the page go wrong. */
export class ApiFaults {
  private readonly used = new Map<string, boolean>();

  constructor(private readonly page: Page) {}

  /** Answers with an HTTP error and a JSON body. */
  async status(url: Url, code: number, body: unknown = { error: `Simulated HTTP ${code}` }) {
    await this.add(url, route => route.fulfill({ status: code, json: body }));
  }

  /** Drops the connection, as when the network or the server goes down. */
  async disconnect(url: Url) {
    await this.add(url, route => route.abort('connectionreset'));
  }

  /** Answers 200 with JSON that stops halfway. */
  async brokenJson(url: Url) {
    await this.add(url, route =>
      route.fulfill({ contentType: 'application/json', body: '[{"id": 1, "item": "Key' }));
  }

  /** Lets the real request through after a delay. */
  async slow(url: Url, milliseconds: number) {
    await this.add(url, async route => {
      await wait(milliseconds);
      await route.continue();
    });
  }

  /** Never answers, so the page has to stop waiting by itself. */
  async hang(url: Url) {
    await this.add(url, () => {});
  }

  /** URL patterns that no request has matched yet, often because of a typo. */
  unused(): string[] {
    return [...this.used].filter(([, used]) => !used).map(([url]) => url);
  }

  private async add(url: Url, handler: (route: Route) => Promise<void> | void) {
    const key = String(url);
    this.used.set(key, this.used.get(key) ?? false);
    await this.page.route(url, route => {
      this.used.set(key, true);
      return handler(route);
    });
  }
}

export const test = base.extend<{ api: ApiFaults }>({
  api: async ({ page }, use, testInfo) => {
    const api = new ApiFaults(page);
    await use(api);
    // A delayed request can still be waiting when the test ends
    await page.unrouteAll({ behavior: 'ignoreErrors' });

    // Without this, a typo in a URL would leave the API working and prove nothing
    if (testInfo.status === 'passed' && api.unused().length) {
      throw new Error(`No request matched these faults: ${api.unused().join(', ')}`);
    }
  },
});
