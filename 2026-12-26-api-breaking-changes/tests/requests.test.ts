import assert from 'node:assert/strict';
import { test } from 'node:test';
import { findBreakingChanges } from '../src/compare.ts';
import type { OpenApi, Parameter, Schema } from '../src/openapi.ts';

const withParameters = (...parameters: Parameter[]): OpenApi => ({
  openapi: '3.1.0',
  paths: { '/users/{id}': { get: { parameters } } },
});

const withBody = (schema: Schema, required = true): OpenApi => ({
  openapi: '3.1.0',
  paths: { '/users': { post: { requestBody: { required, content: { 'application/json': { schema } } } } } },
});

const messages = (before: OpenApi, after: OpenApi) => findBreakingChanges(before, after).map(({ message }) => message);

const string: Schema = { type: 'string' };
const page: Parameter = { in: 'query', name: 'page', schema: { type: 'integer' } };

test('reports a new required parameter, but not a new optional one', () => {
  assert.deepEqual(messages(withParameters(), withParameters(page)), []);
  assert.deepEqual(messages(withParameters(), withParameters({ ...page, required: true })), [
    'query parameter page is now required',
  ]);
});

test('reports an optional parameter that became required', () => {
  assert.deepEqual(messages(withParameters(page), withParameters({ ...page, required: true })), [
    'query parameter page is now required',
  ]);
});

test('reads parameters that are shared by a whole path', () => {
  const after = withParameters();
  after.paths!['/users/{id}'].parameters = [{ in: 'header', name: 'X-Tenant', required: true }];
  assert.deepEqual(messages(withParameters(), after), ['header parameter X-Tenant is now required']);
});

test('compares path parameters even when they are renamed', () => {
  const before: OpenApi = {
    openapi: '3.1.0',
    paths: { '/users/{id}': { get: { parameters: [{ in: 'path', name: 'id', required: true, schema: string }] } } },
  };
  const after: OpenApi = {
    openapi: '3.1.0',
    paths: { '/users/{key}': { get: { parameters: [{ in: 'path', name: 'key', required: true, schema: { type: 'integer' } }] } } },
  };
  assert.deepEqual(messages(before, after), ['path parameter key changed type from string to integer']);
});

test('allows a request type to accept more, but not less', () => {
  const integer = withParameters(page);
  const number = withParameters({ ...page, schema: { type: 'number' } });
  assert.deepEqual(messages(integer, number), []);
  assert.deepEqual(messages(number, integer), ['query parameter page changed type from number to integer']);
});

test('reports new required body fields at any depth', () => {
  const before = withBody({ type: 'object', properties: { address: { type: 'object', properties: { city: string } } } });
  const after = withBody({
    type: 'object',
    required: ['email'],
    properties: { email: string, address: { type: 'object', required: ['city'], properties: { city: string } } },
  });
  assert.deepEqual(messages(before, after), [
    'request body field email is now required',
    'request body field address.city is now required',
  ]);
});

test('reports changed types inside arrays', () => {
  const tags = (items: Schema) => withBody({ type: 'object', properties: { tags: { type: 'array', items } } });
  assert.deepEqual(messages(tags(string), tags({ type: 'integer' })), [
    'request body field tags[] changed type from string to integer',
  ]);
});

test('reports a field that no longer accepts null', () => {
  const name = (schema: Schema) => withBody({ type: 'object', properties: { name: schema } });
  const expected = ['request body field name changed type from string or null to string'];
  assert.deepEqual(messages(name({ type: ['string', 'null'] }), name(string)), expected);
  assert.deepEqual(messages(name({ type: 'string', nullable: true }), name(string)), expected);
});

test('reports values removed from an enum, but not added ones', () => {
  const role = (...values: string[]) => withBody({ type: 'object', properties: { role: { type: 'string', enum: values } } });
  assert.deepEqual(messages(role('admin', 'user'), role('admin', 'guest')), [
    'request body field role no longer accepts "user"',
  ]);
});

test('reports a body that became required', () => {
  assert.deepEqual(messages(withBody(string, false), withBody(string, true)), ['request body is now required']);
});

test('follows references, including schemas that contain themselves', () => {
  const spec = (required: string[]): OpenApi => ({
    ...withBody({ $ref: '#/components/schemas/Category' }),
    components: {
      schemas: {
        Category: { type: 'object', required, properties: { name: string, parent: { $ref: '#/components/schemas/Category' } } },
      },
    },
  });
  assert.deepEqual(messages(spec([]), spec(['name'])), ['request body field name is now required']);
});
