import { methods, type OpenApi, type Operation } from './openapi.ts';

export interface BreakingChange {
  /** Method and path, such as "GET /users". */
  endpoint: string;
  message: string;
}

/** Lists the changes from one API version to the next that would break existing clients. */
export function findBreakingChanges(before: OpenApi, after: OpenApi): BreakingChange[] {
  const newOperations = operationsOf(after);
  const changes: BreakingChange[] = [];

  for (const [key, { endpoint, operation }] of operationsOf(before)) {
    const newOperation = newOperations.get(key)?.operation;
    const messages = newOperation ? compareResponses(operation, newOperation) : ['was removed'];
    changes.push(...messages.map(message => ({ endpoint, message })));
  }
  return changes;
}

function compareResponses(before: Operation, after: Operation): string[] {
  return Object.keys(before.responses ?? {})
    .filter(status => status.startsWith('2') && !(status in (after.responses ?? {})))
    .map(status => `no longer answers ${status}`);
}

function operationsOf(api: OpenApi) {
  const operations = new Map<string, { endpoint: string; operation: Operation }>();
  for (const [path, item] of Object.entries(api.paths ?? {})) {
    for (const method of methods) {
      const operation = item[method];
      if (!operation) continue;
      // Clients never see parameter names in a path, so /users/{id} and /users/{userId} are the same
      const key = `${method} ${path.replace(/\{[^}]*\}/g, '{}')}`;
      operations.set(key, { endpoint: `${method.toUpperCase()} ${path}`, operation });
    }
  }
  return operations;
}
