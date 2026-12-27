import { DOCUMENT } from '@angular/common';
import { TestBed } from '@angular/core/testing';

import { ExternalNavigator, isAbsoluteHttpsUrl } from './external-navigator.service';

describe('ExternalNavigator', () => {
  let navigator: ExternalNavigator;
  let assign: ReturnType<typeof vi.fn>;
  let documentMock: { defaultView: { location: { assign: ReturnType<typeof vi.fn> } } | null };

  beforeEach(() => {
    assign = vi.fn();
    documentMock = { defaultView: { location: { assign } } };
    TestBed.configureTestingModule({
      providers: [{ provide: DOCUMENT, useValue: documentMock }],
    });
    navigator = TestBed.inject(ExternalNavigator);
  });

  it('navigates to an absolute https URL', () => {
    const url = 'https://accounts.google.com/o/oauth2/v2/auth?state=abc';

    expect(navigator.navigate(url)).toBe(true);
    expect(assign).toHaveBeenCalledWith(url);
  });

  it.each([
    null,
    undefined,
    '',
    '   ',
    '/relative/path',
    'http://accounts.google.com/o/oauth2/v2/auth',
    'javascript:alert(1)',
    'data:text/html,<p>x</p>',
    ' https://accounts.google.com/o/oauth2/v2/auth',
    'https://',
    'not a url',
  ])('rejects unsafe or non-absolute https URL %j without navigating', (url) => {
    expect(navigator.navigate(url)).toBe(false);
    expect(assign).not.toHaveBeenCalled();
  });

  it('returns false when there is no browser view to navigate', () => {
    documentMock.defaultView = null;

    expect(navigator.navigate('https://accounts.google.com/o/oauth2/v2/auth')).toBe(false);
    expect(assign).not.toHaveBeenCalled();
  });

  it('validates absolute https URLs with isAbsoluteHttpsUrl', () => {
    expect(isAbsoluteHttpsUrl('https://example.com')).toBe(true);
    expect(isAbsoluteHttpsUrl('http://example.com')).toBe(false);
    expect(isAbsoluteHttpsUrl('/path')).toBe(false);
    expect(isAbsoluteHttpsUrl(42)).toBe(false);
  });
});
