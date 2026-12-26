import { describe, fits, resolve, typesOf, type OpenApi, type Schema } from './openapi.ts';
import type { Source } from './requests.ts';

/** Lists the ways in which success responses no longer give clients what they expect. */
export function compareResponses(before: Source, after: Source): string[] {
  const messages: string[] = [];
  for (const [status, oldReference] of Object.entries(before.operation.responses ?? {})) {
    if (!status.startsWith('2')) continue;
    const newReference = after.operation.responses?.[status];
    if (!newReference) {
      messages.push(`no longer answers ${status}`);
      continue;
    }

    const newContent = resolve(after.api, newReference).content;
    for (const [type, { schema }] of Object.entries(resolve(before.api, oldReference).content ?? {})) {
      const content = newContent?.[type];
      if (!content) {
        messages.push(`${status} response is no longer available as ${type}`);
      } else if (schema && content.schema) {
        messages.push(...compareSchemas(before.api, schema, after.api, content.schema, `${status} response`, ''));
      }
    }
  }
  return messages;
}

/** The opposite of the request rules: here the new schema must fit within the old one. */
function compareSchemas(
  oldApi: OpenApi, oldReference: Schema, newApi: OpenApi, newReference: Schema,
  name: string, field: string, visited = new Set<Schema>(),
): string[] {
  const before = resolve(oldApi, oldReference);
  const after = resolve(newApi, newReference);
  if (visited.has(before)) return []; // the schema contains itself
  visited = new Set(visited).add(before);

  const label = field ? `${name} field ${field}` : name;
  const oldTypes = typesOf(before);
  const newTypes = typesOf(after);
  if (!fits(newTypes, oldTypes)) {
    return [`${label} changed type from ${describe(oldTypes)} to ${describe(newTypes)}`];
  }

  const messages: string[] = [];
  if (before.enum) {
    const added = after.enum?.filter(value => !before.enum!.includes(value));
    if (!added) messages.push(`${label} can now be any value`);
    else messages.push(...added.map(value => `${label} can now be ${JSON.stringify(value)}`));
  }

  for (const [key, old] of Object.entries(before.properties ?? {})) {
    const child = field ? `${field}.${key}` : key;
    const schema = after.properties?.[key];
    if (!schema) {
      messages.push(`${name} field ${child} was removed`);
      continue;
    }
    if (before.required?.includes(key) && !after.required?.includes(key)) {
      messages.push(`${name} field ${child} may now be missing`);
    }
    messages.push(...compareSchemas(oldApi, old, newApi, schema, name, child, visited));
  }
  if (before.items && after.items) {
    messages.push(...compareSchemas(oldApi, before.items, newApi, after.items, name, `${field}[]`, visited));
  }
  return messages;
}
