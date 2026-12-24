import { readFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { port } from './port.ts';

const page = new URL('./index.html', import.meta.url);

const orders = [
  { id: 1001, item: 'Keyboard', status: 'Shipped' },
  { id: 1002, item: 'Monitor', status: 'Processing' },
];

createServer(async (request, response) => {
  if (request.url === '/api/orders') {
    response.writeHead(200, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify(orders));
  } else if (request.url === '/') {
    response.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    response.end(await readFile(page));
  } else {
    response.writeHead(404);
    response.end();
  }
}).listen(port, '127.0.0.1', () => console.log(`Listening on http://127.0.0.1:${port}`));
