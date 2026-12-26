import { Location } from '@angular/common';

export function resolveErrorCode(location: Location, fallbackCode: string): string {
  const state: unknown = location.getState();
  if (typeof state === 'object' && state !== null) {
    const code = (state as { code?: unknown }).code;
    if (typeof code === 'string' && code.trim().length > 0) {
      return code.trim();
    }
  }
  return fallbackCode;
}
