import { methods, type OpenApi } from './openapi.ts';
import { compareRequests, type Source } from './requests.ts';
import { compareResponses } from './responses.ts';

export interface BreakingChange {
  /** Method and path, such as "GET /users". */
  endpoint: string;
  message: string;
}

/** Lists the changes from one API version to the next that would break existing clients. */
export function findBreakingChanges(before: OpenApi, after: OpenApi): BreakingChange[] {
  const newOperations = operationsOf(after);
  const changes: BreakingChange[] = [];

  for (const [key, { endpoint, source }] of operationsOf(before)) {
    const newSource = newOperations.get(key)?.source;
    const messages = newSource
      ? [...compareRequests(source, newSource), ...compareResponses(source, newSource)]
      : ['was removed'];
    changes.push(...messages.map(message => ({ endpoint, message })));
  }
  return changes;
}

function operationsOf(api: OpenApi) {
  const operations = new Map<string, { endpoint: string; source: Source }>();
  for (const [path, item] of Object.entries(api.paths ?? {})) {
    for (const method of methods) {
      const operation = item[method];
      if (!operation) continue;
      // Clients never see parameter names in a path, so /users/{id} and /users/{userId} are the same
      const key = `${method} ${path.replace(/\{[^}]*\}/g, '{}')}`;
      operations.set(key, { endpoint: `${method.toUpperCase()} ${path}`, source: { api, path, item, operation } });
    }
  }
  return operations;
}
