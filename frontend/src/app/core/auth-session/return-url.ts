export const RETURN_URL_STORAGE_KEY = 'app-house-lite.return-url';
export const MAX_RETURN_URL_LENGTH = 512;

const CONTROL_CHARACTERS = /[\u0000-\u001f\u007f-\u009f]/;
const PUBLIC_PATHS: readonly string[] = ['/login', '/forbidden', '/not-found'];

function defaultBaseUri(): string {
  return document.baseURI;
}

function isPublicPath(pathname: string): boolean {
  return PUBLIC_PATHS.some(
    (publicPath) => pathname === publicPath || pathname.startsWith(`${publicPath}/`),
  );
}

function readStorage(): string | null {
  try {
    return sessionStorage.getItem(RETURN_URL_STORAGE_KEY);
  } catch {
    return null;
  }
}

function writeStorage(value: string | null): void {
  try {
    if (value === null) {
      sessionStorage.removeItem(RETURN_URL_STORAGE_KEY);
    } else {
      sessionStorage.setItem(RETURN_URL_STORAGE_KEY, value);
    }
  } catch {
    // Storage unavailable: continue without persisting the return URL.
  }
}

function removeStorage(): void {
  try {
    sessionStorage.removeItem(RETURN_URL_STORAGE_KEY);
  } catch {
    // Storage unavailable: nothing to clear.
  }
}

export function sanitizeReturnUrl(
  candidate: string | null | undefined,
  baseUri: string = defaultBaseUri(),
): string | null {
  if (typeof candidate !== 'string') {
    return null;
  }
  if (candidate.length === 0 || candidate.length > MAX_RETURN_URL_LENGTH) {
    return null;
  }
  if (!candidate.startsWith('/') || candidate.startsWith('//')) {
    return null;
  }
  if (candidate.includes('\\') || CONTROL_CHARACTERS.test(candidate)) {
    return null;
  }

  let base: URL;
  try {
    base = new URL(baseUri);
  } catch {
    return null;
  }

  let resolved: URL;
  try {
    resolved = new URL(candidate, base);
  } catch {
    return null;
  }

  if (resolved.origin !== base.origin || isPublicPath(resolved.pathname)) {
    return null;
  }

  return `${resolved.pathname}${resolved.search}`;
}

export function saveReturnUrl(
  candidate: string | null | undefined,
  baseUri: string = defaultBaseUri(),
): void {
  writeStorage(sanitizeReturnUrl(candidate, baseUri));
}

export function consumeReturnUrl(baseUri: string = defaultBaseUri()): string | null {
  const raw = readStorage();
  removeStorage();
  return sanitizeReturnUrl(raw, baseUri);
}

export function clearReturnUrl(): void {
  removeStorage();
}
