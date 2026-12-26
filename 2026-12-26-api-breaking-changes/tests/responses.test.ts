import assert from 'node:assert/strict';
import { test } from 'node:test';
import { findBreakingChanges } from '../src/compare.ts';
import type { OpenApi, Schema } from '../src/openapi.ts';

const answering = (schema: Schema, status = '200'): OpenApi => ({
  openapi: '3.1.0',
  paths: { '/users': { get: { responses: { [status]: { content: { 'application/json': { schema } } } } } } },
});
const user = (properties: Record<string, Schema>, required: string[] = []) =>
  answering({ type: 'object', properties, required });

const messages = (before: OpenApi, after: OpenApi) => findBreakingChanges(before, after).map(({ message }) => message);

const string: Schema = { type: 'string' };
const integer: Schema = { type: 'integer' };

test('reports a removed response field, but not a new one', () => {
  assert.deepEqual(messages(user({ name: string }), user({ name: string, email: string })), []);
  assert.deepEqual(messages(user({ name: string, email: string }), user({ name: string })), [
    '200 response field email was removed',
  ]);
});

test('reports a field that was always sent and now may be missing', () => {
  assert.deepEqual(messages(user({ name: string }, ['name']), user({ name: string })), [
    '200 response field name may now be missing',
  ]);
});

test('allows a response type to become narrower, but not wider', () => {
  const number: Schema = { type: 'number' };
  assert.deepEqual(messages(user({ age: number }), user({ age: integer })), []);
  assert.deepEqual(messages(user({ age: integer }), user({ age: number })), [
    '200 response field age changed type from integer to number',
  ]);
});

test('reports a field that can now be null', () => {
  assert.deepEqual(messages(user({ name: string }), user({ name: { type: ['string', 'null'] } })), [
    '200 response field name changed type from string to string or null',
  ]);
});

test('reports new enum values that clients do not know yet', () => {
  const status = (...values: string[]) => user({ status: { type: 'string', enum: values } });
  assert.deepEqual(messages(status('active', 'closed'), status('active')), []);
  assert.deepEqual(messages(status('active'), status('active', 'paused')), [
    '200 response field status can now be "paused"',
  ]);
});

test('looks inside lists of objects', () => {
  const list = (properties: Record<string, Schema>) => answering({ type: 'array', items: { type: 'object', properties } });
  assert.deepEqual(messages(list({ id: integer }), list({})), ['200 response field [].id was removed']);
});

test('follows references to shared responses and schemas that contain themselves', () => {
  const spec = (properties: Record<string, Schema>): OpenApi => ({
    openapi: '3.1.0',
    paths: { '/categories': { get: { responses: { 200: { $ref: '#/components/responses/Category' } } } } },
    components: {
      responses: { Category: { content: { 'application/json': { schema: { $ref: '#/components/schemas/Category' } } } } },
      schemas: { Category: { type: 'object', properties: { ...properties, parent: { $ref: '#/components/schemas/Category' } } } },
    },
  });
  assert.deepEqual(messages(spec({ name: string }), spec({})), ['200 response field name was removed']);
});

test('ignores changes to error responses', () => {
  const error = (properties: Record<string, Schema>) => answering({ type: 'object', properties }, '404');
  assert.deepEqual(messages(error({ code: string }), error({})), []);
});
