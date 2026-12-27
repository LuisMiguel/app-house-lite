import { DOCUMENT } from '@angular/common';
import {
  HttpClient,
  HttpContext,
  HttpErrorResponse,
  HttpRequest,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FormControl, FormGroup } from '@angular/forms';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';

import { SessionService } from '../auth-session/session.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { errorInterceptor } from './error.interceptor';
import {
  FIELD_ERRORS_CONTROL,
  OPTIMISTIC_LOCK_RELOAD,
  SILENCED_ERROR_CODES,
  SKIP_ERROR_INTERCEPTOR,
} from './error-context';
import { NotificationService } from './notification.service';

function errorPayload(code: string, extra: Record<string, unknown> = {}) {
  return {
    status: 500,
    code,
    message: 'mensaje interno del backend que no debe mostrarse',
    details: [],
    fieldErrors: [],
    timestamp: '2026-12-26T10:00:00Z',
    path: '/api/v1/test',
    ...extra,
  };
}

describe('errorInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let notifications: {
    showErrorCode: ReturnType<typeof vi.fn>;
    showErrorKey: ReturnType<typeof vi.fn>;
  };
  let session: { handleUnauthorized: ReturnType<typeof vi.fn> };
  let router: { navigate: ReturnType<typeof vi.fn> };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let documentMock: { defaultView: { location: { reload: ReturnType<typeof vi.fn> } } };

  beforeEach(() => {
    notifications = { showErrorCode: vi.fn(), showErrorKey: vi.fn() };
    session = { handleUnauthorized: vi.fn() };
    router = { navigate: vi.fn().mockResolvedValue(true) };
    confirmDialog = { confirm: vi.fn().mockReturnValue(of(false)) };
    documentMock = { defaultView: { location: { reload: vi.fn() } } };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: NotificationService, useValue: notifications },
        { provide: SessionService, useValue: session },
        { provide: Router, useValue: router },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: DOCUMENT, useValue: documentMock as unknown as Document },
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  function sendPost(context?: HttpContext): { error: () => unknown } {
    let capturedError: unknown;
    http
      .post('/api/v1/test', {}, { context })
      .subscribe({ error: (error: unknown) => (capturedError = error) });
    return { error: () => capturedError };
  }

  function flush(
    status: number,
    body: object | string | null,
    statusText = 'Error',
    url = '/api/v1/test',
  ): void {
    httpMock.expectOne(url).flush(body, { status, statusText });
  }

  it('maps 400 VALIDATION_ERROR fieldErrors to the form control in context', () => {
    const form = new FormGroup({
      name: new FormControl(''),
      profile: new FormGroup({ email: new FormControl('') }),
    });
    const context = new HttpContext().set(FIELD_ERRORS_CONTROL, form);
    const { error } = sendPost(context);

    flush(
      400,
      errorPayload('VALIDATION_ERROR', {
        fieldErrors: [
          { field: 'name', code: 'REQUIRED', message: 'must not be blank' },
          { field: 'profile.email', code: 'PATTERN', message: 'must be an email' },
          { field: 'missing', code: 'REQUIRED' },
        ],
      }),
      'Bad Request',
    );

    expect(error()).toBeInstanceOf(HttpErrorResponse);
    expect(form.get('name')?.errors).toMatchObject({ server: { code: 'REQUIRED' } });
    expect(form.get('profile.email')?.errors).toMatchObject({ server: { code: 'PATTERN' } });
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('shows a translated alert for 400 VALIDATION_ERROR without fieldErrors', () => {
    sendPost();
    flush(400, errorPayload('VALIDATION_ERROR'), 'Bad Request');

    expect(notifications.showErrorCode).toHaveBeenCalledWith('VALIDATION_ERROR');
  });

  it('shows a translated alert for VALIDATION_ERROR fieldErrors without a form in context', () => {
    sendPost();
    flush(
      400,
      errorPayload('VALIDATION_ERROR', {
        fieldErrors: [{ field: 'name', code: 'REQUIRED' }],
      }),
      'Bad Request',
    );

    expect(notifications.showErrorKey).toHaveBeenCalledWith('errors.VALIDATION_ERROR');
  });

  it('shows a translated alert for 400 MALFORMED_REQUEST', () => {
    sendPost();
    flush(400, errorPayload('MALFORMED_REQUEST'), 'Bad Request');

    expect(notifications.showErrorCode).toHaveBeenCalledWith('MALFORMED_REQUEST');
  });

  it('delegates 401 to SessionService without an additional message', () => {
    const { error } = sendPost();
    flush(401, errorPayload('UNAUTHENTICATED'), 'Unauthorized');

    expect(error()).toBeInstanceOf(HttpErrorResponse);
    expect(session.handleUnauthorized).toHaveBeenCalledTimes(1);
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('navigates to /forbidden on 403 with the error code in state', () => {
    sendPost();
    flush(403, errorPayload('FORBIDDEN'), 'Forbidden');

    expect(router.navigate).toHaveBeenCalledWith(['/forbidden'], {
      state: { code: 'FORBIDDEN' },
    });
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
  });

  it('uses FORBIDDEN as fallback state code when 403 body has no code', () => {
    sendPost();
    flush(403, 'plain error', 'Forbidden');

    expect(router.navigate).toHaveBeenCalledWith(['/forbidden'], {
      state: { code: 'FORBIDDEN' },
    });
  });

  it('ignores 403 CSRF_TOKEN_INVALID so the CSRF interceptor can handle it', () => {
    const { error } = sendPost();
    flush(403, errorPayload('CSRF_TOKEN_INVALID'), 'Forbidden');

    expect(error()).toBeInstanceOf(HttpErrorResponse);
    expect(router.navigate).not.toHaveBeenCalled();
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('navigates to /not-found on 404 with the error code in state', () => {
    sendPost();
    flush(404, errorPayload('RESOURCE_NOT_FOUND'), 'Not Found');

    expect(router.navigate).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
  });

  it('uses RESOURCE_NOT_FOUND as fallback state code when 404 body has no code', () => {
    sendPost();
    flush(404, {}, 'Not Found');

    expect(router.navigate).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
  });

  it('opens the reload confirm dialog for 409 OPTIMISTIC_LOCK_CONFLICT and runs the context reload', () => {
    const reload = vi.fn();
    confirmDialog.confirm.mockReturnValue(of(true));
    const context = new HttpContext().set(OPTIMISTIC_LOCK_RELOAD, reload);
    sendPost(context);

    flush(409, errorPayload('OPTIMISTIC_LOCK_CONFLICT'), 'Conflict');

    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'shared.dialog.conflictTitle',
      messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
      confirmKey: 'shared.actions.reload',
      cancelKey: 'shared.actions.cancel',
      confirmTone: 'warn',
    });
    expect(reload).toHaveBeenCalledTimes(1);
    expect(documentMock.defaultView.location.reload).not.toHaveBeenCalled();
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
  });

  it('does not reload when the conflict dialog is dismissed', () => {
    const reload = vi.fn();
    confirmDialog.confirm.mockReturnValue(of(false));
    sendPost(new HttpContext().set(OPTIMISTIC_LOCK_RELOAD, reload));

    flush(409, errorPayload('OPTIMISTIC_LOCK_CONFLICT'), 'Conflict');

    expect(reload).not.toHaveBeenCalled();
    expect(documentMock.defaultView.location.reload).not.toHaveBeenCalled();
  });

  it('reloads the view when accepting the conflict dialog without a registered reload', () => {
    confirmDialog.confirm.mockReturnValue(of(true));
    sendPost();

    flush(409, errorPayload('OPTIMISTIC_LOCK_CONFLICT'), 'Conflict');

    expect(documentMock.defaultView.location.reload).toHaveBeenCalledTimes(1);
  });

  it('translates 409 codes other than OPTIMISTIC_LOCK_CONFLICT by code', () => {
    sendPost();
    flush(409, errorPayload('GROUP_NAME_DUPLICATED'), 'Conflict');

    expect(notifications.showErrorCode).toHaveBeenCalledWith('GROUP_NAME_DUPLICATED');
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
    expect(documentMock.defaultView.location.reload).not.toHaveBeenCalled();
  });

  it('extracts the error code from JSON bodies of text responses', () => {
    let capturedError: unknown;
    http
      .delete('/api/v1/groups/2', { responseType: 'text' })
      .subscribe({ error: (error: unknown) => (capturedError = error) });
    httpMock
      .expectOne('/api/v1/groups/2')
      .flush(JSON.stringify(errorPayload('GROUP_HAS_CHILDREN')), {
        status: 409,
        statusText: 'Conflict',
      });

    expect(capturedError).toBeInstanceOf(HttpErrorResponse);
    expect(notifications.showErrorCode).toHaveBeenCalledWith('GROUP_HAS_CHILDREN');
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('forwards unknown codes to NotificationService without using body.message', () => {
    sendPost();
    flush(409, errorPayload('FUTURE_UNKNOWN_CODE'), 'Conflict');

    expect(notifications.showErrorCode).toHaveBeenCalledWith('FUTURE_UNKNOWN_CODE');
    const calls = JSON.stringify(notifications.showErrorCode.mock.calls);
    expect(calls).not.toContain('mensaje interno');
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('shows the generic server error for 5xx responses', () => {
    sendPost();
    flush(500, errorPayload('INTERNAL_ERROR'), 'Internal Server Error');

    expect(notifications.showErrorKey).toHaveBeenCalledWith('errors.SERVER_ERROR');
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
  });

  it('shows the generic network error for status 0 responses', () => {
    const { error } = sendPost();
    const request = httpMock.expectOne('/api/v1/test');
    request.error(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });

    expect(error()).toBeInstanceOf(HttpErrorResponse);
    expect(notifications.showErrorKey).toHaveBeenCalledWith('errors.NETWORK_ERROR');
  });

  it('skips all handling when the context marks the request as skipped', () => {
    const { error } = sendPost(new HttpContext().set(SKIP_ERROR_INTERCEPTOR, true));
    flush(500, errorPayload('INTERNAL_ERROR'), 'Internal Server Error');

    expect(error()).toBeInstanceOf(HttpErrorResponse);
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
  });

  it('handles non-HTTP errors with a generic translated notification', () => {
    let capturedError: unknown;
    TestBed.runInInjectionContext(() => {
      errorInterceptor(new HttpRequest('GET', '/api/v1/test'), () =>
        throwError(() => new Error('boom')),
      ).subscribe({ error: (error: unknown) => (capturedError = error) });
    });

    expect(capturedError).toBeInstanceOf(Error);
    expect(notifications.showErrorKey).toHaveBeenCalledWith('errors.UNKNOWN_CODE');
  });

  it('silences a 409 code listed in the request context and rethrows it', () => {
    const context = new HttpContext().set(SILENCED_ERROR_CODES, ['MAIL_ACCOUNT_HAS_DATA']);
    const { error } = sendPost(context);

    flush(409, errorPayload('MAIL_ACCOUNT_HAS_DATA'), 'Conflict');

    expect(error()).toBeInstanceOf(HttpErrorResponse);
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('still translates a 409 code that is not listed in the silenced context', () => {
    const context = new HttpContext().set(SILENCED_ERROR_CODES, ['MAIL_ACCOUNT_HAS_DATA']);
    sendPost(context);

    flush(409, errorPayload('GROUP_NAME_DUPLICATED'), 'Conflict');

    expect(notifications.showErrorCode).toHaveBeenCalledWith('GROUP_NAME_DUPLICATED');
  });

  it('silences generic 400 codes listed in the request context', () => {
    const context = new HttpContext().set(SILENCED_ERROR_CODES, ['MALFORMED_REQUEST']);
    const { error } = sendPost(context);

    flush(400, errorPayload('MALFORMED_REQUEST'), 'Bad Request');

    expect(error()).toBeInstanceOf(HttpErrorResponse);
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('keeps field validation handling even when the validation code is silenced', () => {
    const form = new FormGroup({ name: new FormControl('') });
    const context = new HttpContext()
      .set(FIELD_ERRORS_CONTROL, form)
      .set(SILENCED_ERROR_CODES, ['VALIDATION_ERROR']);
    sendPost(context);

    flush(
      400,
      errorPayload('VALIDATION_ERROR', {
        fieldErrors: [{ field: 'name', code: 'REQUIRED', message: 'must not be blank' }],
      }),
      'Bad Request',
    );

    expect(form.get('name')?.errors).toMatchObject({ server: { code: 'REQUIRED' } });
    expect(notifications.showErrorCode).not.toHaveBeenCalled();
    expect(notifications.showErrorKey).not.toHaveBeenCalled();
  });

  it('silences other 4xx codes listed in the request context', () => {
    const context = new HttpContext().set(SILENCED_ERROR_CODES, ['METHOD_NOT_ALLOWED']);
    sendPost(context);

    flush(405, errorPayload('METHOD_NOT_ALLOWED'), 'Method Not Allowed');

    expect(notifications.showErrorCode).not.toHaveBeenCalled();
  });

  it('keeps 401, 403 and 404 navigation behaviour even when the code is silenced', () => {
    const silenced = () =>
      new HttpContext().set(SILENCED_ERROR_CODES, [
        'UNAUTHENTICATED',
        'FORBIDDEN',
        'RESOURCE_NOT_FOUND',
      ]);

    sendPost(silenced());
    flush(401, errorPayload('UNAUTHENTICATED'), 'Unauthorized');
    expect(session.handleUnauthorized).toHaveBeenCalledTimes(1);

    sendPost(silenced());
    flush(403, errorPayload('FORBIDDEN'), 'Forbidden');
    expect(router.navigate).toHaveBeenCalledWith(['/forbidden'], {
      state: { code: 'FORBIDDEN' },
    });

    sendPost(silenced());
    flush(404, errorPayload('RESOURCE_NOT_FOUND'), 'Not Found');
    expect(router.navigate).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
  });
});
