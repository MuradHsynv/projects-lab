import { test as base, type Page, type Request, type Route } from '@playwright/test';
import { setTimeout as wait } from 'node:timers/promises';

type Url = string | RegExp;

interface Options {
  /** Fail this many requests, then let the rest through. Default: fail every request. */
  times?: number;
}

/** Makes matching API requests from the page go wrong. */
export class ApiFaults {
  private readonly requests = new Map<string, Set<Request>>();

  constructor(private readonly page: Page) {}

  /** Answers with an HTTP error and a JSON body. */
  async status(url: Url, code: number, options: Options & { body?: unknown } = {}) {
    const { body = { error: `Simulated HTTP ${code}` } } = options;
    await this.add(url, options, route => route.fulfill({ status: code, json: body }));
  }

  /** Drops the connection, as when the network or the server goes down. */
  async disconnect(url: Url, options: Options = {}) {
    await this.add(url, options, route => route.abort('connectionreset'));
  }

  /** Answers 200 with JSON that stops halfway. */
  async brokenJson(url: Url, options: Options = {}) {
    await this.add(url, options, route =>
      route.fulfill({ contentType: 'application/json', body: '[{"id": 1, "item": "Key' }));
  }

  /** Lets the real request through after a delay. */
  async slow(url: Url, milliseconds: number, options: Options = {}) {
    await this.add(url, options, async route => {
      await wait(milliseconds);
      await route.continue();
    });
  }

  /** Never answers, so the page has to stop waiting by itself. */
  async hang(url: Url, options: Options = {}) {
    await this.add(url, options, () => {});
  }

  /** How many requests matched this URL pattern, including the ones let through. */
  calls(url: Url): number {
    return this.requests.get(String(url))?.size ?? 0;
  }

  /** URL patterns that no request has matched yet, often because of a typo. */
  unused(): string[] {
    return [...this.requests].filter(([, requests]) => !requests.size).map(([url]) => url);
  }

  private async add(url: Url, { times = Infinity }: Options, handler: (route: Route) => Promise<void> | void) {
    // Faults on the same URL share one set, so a request that passes through several counts once
    const requests = this.requests.get(String(url)) ?? new Set<Request>();
    this.requests.set(String(url), requests);
    let left = times;
    await this.page.route(url, route => {
      requests.add(route.request());
      return left-- > 0 ? handler(route) : route.fallback();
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
