import type { HttpErrorResponse } from '@angular/common/http';

import type { ErrorResponse } from '../api/generated/models/error-response';

function parseJsonObject(raw: string): ErrorResponse | null {
  try {
    const parsed: unknown = JSON.parse(raw);
    return typeof parsed === 'object' && parsed !== null && !Array.isArray(parsed)
      ? (parsed as ErrorResponse)
      : null;
  } catch {
    return null;
  }
}

export function isBlobPayload(value: unknown): value is Blob {
  return typeof Blob !== 'undefined' && value instanceof Blob;
}

function readBlobText(blob: Blob): Promise<string> {
  if (typeof blob.text === 'function') {
    return blob.text();
  }
  return new Promise<string>((resolve, reject) => {
    if (typeof FileReader === 'undefined') {
      reject(new Error('Blob text reading is not available'));
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      resolve(typeof reader.result === 'string' ? reader.result : '');
    };
    reader.onerror = () => {
      reject(reader.error ?? new Error('Blob text reading failed'));
    };
    reader.readAsText(blob);
  });
}

async function readBlobBody(blob: Blob): Promise<ErrorResponse | null> {
  try {
    return parseJsonObject(await readBlobText(blob));
  } catch {
    return null;
  }
}

export function readErrorBodySync(error: HttpErrorResponse): ErrorResponse | null {
  const payload: unknown = error.error;
  if (typeof payload === 'string') {
    return parseJsonObject(payload);
  }
  if (isBlobPayload(payload) || Array.isArray(payload)) {
    return null;
  }
  return typeof payload === 'object' && payload !== null ? (payload as ErrorResponse) : null;
}

export async function readErrorBody(error: HttpErrorResponse): Promise<ErrorResponse | null> {
  const payload: unknown = error.error;
  if (isBlobPayload(payload)) {
    return readBlobBody(payload);
  }
  return readErrorBodySync(error);
}
