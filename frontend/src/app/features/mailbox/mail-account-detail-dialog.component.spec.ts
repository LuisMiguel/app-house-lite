import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import {
  MailAccountDetailDialogComponent,
  type MailAccountDetailDialogData,
} from './mail-account-detail-dialog.component';

const DATA: MailAccountDetailDialogData = {
  accountId: 5,
  groupName: 'Operaciones',
  groupFallbackKey: 'mailbox.group.unavailable',
};

const ACCOUNT: MailAccountResponse = {
  id: 5,
  name: 'Support',
  email: 'support@example.com',
  description: 'Support mailbox',
  groupId: 2,
  status: 'ERROR',
  createdAt: '2026-04-01T10:00:00Z',
  connectedAt: '2026-05-01T10:00:00Z',
  lastErrorMessage: 'MAIL_ACCOUNT_EMAIL_MISMATCH',
  lastErrorAt: '2026-06-01T10:00:00Z',
  version: 3,
};

describe('MailAccountDetailDialogComponent', () => {
  let httpMock: HttpTestingController;
  let dialogRef: { close: ReturnType<typeof vi.fn> };

  function configure(
    data: MailAccountDetailDialogData = DATA,
  ): void {
    dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [MailAccountDetailDialogComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: dialogRef },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  }

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  beforeEach(() => {
    localStorage.clear();
  });

  function create(): {
    fixture: ReturnType<typeof TestBed.createComponent<MailAccountDetailDialogComponent>>;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(MailAccountDetailDialogComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  it('loads the account and shows every field, translated last error and messages link', () => {
    configure();
    const { fixture, element } = create();

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    httpMock.expectOne('/api/v1/mailbox/accounts/5').flush(ACCOUNT);
    fixture.detectChanges();

    const text = element.textContent ?? '';
    expect(text).toContain('Mail account details');
    expect(text).toContain('Support');
    expect(text).toContain('support@example.com');
    expect(text).toContain('Support mailbox');
    expect(text).toContain('Operaciones');
    expect(text).toContain('Error');
    expect(text).toContain('The Gmail address returned does not match the one registered for the account.');
    expect(text).toContain('The selected Gmail account must match the registered account.');
    expect(text).toContain('2026');
    const status = element.querySelector('.app-mail-status');
    expect(status?.className).toBe('app-mail-status app-mail-status--error');
    const link = element.querySelector('a[href]');
    expect(link?.getAttribute('href')).toBe('/mantenimiento/correo/mensajes?account=5');
    expect(link?.textContent?.trim()).toBe('View messages');
  });

  it('shows fallback values and the group fallback key when optional data is missing', () => {
    configure({
      accountId: 6,
      groupName: null,
      groupFallbackKey: 'mailbox.group.none',
    });
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/mailbox/accounts/6').flush({
      id: 6,
      name: '',
      status: 'PENDING_AUTH',
    });
    fixture.detectChanges();

    const text = element.textContent ?? '';
    expect(text).toContain('No group');
    expect(text).toContain('Pending connection');
    expect(element.textContent).toContain('Description');
    const status = element.querySelector('.app-mail-status');
    expect(status?.className).toBe('app-mail-status app-mail-status--neutral');
    const values = Array.from(element.querySelectorAll('dd')).map((dd) =>
      dd.textContent?.trim(),
    );
    expect(values.filter((value) => value === '—').length).toBeGreaterThanOrEqual(4);
    expect(element.querySelector('a[href]')?.getAttribute('href')).toBe(
      '/mantenimiento/correo/mensajes?account=6',
    );
  });

  it('uses the generic unknown reason and no date for non-error accounts with an unknown code', () => {
    configure();
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/mailbox/accounts/5').flush({
      id: 5,
      name: 'Support',
      status: 'CONNECTED',
      lastErrorMessage: 'FUTURE_REASON',
      lastErrorAt: '2026-06-01T10:00:00Z',
    });
    fixture.detectChanges();

    const text = element.textContent ?? '';
    expect(text).toContain('The connection with Google could not be completed.');
    expect(text).not.toContain('FUTURE_REASON');
    const status = element.querySelector('.app-mail-status');
    expect(status?.className).toBe('app-mail-status app-mail-status--success');
  });

  it('shows an error state with retry and reloads the account', () => {
    configure();
    const { fixture, element } = create();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    const errorState = element.querySelector('app-error-state');
    expect(errorState?.textContent).toContain('The mail account could not be loaded.');
    expect(dialogRef.close).not.toHaveBeenCalled();

    errorState?.querySelector('button')?.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mailbox/accounts/5').flush(ACCOUNT);
    fixture.detectChanges();

    expect(element.textContent).toContain('Support');
  });

  it('shows an error state when the response has no valid id', () => {
    configure();
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/mailbox/accounts/5').flush({ name: 'No id' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The mail account could not be loaded.',
    );
    expect(dialogRef.close).not.toHaveBeenCalled();
  });

  it.each([
    [401, 'UNAUTHENTICATED'],
    [403, 'FORBIDDEN'],
    [404, 'RESOURCE_NOT_FOUND'],
  ])('closes the dialog on %i navigation errors', (status, code) => {
    configure();
    const { fixture } = create();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush({ code }, { status, statusText: 'Error' });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledTimes(1);
  });

  it('does not close the dialog on a CSRF 403 and shows the retryable error state', () => {
    configure();
    const { fixture, element } = create();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush({ code: 'CSRF_TOKEN_INVALID' }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(element.querySelector('app-error-state')).not.toBeNull();
  });

  it('closes the dialog from the close button', () => {
    configure();
    const { fixture, element } = create();
    httpMock.expectOne('/api/v1/mailbox/accounts/5').flush(ACCOUNT);
    fixture.detectChanges();

    const closeButton = Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Close'),
    );
    closeButton?.click();

    expect(dialogRef.close).toHaveBeenCalledTimes(1);
  });
});
