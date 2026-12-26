import { readFileSync } from 'node:fs';
import { parse } from 'yaml';
import { findBreakingChanges } from './compare.ts';
import type { OpenApi } from './openapi.ts';

const BREAKING = 1;
const BAD_INPUT = 2;

function main(paths: string[]): number {
  if (paths.length !== 2) {
    console.error('Usage: node src/cli.ts <old OpenAPI file> <new OpenAPI file>');
    return BAD_INPUT;
  }

  let changes;
  try {
    const [before, after] = paths.map(read);
    changes = findBreakingChanges(before, after);
  } catch (error) {
    console.error((error as Error).message);
    return BAD_INPUT;
  }

  if (!changes.length) {
    console.log('No breaking changes.');
    return 0;
  }
  console.log(`Breaking changes: ${changes.length}\n`);
  for (const { endpoint, message } of changes) console.log(`- ${endpoint}: ${message}`);
  return BREAKING;
}

function read(path: string): OpenApi {
  let document;
  try {
    document = parse(readFileSync(path, 'utf8')); // JSON is valid YAML, so this reads both
  } catch (error) {
    throw new Error(`Cannot read ${path}: ${(error as Error).message}`);
  }
  if (!String(document?.openapi ?? '').startsWith('3.')) throw new Error(`${path} is not an OpenAPI 3 file`);
  return document;
}

process.exitCode = main(process.argv.slice(2));
