export type Role = 'viewer' | 'editor' | 'admin';

/** The demo has no passwords: logging in only needs a name. */
export const users = {
  vera: 'viewer',
  eli: 'editor',
  erin: 'editor',
  ada: 'admin',
} as const satisfies Record<string, Role>;

export type User = keyof typeof users;

export function isUser(name: unknown): name is User {
  return typeof name === 'string' && Object.hasOwn(users, name);
}
