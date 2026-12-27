import { HttpErrorResponse } from '@angular/common/http';

const CSRF_ERROR_CODE = 'CSRF_TOKEN_INVALID';

export function shouldCloseDialogOnError(error: unknown): boolean {
  if (!(error instanceof HttpErrorResponse)) {
    return false;
  }
  if (error.status === 401 || error.status === 404) {
    return true;
  }
  if (error.status === 403) {
    const payload: unknown = error.error;
    const code =
      typeof payload === 'object' && payload !== null
        ? (payload as { code?: unknown }).code
        : undefined;
    return code !== CSRF_ERROR_CODE;
  }
  return false;
}
