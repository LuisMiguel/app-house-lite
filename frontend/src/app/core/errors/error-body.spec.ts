import { HttpErrorResponse } from '@angular/common/http';

import { readErrorBody } from './error-body';

function responseWith(error: unknown): HttpErrorResponse {
  return new HttpErrorResponse({ error, status: 500, statusText: 'Error' });
}

describe('readErrorBody', () => {
  it('parses a JSON string body', async () => {
    const body = { status: 504, code: 'ATTACHMENT_DOWNLOAD_TIMEOUT' };

    await expect(readErrorBody(responseWith(JSON.stringify(body)))).resolves.toEqual(body);
  });

  it('returns null for a non-JSON or non-object string body', async () => {
    await expect(readErrorBody(responseWith('not json'))).resolves.toBeNull();
    await expect(readErrorBody(responseWith('"text"'))).resolves.toBeNull();
    await expect(readErrorBody(responseWith('[1,2,3]'))).resolves.toBeNull();
  });

  it('returns an already parsed object body', async () => {
    const body = { code: 'MAIL_ACCOUNT_NOT_AVAILABLE' };

    await expect(readErrorBody(responseWith(body))).resolves.toBe(body);
  });

  it('returns null for null, primitive or array bodies', async () => {
    await expect(readErrorBody(responseWith(null))).resolves.toBeNull();
    await expect(readErrorBody(responseWith(42))).resolves.toBeNull();
    await expect(readErrorBody(responseWith([1, 2]))).resolves.toBeNull();
  });

  it('reads and parses a JSON Blob body', async () => {
    const body = { status: 409, code: 'MAIL_ACCOUNT_NOT_AVAILABLE' };
    const blob = new Blob([JSON.stringify(body)], { type: 'application/json' });

    await expect(readErrorBody(responseWith(blob))).resolves.toEqual(body);
  });

  it('returns null when the Blob content is not JSON', async () => {
    const blob = new Blob(['not json'], { type: 'text/plain' });

    await expect(readErrorBody(responseWith(blob))).resolves.toBeNull();
  });

  it('returns null when reading the Blob fails', async () => {
    const blob = new Blob(['{}']);
    Object.defineProperty(blob, 'text', {
      value: () => Promise.reject(new Error('read failed')),
    });

    await expect(readErrorBody(responseWith(blob))).resolves.toBeNull();
  });
});
