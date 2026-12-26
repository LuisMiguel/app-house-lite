import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

type JsonValue = string | JsonObject;
interface JsonObject {
  [key: string]: JsonValue;
}

const LANGUAGES = ['es', 'en'] as const;
const FEATURES = ['errors', 'menu', 'layout', 'shared'] as const;
const FALLBACK_CODES = ['UNKNOWN_CODE', 'NETWORK_ERROR', 'SERVER_ERROR'] as const;

function readTranslation(lang: (typeof LANGUAGES)[number], feature: string): JsonObject {
  const file = resolve(process.cwd(), 'public', 'i18n', lang, `${feature}.json`);
  return JSON.parse(readFileSync(file, 'utf8')) as JsonObject;
}

function extractDocumentedErrorCodes(): string[] {
  const docPath = resolve(process.cwd(), '..', 'docs', 'api', 'error-codes.md');
  const content = readFileSync(docPath, 'utf8');
  const codes = new Set<string>();

  for (const line of content.split('\n')) {
    const match = /^\|\s*`([A-Z][A-Z0-9_]*)`\s*\|/.exec(line);
    const code = match?.[1];
    if (code !== undefined) {
      codes.add(code);
    }
  }

  return [...codes];
}

function flattenKeys(value: JsonObject, prefix = ''): string[] {
  const keys: string[] = [];

  for (const [key, child] of Object.entries(value)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (typeof child === 'string') {
      keys.push(path);
    } else {
      keys.push(...flattenKeys(child, path));
    }
  }

  return keys.sort();
}

function getErrorTranslation(translation: JsonObject, code: string): string | undefined {
  const errors = translation['errors'];
  if (errors === undefined || typeof errors === 'string') {
    return undefined;
  }
  const value = errors[code];
  return typeof value === 'string' ? value : undefined;
}

describe('translation catalog', () => {
  it('extracts all error codes from the documented tables', () => {
    const codes = extractDocumentedErrorCodes();

    expect(codes).toEqual(
      expect.arrayContaining([
        'VALIDATION_ERROR',
        'CSRF_TOKEN_INVALID',
        'OPTIMISTIC_LOCK_CONFLICT',
        'REQUIRED',
        'ATTACHMENT_DOWNLOAD_FAILED',
        'MAIL_ACCOUNT_EMAIL_DUPLICATED',
      ]),
    );
    expect(codes.length).toBeGreaterThan(40);
  });

  it('translates every documented error code in both languages', () => {
    const codes = extractDocumentedErrorCodes();

    for (const lang of LANGUAGES) {
      const errors = readTranslation(lang, 'errors');
      for (const code of [...codes, ...FALLBACK_CODES]) {
        const value = getErrorTranslation(errors, code);
        expect(value, `errors.${code} in ${lang}`).toBeTruthy();
      }
    }
  });

  it('keeps the same key structure in Spanish and English for every feature file', () => {
    for (const feature of FEATURES) {
      const es = readTranslation('es', feature);
      const en = readTranslation('en', feature);

      expect(Object.keys(es)).toContain(feature);
      expect(flattenKeys(es)).toEqual(flattenKeys(en));
    }
  });
});
