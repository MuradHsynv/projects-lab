import { readFileSync, writeFileSync } from 'node:fs';
import { accessMatrix, type Access } from './access.ts';

const file = new URL('../README.md', import.meta.url);
const table = /(<!-- matrix -->\n)[\s\S]*?(\n<!-- \/matrix -->)/;
const words = (access: Access) => (access === 'own' ? 'Own articles' : access ? 'Yes' : 'No');

/** The README as it is, and as it should be with the current matrix. */
export function readme() {
  const current = readFileSync(file, 'utf8');
  if (!table.test(current)) throw new Error('README.md has no <!-- matrix --> section');
  const rows = Object.entries(accessMatrix).map(([endpoint, { viewer, editor, admin }]) =>
    `| \`${endpoint}\` | ${words(viewer)} | ${words(editor)} | ${words(admin)} |`);
  const matrix = ['| Endpoint | Viewer | Editor | Admin |', '|---|---|---|---|', ...rows].join('\n');
  return { current, expected: current.replace(table, (_, start, end) => start + matrix + end) };
}

if (import.meta.main) writeFileSync(file, readme().expected);
