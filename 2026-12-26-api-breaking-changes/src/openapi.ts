/** The parts of an OpenAPI 3 document that this tool reads. */
export interface OpenApi {
  openapi: string;
  paths?: Record<string, PathItem>;
}

export const methods = ['get', 'put', 'post', 'delete', 'options', 'head', 'patch', 'trace'] as const;
export type Method = (typeof methods)[number];

export type PathItem = Partial<Record<Method, Operation>> & {
  summary?: string;
  parameters?: unknown[];
};

export interface Operation {
  responses?: Record<string, unknown>;
}
