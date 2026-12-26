/** The parts of an OpenAPI 3 document that this tool reads. */
export interface OpenApi {
  openapi: string;
  paths?: Record<string, PathItem>;
  components?: Record<string, Record<string, unknown>>;
}

export const methods = ['get', 'put', 'post', 'delete', 'options', 'head', 'patch', 'trace'] as const;
export type Method = (typeof methods)[number];

export type PathItem = Partial<Record<Method, Operation>> & {
  summary?: string;
  parameters?: Parameter[];
};

export interface Operation {
  parameters?: Parameter[];
  requestBody?: RequestBody;
  responses?: Record<string, Response>;
}

interface Reference {
  $ref?: string;
}

export interface Parameter extends Reference {
  in?: string;
  name?: string;
  required?: boolean;
  schema?: Schema;
}

export interface RequestBody extends Reference {
  required?: boolean;
  content?: Record<string, { schema?: Schema }>;
}

export interface Response extends Reference {
  content?: Record<string, { schema?: Schema }>;
}

export interface Schema extends Reference {
  type?: string | string[];
  nullable?: boolean;
  enum?: unknown[];
  required?: string[];
  properties?: Record<string, Schema>;
  items?: Schema;
}

/** Follows references such as "#/components/schemas/User" within the same document. */
export function resolve<T extends Reference>(api: OpenApi, value: T): T {
  const followed = new Set<string>();
  while (value.$ref) {
    if (followed.has(value.$ref)) throw new Error(`Reference points to itself: ${value.$ref}`);
    followed.add(value.$ref);
    value = lookUp(api, value.$ref) as T;
  }
  return value;
}

function lookUp(api: OpenApi, ref: string): unknown {
  if (!ref.startsWith('#/')) throw new Error(`Only references within the file are supported: ${ref}`);
  let target: unknown = api;
  for (const part of ref.slice(2).split('/')) {
    const key = decodeURIComponent(part).replaceAll('~1', '/').replaceAll('~0', '~');
    target = (target as Record<string, unknown> | undefined)?.[key];
  }
  if (!target) throw new Error(`Reference not found: ${ref}`);
  return target;
}

/** The types a schema allows, or an empty list if it allows anything. */
export function typesOf({ type, nullable }: Schema): string[] {
  const types = type === undefined ? [] : [type].flat();
  return nullable && types.length ? [...types, 'null'] : types;
}

/** Whether every value of these types is also valid for the others. */
export function fits(types: string[], others: string[]): boolean {
  if (!others.length) return true;
  return types.length > 0
    && types.every(type => others.includes(type) || (type === 'integer' && others.includes('number')));
}

export function describe(types: string[]): string {
  return types.join(' or ') || 'any';
}
