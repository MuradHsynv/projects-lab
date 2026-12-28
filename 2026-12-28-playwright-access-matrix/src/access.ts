import type { Role } from '../app/users.ts';

/** What each role may do. This is what the app should do, so it is kept apart from the app's own code. */
export const accessMatrix = {
  'GET /api/me': { viewer: true, editor: true, admin: true },
  'GET /api/articles': { viewer: true, editor: true, admin: true },
  'POST /api/articles': { viewer: false, editor: true, admin: true },
  'PUT /api/articles/:id': { viewer: false, editor: 'own', admin: true },
  'DELETE /api/articles/:id': { viewer: false, editor: 'own', admin: true },
  'POST /api/articles/:id/publish': { viewer: false, editor: false, admin: true },
  'GET /api/users': { viewer: false, editor: false, admin: true },
} as const satisfies Record<string, Record<Role, boolean | 'own'>>;

export type Endpoint = keyof typeof accessMatrix;
