import type { Role, User } from '../app/users.ts';

/** 'own' means only for articles the user wrote. */
export type Access = boolean | 'own';

/** What each role may do. This is what the app should do, so it is kept apart from the app's own code. */
export const accessMatrix = {
  'GET /api/me': { viewer: true, editor: true, admin: true },
  'GET /api/articles': { viewer: true, editor: true, admin: true },
  'POST /api/articles': { viewer: false, editor: true, admin: true },
  'PUT /api/articles/:id': { viewer: false, editor: 'own', admin: true },
  'DELETE /api/articles/:id': { viewer: false, editor: 'own', admin: true },
  'POST /api/articles/:id/publish': { viewer: false, editor: false, admin: true },
  'GET /api/users': { viewer: false, editor: false, admin: true },
} as const satisfies Record<string, Record<Role, Access>>;

export type Endpoint = keyof typeof accessMatrix;

/** The user who stands for each role in the tests. */
export const userWith: Record<Role, User> = { viewer: 'vera', editor: 'eli', admin: 'ada' };
