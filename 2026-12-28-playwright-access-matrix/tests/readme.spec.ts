import { expect, test } from '@playwright/test';
import { readme } from '../src/readme.ts';

test('the README shows the current matrix', () => {
  const { current, expected } = readme();
  expect(current, 'run "npm run readme" to update it').toBe(expected);
});
