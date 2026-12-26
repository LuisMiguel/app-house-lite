import { type Location } from '@angular/common';

import { resolveErrorCode } from './error-code';

function locationWithState(state: unknown): Location {
  return { getState: () => state } as unknown as Location;
}

describe('resolveErrorCode', () => {
  it('returns the state code when present', () => {
    expect(resolveErrorCode(locationWithState({ code: 'ROLE_EXCEEDS_OWN' }), 'FORBIDDEN')).toBe(
      'ROLE_EXCEEDS_OWN',
    );
  });

  it('trims the state code', () => {
    expect(resolveErrorCode(locationWithState({ code: ' FORBIDDEN ' }), 'FALLBACK')).toBe(
      'FORBIDDEN',
    );
  });

  it('falls back for missing, empty or non-string codes', () => {
    expect(resolveErrorCode(locationWithState(null), 'FALLBACK')).toBe('FALLBACK');
    expect(resolveErrorCode(locationWithState('text'), 'FALLBACK')).toBe('FALLBACK');
    expect(resolveErrorCode(locationWithState({ code: '   ' }), 'FALLBACK')).toBe('FALLBACK');
    expect(resolveErrorCode(locationWithState({ code: 42 }), 'FALLBACK')).toBe('FALLBACK');
    expect(resolveErrorCode(locationWithState({}), 'FALLBACK')).toBe('FALLBACK');
  });
});
