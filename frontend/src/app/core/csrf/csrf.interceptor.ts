import { DOCUMENT } from '@angular/common';
import {
  HttpErrorResponse,
  HttpEvent,
  HttpHandlerFn,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';

import { NotificationService } from '../errors/notification.service';
import { SKIP_CSRF_INTERCEPTOR } from './csrf-context';
import { CSRF_HEADER_NAME, CsrfTokenService } from './csrf-token.service';

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);
const API_V1_PREFIX = '/api/v1/';
const CSRF_ERROR_CODE = 'CSRF_TOKEN_INVALID';

function parseSameOriginPath(url: string, document: Document): string | null {
  try {
    const base = new URL(document.baseURI);
    const parsed = new URL(url, base);
    return parsed.origin === base.origin ? parsed.pathname : null;
  } catch {
    return null;
  }
}

function isApiV1Mutation(request: HttpRequest<unknown>, document: Document): boolean {
  if (!MUTATING_METHODS.has(request.method.toUpperCase())) {
    return false;
  }
  const pathname = parseSameOriginPath(request.url, document);
  return pathname !== null && pathname.startsWith(API_V1_PREFIX);
}

function extractErrorCode(error: unknown): string | null {
  if (!(error instanceof HttpErrorResponse) || typeof error.error !== 'object' || error.error === null) {
    return null;
  }
  const code: unknown = (error.error as { code?: unknown }).code;
  return typeof code === 'string' ? code : null;
}

function isCsrfTokenInvalid(error: unknown): boolean {
  return (
    error instanceof HttpErrorResponse &&
    error.status === 403 &&
    extractErrorCode(error) === CSRF_ERROR_CODE
  );
}

export const csrfInterceptor: HttpInterceptorFn = (
  request: HttpRequest<unknown>,
  next: HttpHandlerFn,
): Observable<HttpEvent<unknown>> => {
  const document = inject(DOCUMENT);
  const csrfTokenService = inject(CsrfTokenService);
  const notifications = inject(NotificationService);

  if (request.context.get(SKIP_CSRF_INTERCEPTOR)) {
    return next(request);
  }

  let outgoing = request;
  if (isApiV1Mutation(request, document)) {
    const token = csrfTokenService.getToken();
    if (token !== null && !request.headers.has(CSRF_HEADER_NAME)) {
      outgoing = request.clone({
        headers: request.headers.set(CSRF_HEADER_NAME, token),
      });
    }
  }

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (isCsrfTokenInvalid(error)) {
        csrfTokenService.refresh().subscribe({ error: () => undefined });
        notifications.showErrorCode(CSRF_ERROR_CODE);
      }
      return throwError(() => error);
    }),
  );
};
