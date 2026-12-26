import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';

const run = (...args: string[]) => {
  const { status, stdout, stderr } = spawnSync(process.execPath, ['src/cli.ts', ...args], { encoding: 'utf8' });
  return { status, stdout, stderr };
};
const file = (name: string, text: string) => {
  const path = join(mkdtempSync(join(tmpdir(), 'api-')), name);
  writeFileSync(path, text);
  return path;
};

test('prints the breaking changes shown in the README and exits with 1', () => {
  const { status, stdout } = run('samples/v1.yaml', 'samples/v2.yaml');
  assert.equal(status, 1);
  assert.ok(readFileSync('README.md', 'utf8').includes(stdout), stdout);
});

test('exits with 0 when nothing breaks', () => {
  const { status, stdout } = run('samples/v1.yaml', 'samples/v1.yaml');
  assert.equal(status, 0);
  assert.equal(stdout, 'No breaking changes.\n');
});

test('reads JSON files too', () => {
  const spec = file('api.json', JSON.stringify({ openapi: '3.0.3', paths: {} }));
  assert.equal(run(spec, spec).status, 0);
});

test('explains how to use it when a file is missing from the command', () => {
  const { status, stderr } = run('samples/v1.yaml');
  assert.equal(status, 2);
  assert.match(stderr, /^Usage:/);
});

test('exits with 2 and names the file that cannot be used', () => {
  for (const [path, problem] of [
    ['missing.yaml', /missing\.yaml.*no such file/i],
    [file('broken.yaml', 'openapi: [3.1.0'), /broken\.yaml/],
    [file('other.yaml', 'swagger: "2.0"'), /other\.yaml.*not an OpenAPI 3 file/],
  ] as const) {
    const { status, stderr } = run('samples/v1.yaml', path);
    assert.equal(status, 2);
    assert.match(stderr, problem);
  }
});
