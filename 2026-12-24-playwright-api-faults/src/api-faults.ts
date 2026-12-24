import { test as base, type Page } from '@playwright/test';
import { setTimeout as wait } from 'node:timers/promises';

type Url = string | RegExp;

/** Makes matching API requests from the page go wrong. */
export class ApiFaults {
  constructor(private readonly page: Page) {}

  /** Answers with an HTTP error and a JSON body. */
  async status(url: Url, code: number, body: unknown = { error: `Simulated HTTP ${code}` }) {
    await this.page.route(url, route => route.fulfill({ status: code, json: body }));
  }

  /** Drops the connection, as when the network or the server goes down. */
  async disconnect(url: Url) {
    await this.page.route(url, route => route.abort('connectionreset'));
  }

  /** Answers 200 with JSON that stops halfway. */
  async brokenJson(url: Url) {
    await this.page.route(url, route =>
      route.fulfill({ contentType: 'application/json', body: '[{"id": 1, "item": "Key' }));
  }

  /** Lets the real request through after a delay. */
  async slow(url: Url, milliseconds: number) {
    await this.page.route(url, async route => {
      await wait(milliseconds);
      await route.continue();
    });
  }

  /** Never answers, so the page has to stop waiting by itself. */
  async hang(url: Url) {
    await this.page.route(url, () => {});
  }
}

export const test = base.extend<{ api: ApiFaults }>({
  api: async ({ page }, use) => {
    await use(new ApiFaults(page));
    // A delayed request can still be waiting when the test ends
    await page.unrouteAll({ behavior: 'ignoreErrors' });
  },
});
