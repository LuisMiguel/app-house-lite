import {
  clearReturnUrl,
  consumeReturnUrl,
  MAX_RETURN_URL_LENGTH,
  RETURN_URL_STORAGE_KEY,
  sanitizeReturnUrl,
  saveReturnUrl,
} from './return-url';

const BASE = 'https://app.example/';

describe('return-url', () => {
  beforeEach(() => {
    sessionStorage.clear();
  });

  afterEach(() => {
    sessionStorage.clear();
    vi.restoreAllMocks();
  });

  it('accepts an internal path with query', () => {
    expect(sanitizeReturnUrl('/users?page=2&search=ana', BASE)).toBe('/users?page=2&search=ana');
  });

  it('accepts the root path and strips fragments so only path and query remain', () => {
    expect(sanitizeReturnUrl('/', BASE)).toBe('/');
    expect(sanitizeReturnUrl('/users?page=2#section', BASE)).toBe('/users?page=2');
  });

  it('rejects empty, non-string and overlong values with a 512 character limit', () => {
    const exact = `/${'a'.repeat(MAX_RETURN_URL_LENGTH - 1)}`;
    const tooLong = `/${'a'.repeat(MAX_RETURN_URL_LENGTH)}`;

    expect(exact).toHaveLength(MAX_RETURN_URL_LENGTH);
    expect(sanitizeReturnUrl(exact, BASE)).toBe(exact);
    expect(sanitizeReturnUrl(tooLong, BASE)).toBeNull();
    expect(sanitizeReturnUrl('', BASE)).toBeNull();
    expect(sanitizeReturnUrl(null, BASE)).toBeNull();
    expect(sanitizeReturnUrl(undefined, BASE)).toBeNull();
  });

  it('rejects absolute URLs, protocol-relative and scheme values', () => {
    expect(sanitizeReturnUrl('https://evil.example/users', BASE)).toBeNull();
    expect(sanitizeReturnUrl('//evil.example/users', BASE)).toBeNull();
    expect(sanitizeReturnUrl('users', BASE)).toBeNull();
    expect(sanitizeReturnUrl('javascript:alert(1)', BASE)).toBeNull();
    expect(sanitizeReturnUrl('https://app.example/users', BASE)).toBeNull();
  });

  it('rejects backslashes and control characters', () => {
    expect(sanitizeReturnUrl('/\\evil.example', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/users\\..\\admin', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/users\nnext', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/users\u0000', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/users\u007f', BASE)).toBeNull();
  });

  it('rejects login, forbidden and not-found pages', () => {
    expect(sanitizeReturnUrl('/login', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/login?error=PENDING', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/login/extra', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/forbidden', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/forbidden?code=FORBIDDEN', BASE)).toBeNull();
    expect(sanitizeReturnUrl('/not-found', BASE)).toBeNull();
  });

  it('rejects an invalid base URL', () => {
    expect(sanitizeReturnUrl('/users', 'not a url')).toBeNull();
  });

  it('saves only sanitized internal URLs and removes a previous pending return otherwise', () => {
    saveReturnUrl('/users?page=2', BASE);
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBe('/users?page=2');

    saveReturnUrl('//evil.example/users', BASE);
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
  });

  it('consumes the pending return once and clears it', () => {
    saveReturnUrl('/users?page=2', BASE);

    expect(consumeReturnUrl(BASE)).toBe('/users?page=2');
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
    expect(consumeReturnUrl(BASE)).toBeNull();
  });

  it('discards a tampered stored value on consume', () => {
    sessionStorage.setItem(RETURN_URL_STORAGE_KEY, '//evil.example/users');

    expect(consumeReturnUrl(BASE)).toBeNull();
    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
  });

  it('clears the pending return explicitly', () => {
    saveReturnUrl('/users', BASE);

    clearReturnUrl();

    expect(sessionStorage.getItem(RETURN_URL_STORAGE_KEY)).toBeNull();
  });

  it('uses the current document origin by default', () => {
    saveReturnUrl('/users?page=2');

    expect(consumeReturnUrl()).toBe('/users?page=2');
  });

  it('does not throw when sessionStorage is unavailable', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('denied');
    });
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('denied');
    });
    vi.spyOn(Storage.prototype, 'removeItem').mockImplementation(() => {
      throw new Error('denied');
    });

    expect(() => saveReturnUrl('/users', BASE)).not.toThrow();
    expect(consumeReturnUrl(BASE)).toBeNull();
    expect(() => clearReturnUrl()).not.toThrow();
  });
});
