import { randomUUID } from 'node:crypto';
import { isUser, users, type Role, type User } from './users.ts';

interface Article {
  id: string;
  title: string;
  author: User;
  published: boolean;
}

interface Call {
  user: User;
  id: string;
  body: Record<string, unknown>;
}

interface Route {
  roles: Role[];
  handle: (call: Call) => Answer;
}

export interface Answer {
  status: number;
  body?: unknown;
}

const everyone: Role[] = ['viewer', 'editor', 'admin'];
const writers: Role[] = ['editor', 'admin'];
const forbidden: Answer = { status: 403, body: { error: 'You are not allowed to do this' } };
const articles = new Map<string, Article>();

const table: Record<string, Route> = {
  'GET /api/me': {
    roles: everyone,
    handle: ({ user }) => ({ status: 200, body: { name: user, role: users[user] } }),
  },
  'GET /api/articles': {
    roles: everyone,
    handle: () => ({ status: 200, body: [...articles.values()] }),
  },
  'POST /api/articles': {
    roles: writers,
    handle: ({ user, body: { title, author = user } }) => {
      if (!isTitle(title) || !isUser(author)) return invalid;
      if (author !== user && users[user] !== 'admin') return forbidden;
      const article = { id: randomUUID(), title, author, published: false };
      articles.set(article.id, article);
      return { status: 201, body: article };
    },
  },
  'PUT /api/articles/:id': {
    roles: writers,
    handle: call => onOwnArticle(call, article => {
      const { title } = call.body;
      if (!isTitle(title)) return invalid;
      article.title = title;
      return { status: 200, body: article };
    }),
  },
  'DELETE /api/articles/:id': {
    roles: writers,
    handle: call => onOwnArticle(call, article => {
      articles.delete(article.id);
      return { status: 204 };
    }),
  },
  'POST /api/articles/:id/publish': {
    roles: ['admin'],
    handle: call => onOwnArticle(call, article => {
      article.published = true;
      return { status: 200, body: article };
    }),
  },
  'GET /api/users': {
    roles: ['admin'],
    handle: () => ({ status: 200, body: Object.entries(users).map(([name, role]) => ({ name, role })) }),
  },
};

/** Every endpoint of the API. The server handles the first two itself, because they work without a role. */
export const routes = ['POST /api/login', 'POST /api/logout', ...Object.keys(table)];

/** Answers a request from a user who is logged in. */
export function answer(method: string, path: string, user: User, body: Record<string, unknown>): Answer {
  const id = /^\/api\/articles\/([^/]+)/.exec(path)?.[1] ?? '';
  const name = `${method} ${id ? path.replace(id, ':id') : path}`;
  if (!Object.hasOwn(table, name)) return notFound;
  const { roles, handle } = table[name];
  return roles.includes(users[user]) ? handle({ user, id, body }) : forbidden;
}

const invalid: Answer = { status: 400, body: { error: 'An article needs a title, and an author who exists' } };
const notFound: Answer = { status: 404, body: { error: 'Not found' } };

/** Editors can only touch their own articles, and admins can touch all of them. */
function onOwnArticle({ user, id }: Call, change: (article: Article) => Answer): Answer {
  const article = articles.get(id);
  if (!article) return notFound;
  return article.author === user || users[user] === 'admin' ? change(article) : forbidden;
}

function isTitle(title: unknown): title is string {
  return typeof title === 'string' && title.trim() !== '';
}
