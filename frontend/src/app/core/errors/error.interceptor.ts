import { DOCUMENT } from '@angular/common';
import {
  HttpErrorResponse,
  HttpEvent,
  HttpHandlerFn,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, Observable, throwError } from 'rxjs';

import { SessionService } from '../auth-session/session.service';
import type { ErrorResponse, FieldErrorDetail } from '../api/generated/models';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import {
  FIELD_ERRORS_CONTROL,
  OPTIMISTIC_LOCK_RELOAD,
  SILENCED_ERROR_CODES,
  SKIP_ERROR_INTERCEPTOR,
} from './error-context';
import { NotificationService } from './notification.service';
import { ServerFieldErrorsService } from './server-field-errors.service';

const CSRF_ERROR_CODE = 'CSRF_TOKEN_INVALID';
const VALIDATION_ERROR_CODE = 'VALIDATION_ERROR';
const OPTIMISTIC_LOCK_ERROR_CODE = 'OPTIMISTIC_LOCK_CONFLICT';

function parseJsonObject(raw: string): ErrorResponse | null {
  try {
    const parsed: unknown = JSON.parse(raw);
    return typeof parsed === 'object' && parsed !== null ? (parsed as ErrorResponse) : null;
  } catch {
    return null;
  }
}

function extractBody(error: HttpErrorResponse): ErrorResponse | null {
  const payload: unknown = error.error;
  if (typeof payload === 'string') {
    return parseJsonObject(payload);
  }
  return typeof payload === 'object' && payload !== null ? (payload as ErrorResponse) : null;
}

function extractCode(body: ErrorResponse | null): string | null {
  const code = body?.code;
  return typeof code === 'string' && code.length > 0 ? code : null;
}

function extractFieldErrors(body: ErrorResponse | null): FieldErrorDetail[] {
  const fieldErrors: unknown = body?.fieldErrors;
  if (!Array.isArray(fieldErrors)) {
    return [];
  }
  return fieldErrors.filter(
    (item): item is FieldErrorDetail => typeof item === 'object' && item !== null,
  );
}

function navigateToErrorPage(router: Router, path: string, code: string): void {
  void router.navigate([path], { state: { code } });
}

function isSilenced(request: HttpRequest<unknown>, code: string | null): boolean {
  if (code === null) {
    return false;
  }
  return request.context.get(SILENCED_ERROR_CODES).includes(code);
}

export const errorInterceptor: HttpInterceptorFn = (
  request: HttpRequest<unknown>,
  next: HttpHandlerFn,
): Observable<HttpEvent<unknown>> => {
  const notifications = inject(NotificationService);
  const session = inject(SessionService);
  const router = inject(Router);
  const fieldErrorsService = inject(ServerFieldErrorsService);
  const confirmDialog = inject(ConfirmDialogService);
  const document = inject(DOCUMENT);

  if (request.context.get(SKIP_ERROR_INTERCEPTOR)) {
    return next(request);
  }

  return next(request).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse)) {
        notifications.showErrorKey('errors.UNKNOWN_CODE');
        return throwError(() => error);
      }

      const body = extractBody(error);
      const code = extractCode(body);

      if (error.status === 0) {
        notifications.showErrorKey('errors.NETWORK_ERROR');
      } else if (error.status === 401) {
        session.handleUnauthorized();
      } else if (error.status === 403) {
        if (code !== CSRF_ERROR_CODE) {
          navigateToErrorPage(router, '/forbidden', code ?? 'FORBIDDEN');
        }
      } else if (error.status === 404) {
        navigateToErrorPage(router, '/not-found', code ?? 'RESOURCE_NOT_FOUND');
      } else if (error.status === 400) {
        const fieldErrors = extractFieldErrors(body);
        if (code === VALIDATION_ERROR_CODE && fieldErrors.length > 0) {
          const control = request.context.get(FIELD_ERRORS_CONTROL);
          if (control) {
            fieldErrorsService.apply(control, fieldErrors);
          } else {
            notifications.showErrorKey('errors.VALIDATION_ERROR');
          }
        } else if (!isSilenced(request, code)) {
          notifications.showErrorCode(code);
        }
      } else if (error.status === 409 && code === OPTIMISTIC_LOCK_ERROR_CODE) {
        confirmDialog
          .confirm({
            titleKey: 'shared.dialog.conflictTitle',
            messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
            confirmKey: 'shared.actions.reload',
            cancelKey: 'shared.actions.cancel',
            confirmTone: 'warn',
          })
          .subscribe((confirmed) => {
            if (!confirmed) {
              return;
            }
            const reload = request.context.get(OPTIMISTIC_LOCK_RELOAD);
            if (reload) {
              reload();
            } else {
              document.defaultView?.location.reload();
            }
          });
      } else if (error.status >= 500) {
        notifications.showErrorKey('errors.SERVER_ERROR');
      } else if (!isSilenced(request, code)) {
        notifications.showErrorCode(code);
      }

      return throwError(() => error);
    }),
  );
};
