import assert from 'node:assert/strict';
import { test } from 'node:test';
import { findBreakingChanges } from '../src/compare.ts';
import type { OpenApi, Operation } from '../src/openapi.ts';

const ok: Operation = { responses: { 200: {} } };
const api = (paths: OpenApi['paths']): OpenApi => ({ openapi: '3.1.0', paths });

test('finds nothing when the API stays the same', () => {
  const spec = api({ '/users': { get: ok } });
  assert.deepEqual(findBreakingChanges(spec, spec), []);
});

test('allows new paths, methods and responses', () => {
  const before = api({ '/users': { get: ok } });
  const after = api({
    '/users': { get: { responses: { 200: {}, 404: {} } }, post: ok },
    '/orders': { get: ok },
  });
  assert.deepEqual(findBreakingChanges(before, after), []);
});

test('reports every method of a removed path', () => {
  const before = api({ '/users': { get: ok, post: ok }, '/orders': { get: ok } });
  const after = api({ '/orders': { get: ok } });
  assert.deepEqual(findBreakingChanges(before, after), [
    { endpoint: 'GET /users', message: 'was removed' },
    { endpoint: 'POST /users', message: 'was removed' },
  ]);
});

test('reports a removed method', () => {
  const before = api({ '/users': { get: ok, delete: ok } });
  const after = api({ '/users': { get: ok } });
  assert.deepEqual(findBreakingChanges(before, after), [{ endpoint: 'DELETE /users', message: 'was removed' }]);
});

test('ignores a renamed path parameter', () => {
  const before = api({ '/users/{id}': { get: ok } });
  const after = api({ '/users/{userId}': { get: ok } });
  assert.deepEqual(findBreakingChanges(before, after), []);
});

test('reports a removed success response, but not a removed error', () => {
  const before = api({ '/users': { post: { responses: { 201: {}, 409: {} } } } });
  const after = api({ '/users': { post: { responses: { 202: {} } } } });
  assert.deepEqual(findBreakingChanges(before, after), [
    { endpoint: 'POST /users', message: 'no longer answers 201' },
  ]);
});

test('ignores the parts of a path that are not methods', () => {
  const before = api({ '/users': { summary: 'Users', parameters: [], get: ok } });
  const after = api({ '/users': { get: ok } });
  assert.deepEqual(findBreakingChanges(before, after), []);
});
