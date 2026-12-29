#!/usr/bin/env node
import { spawnSync } from 'node:child_process';
import { mkdtempSync, readdirSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, relative, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const scriptDir = dirname(fileURLToPath(import.meta.url));
const frontendDir = resolve(scriptDir, '..');
const configFile = 'ng-openapi-gen.json';
const inputFile = '../docs/api/openapi.json';
const generatedDir = join(frontendDir, 'src', 'app', 'core', 'api', 'generated');
const generatorBin = join(frontendDir, 'node_modules', '.bin', 'ng-openapi-gen');

function listFiles(root) {
  const files = [];
  const visit = (dir) => {
    for (const entry of readdirSync(dir, { withFileTypes: true })) {
      const absolute = join(dir, entry.name);
      if (entry.isDirectory()) {
        visit(absolute);
      } else {
        files.push(relative(root, absolute).split(sep).join('/'));
      }
    }
  };
  visit(root);
  return files.sort();
}

function readNormalized(file) {
  return readFileSync(file, 'utf8').replace(/\r\n?/g, '\n');
}

function reportFileDiff(expectedText, actualText, label) {
  const expectedLines = expectedText.split('\n');
  const actualLines = actualText.split('\n');
  const max = Math.max(expectedLines.length, actualLines.length);
  let printed = 0;
  let differences = 0;
  for (let index = 0; index < max; index += 1) {
    const expected = expectedLines[index];
    const actual = actualLines[index];
    if (expected === actual) {
      continue;
    }
    differences += 1;
    if (printed < 30) {
      if (expected !== undefined) {
        console.error(`  ${label}:${index + 1} - ${expected.slice(0, 200)}`);
      }
      if (actual !== undefined) {
        console.error(`  ${label}:${index + 1} + ${actual.slice(0, 200)}`);
      }
      printed += 1;
    }
  }
  if (differences > printed) {
    console.error(`  ... y ${differences - printed} lineas diferentes mas`);
  }
}

function main() {
  let tempDir;
  try {
    tempDir = mkdtempSync(join(tmpdir(), 'openapi-client-check-'));
    const result = spawnSync(
      generatorBin,
      ['--config', configFile, '--input', inputFile, '--output', tempDir],
      { cwd: frontendDir, encoding: 'utf8' },
    );
    if (result.error) {
      console.error(`ERROR ejecutando ng-openapi-gen: ${result.error.message}`);
      return 2;
    }
    if (result.status !== 0) {
      console.error('ERROR generando el cliente OpenAPI en el directorio temporal.');
      if (result.stdout) {
        console.error(result.stdout.trim());
      }
      if (result.stderr) {
        console.error(result.stderr.trim());
      }
      return 2;
    }

    const expected = listFiles(tempDir);
    const actual = listFiles(generatedDir);
    const expectedSet = new Set(expected);
    const actualSet = new Set(actual);
    const allFiles = [...new Set([...expected, ...actual])].sort();
    let matches = true;

    for (const file of allFiles) {
      if (!actualSet.has(file)) {
        console.error(`FALTA en ${relative(frontendDir, generatedDir)}: ${file}`);
        matches = false;
        continue;
      }
      if (!expectedSet.has(file)) {
        console.error(`SOBRA en ${relative(frontendDir, generatedDir)}: ${file}`);
        matches = false;
        continue;
      }
      const expectedText = readNormalized(join(tempDir, file));
      const actualText = readNormalized(join(generatedDir, file));
      if (expectedText !== actualText) {
        console.error(`DIFERENTE: ${relative(frontendDir, generatedDir)}/${file}`);
        reportFileDiff(expectedText, actualText, file);
        matches = false;
      }
    }

    if (!matches) {
      console.error(
        'El cliente generado no coincide con docs/api/openapi.json; ejecuta `npm run api:generate`.',
      );
      return 1;
    }
    process.stdout.write(
      `OK: cliente OpenAPI sincronizado con docs/api/openapi.json (${expected.length} ficheros).\n`,
    );
    return 0;
  } catch (error) {
    console.error(`ERROR comprobando el cliente OpenAPI: ${error instanceof Error ? error.message : String(error)}`);
    return 2;
  } finally {
    if (tempDir) {
      rmSync(tempDir, { recursive: true, force: true });
    }
  }
}

process.exitCode = main();
