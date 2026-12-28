import { randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';
import { createServer, type IncomingMessage, type ServerResponse } from 'node:http';
import { port } from './port.ts';
import { answer } from './routes.ts';
import { isUser, users, type User } from './users.ts';

const sessions = new Map<string, User>();

createServer(async (request, response) => {
  try {
    await handle(request, response);
  } catch (error) {
    console.error(error);
    send(response, 500, { error: 'Something went wrong' });
  }
}).listen(port, '127.0.0.1', () => console.log(`Listening on http://127.0.0.1:${port}`));

async function handle(request: IncomingMessage, response: ServerResponse) {
  const route = `${request.method} ${request.url}`;
  const session = /(?:^|; )session=([^;]+)/.exec(request.headers.cookie ?? '')?.[1] ?? '';
  const user = sessions.get(session);

  if (route === 'GET /') {
    response.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    response.end(await readFile(new URL('./index.html', import.meta.url)));
  } else if (route === 'POST /api/login') {
    const name = (await readJson(request))?.user;
    if (!isUser(name)) return send(response, 400, { error: 'Unknown user' });
    sessions.delete(session); // or the previous user's session would stay open
    const id = randomUUID();
    sessions.set(id, name);
    response.setHeader('Set-Cookie', `session=${id}; HttpOnly; SameSite=Strict; Path=/`);
    send(response, 200, { name, role: users[name] });
  } else if (!user) {
    send(response, 401, { error: 'Log in first' });
  } else if (route === 'POST /api/logout') {
    sessions.delete(session);
    send(response, 204);
  } else {
    const { status, body } = answer(request.method ?? '', request.url ?? '', user, (await readJson(request)) ?? {});
    send(response, status, body);
  }
}

function send(response: ServerResponse, status: number, body?: unknown) {
  if (body === undefined) return response.writeHead(status).end();
  response.writeHead(status, { 'Content-Type': 'application/json' });
  response.end(JSON.stringify(body));
}

async function readJson(request: IncomingMessage): Promise<Record<string, unknown> | undefined> {
  let text = '';
  for await (const chunk of request) text += chunk;
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
}
