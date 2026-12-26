import { resolve, type OpenApi, type Operation, type Parameter, type PathItem, type Schema } from './openapi.ts';

/** An operation together with the document and path it comes from. */
export interface Source {
  api: OpenApi;
  path: string;
  item: PathItem;
  operation: Operation;
}

/** Lists the ways in which requests that used to work would now be rejected. */
export function compareRequests(before: Source, after: Source): string[] {
  return [...compareParameters(before, after), ...compareBodies(before, after)];
}

function compareParameters(before: Source, after: Source): string[] {
  const oldParameters = parametersOf(before);
  const messages: string[] = [];
  for (const [key, parameter] of parametersOf(after)) {
    const name = `${parameter.in} parameter ${parameter.name}`;
    const old = oldParameters.get(key);
    if (parameter.required && !old?.required && parameter.in !== 'path') messages.push(`${name} is now required`);
    if (old?.schema && parameter.schema) {
      messages.push(...compareSchemas(before.api, old.schema, after.api, parameter.schema, name, ''));
    }
  }
  return messages;
}

function parametersOf({ api, path, item, operation }: Source): Map<string, Parameter> {
  const parameters = new Map<string, Parameter>();
  const pathNames = [...path.matchAll(/\{([^}]*)\}/g)].map(match => match[1]);
  // Parameters of the operation come last, because they replace the ones shared by the path
  for (const reference of [...(item.parameters ?? []), ...(operation.parameters ?? [])]) {
    const parameter = resolve(api, reference);
    // Path parameters are matched by position, so that renaming one doesn't matter
    const id = parameter.in === 'path' ? pathNames.indexOf(parameter.name ?? '') : parameter.name;
    parameters.set(`${parameter.in} ${id}`, parameter);
  }
  return parameters;
}

function compareBodies(before: Source, after: Source): string[] {
  const newBody = after.operation.requestBody && resolve(after.api, after.operation.requestBody);
  if (!newBody) return [];
  const oldBody = before.operation.requestBody && resolve(before.api, before.operation.requestBody);

  const messages = newBody.required && !oldBody?.required ? ['request body is now required'] : [];
  for (const [type, { schema: oldSchema }] of Object.entries(oldBody?.content ?? {})) {
    const content = newBody.content?.[type];
    if (!content) {
      messages.push(`request body no longer accepts ${type}`);
    } else if (oldSchema && content.schema) {
      messages.push(...compareSchemas(before.api, oldSchema, after.api, content.schema, 'request body', ''));
    }
  }
  return messages;
}

function compareSchemas(
  oldApi: OpenApi, oldReference: Schema, newApi: OpenApi, newReference: Schema,
  name: string, field: string, visited = new Set<Schema>(),
): string[] {
  const before = resolve(oldApi, oldReference);
  const after = resolve(newApi, newReference);
  if (visited.has(after)) return []; // the schema contains itself
  visited = new Set(visited).add(after);

  const label = field ? `${name} field ${field}` : name;
  const oldTypes = typesOf(before);
  const newTypes = typesOf(after);
  if (newTypes.length && !(oldTypes.length && oldTypes.every(type => accepts(newTypes, type)))) {
    return [`${label} changed type from ${oldTypes.join(' or ') || 'any'} to ${newTypes.join(' or ')}`];
  }

  const messages: string[] = [];
  if (after.enum) {
    const removed = before.enum?.filter(value => !after.enum!.includes(value));
    if (!removed) messages.push(`${label} now only accepts ${after.enum.map(value => JSON.stringify(value)).join(', ')}`);
    else messages.push(...removed.map(value => `${label} no longer accepts ${JSON.stringify(value)}`));
  }

  const child = (key: string) => (field ? `${field}.${key}` : key);
  for (const key of after.required ?? []) {
    if (!before.required?.includes(key)) messages.push(`${name} field ${child(key)} is now required`);
  }
  for (const [key, schema] of Object.entries(after.properties ?? {})) {
    const old = before.properties?.[key];
    if (old) messages.push(...compareSchemas(oldApi, old, newApi, schema, name, child(key), visited));
  }
  if (before.items && after.items) {
    messages.push(...compareSchemas(oldApi, before.items, newApi, after.items, name, `${field}[]`, visited));
  }
  return messages;
}

function typesOf({ type, nullable }: Schema): string[] {
  const types = type === undefined ? [] : [type].flat();
  return nullable && types.length ? [...types, 'null'] : types;
}

function accepts(types: string[], type: string): boolean {
  return types.includes(type) || (type === 'integer' && types.includes('number'));
}
