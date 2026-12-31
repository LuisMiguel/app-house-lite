import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatDialog, MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { MailFilterAccountOptionResponse } from '../../core/api/generated/models/mail-filter-account-option-response';
import type { MailFilterLimitsResponse } from '../../core/api/generated/models/mail-filter-limits-response';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { ProcessorResponse } from '../../core/api/generated/models/processor-response';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import {
  FIELD_ERRORS_CONTROL,
  OPTIMISTIC_LOCK_RELOAD,
  SILENCED_ERROR_CODES,
} from '../../core/errors/error-context';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { NotificationService } from '../../core/errors/notification.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { isoToLocalMinute, localMinuteStartToIso } from '../logs/logs-query';
import {
  MailFilterFormDialogComponent,
  MAIL_FILTER_FORM_DIALOG_WIDTH,
  mailFilterFormDialogConfig,
  type MailFilterFormDialogData,
} from './mail-filter-form-dialog.component';
import { MailFilterPreviewDialogComponent } from './mail-filter-preview-dialog.component';
import { normalizeMailFilter, type MailFilter } from './mail-filter';

const ACCOUNTS: readonly MailFilterAccountOptionResponse[] = [
  { id: 5, name: 'Support', groupId: 2, groupName: 'Operaciones' },
  { id: 6, name: 'Billing', groupId: 3 },
  { id: 8, name: '' },
];

const PROCESSORS: readonly ProcessorResponse[] = [
  { code: 'EXAMPLE_LIGHT_INVOICE' },
  { code: ' EXAMPLE_OTHER ' },
  { code: '' },
  { code: 'EXAMPLE_LIGHT_INVOICE' },
];

const LIMITS: MailFilterLimitsResponse = {
  minPeriodicityMinutes: 10,
  regexMaxLength: 20,
};

const SILENCED_CODES = [
  'INVALID_REGEX',
  'INVALID_PERIODICITY',
  'PROCESSOR_NOT_FOUND',
  'MAIL_FILTER_NAME_DUPLICATED',
];

function filterResponse(overrides: Partial<MailFilterResponse> = {}): MailFilterResponse {
  return {
    id: 7,
    name: 'Facturas',
    description: 'Invoices',
    accountId: 5,
    groupId: 2,
    criteria: {
      sender: { mode: 'CONTAINS', value: 'billing@example.com' },
      subject: { mode: 'REGEX', value: '^Factura \\d+$' },
      hasAttachment: true,
      attachment: {
        filename: { mode: 'CONTAINS', value: 'pdf' },
        mimeType: { mode: 'EQUALS', value: 'application/pdf' },
      },
      receivedFrom: '2026-01-15T10:30:00.000Z',
    },
    processorCode: 'EXAMPLE_OTHER',
    periodicityMinutes: 2880,
    active: false,
    createdAt: '2026-01-01T00:00:00Z',
    version: 4,
    ...overrides,
  };
}

function normalizedFilter(overrides: Partial<MailFilterResponse> = {}): MailFilter {
  const filter = normalizeMailFilter(filterResponse(overrides));
  if (filter === null) {
    throw new Error('Invalid filter fixture');
  }
  return filter;
}

function setInputValue(element: HTMLInputElement | HTMLTextAreaElement, value: string): void {
  element.value = value;
  element.dispatchEvent(new Event('input'));
}

function input(element: HTMLElement, controlName: string): HTMLInputElement | HTMLTextAreaElement {
  const found = element.querySelector(`[formcontrolname="${controlName}"]`);
  if (found === null) {
    throw new Error(`Missing control ${controlName}`);
  }
  return found as HTMLInputElement | HTMLTextAreaElement;
}

function checkboxInput(element: HTMLElement): HTMLInputElement {
  const found = element.querySelector('input[type="checkbox"]');
  if (found === null) {
    throw new Error('Missing checkbox');
  }
  return found as HTMLInputElement;
}

function alerts(element: HTMLElement): string[] {
  return Array.from(element.querySelectorAll('[role="alert"]'))
    .map((node) => node.textContent?.trim() ?? '')
    .filter((text) => text.length > 0);
}

function fieldErrorText(element: HTMLElement, controlName: string): string | null {
  const control = element.querySelector(`[formcontrolname="${controlName}"]`);
  const field = control?.closest('.app-mail-filter-form__field');
  const error = field?.querySelector('app-field-error [role="alert"]');
  return error?.textContent?.trim() ?? null;
}

function selectedText(element: HTMLElement, controlName: string): string {
  const select = element.querySelector(`mat-select[formcontrolname="${controlName}"]`);
  const value = select?.querySelector('.mat-mdc-select-value-text');
  return value?.textContent?.trim() ?? '';
}

async function chooseOption(
  fixture: ComponentFixture<MailFilterFormDialogComponent>,
  controlName: string,
  optionText: string,
): Promise<void> {
  const element = fixture.nativeElement as HTMLElement;
  const select = element.querySelector(`mat-select[formcontrolname="${controlName}"]`);
  if (select === null) {
    throw new Error(`Missing select ${controlName}`);
  }
  const trigger = select.querySelector('.mat-mdc-select-trigger') as HTMLElement | null;
  trigger?.click();
  fixture.detectChanges();
  await fixture.whenStable();
  const panes = document.querySelectorAll('.cdk-overlay-pane');
  const pane = panes[panes.length - 1];
  const options = Array.from(pane?.querySelectorAll('mat-option') ?? []);
  const option = options.find((candidate) => candidate.textContent?.trim() === optionText);
  expect(option, `option "${optionText}" for ${controlName}`).toBeTruthy();
  (option as HTMLElement).click();
  fixture.detectChanges();
  await fixture.whenStable();
  fixture.detectChanges();
}

describe('MailFilterFormDialogComponent', () => {
  let httpMock: HttpTestingController;
  let notifications: {
    showErrorCode: ReturnType<typeof vi.fn>;
    showErrorKey: ReturnType<typeof vi.fn>;
    showSuccessKey: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let router: { navigate: ReturnType<typeof vi.fn> };

  function setup(data: MailFilterFormDialogData, initialVersion?: number) {
    notifications = { showErrorCode: vi.fn(), showErrorKey: vi.fn(), showSuccessKey: vi.fn() };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    router = { navigate: vi.fn().mockResolvedValue(true) };
    const dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [MailFilterFormDialogComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token' } },
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: SessionService, useValue: { handleUnauthorized: vi.fn() } },
        { provide: Router, useValue: router },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    if (initialVersion !== undefined && data.mode === 'edit') {
      TestBed.inject(EditVersionService).set(`mail-filter:${data.filter.id}`, initialVersion);
    }
    const fixture = TestBed.createComponent(MailFilterFormDialogComponent);
    fixture.detectChanges();
    return { fixture, dialogRef };
  }

  function flushCatalogs(
    accounts: readonly MailFilterAccountOptionResponse[] = ACCOUNTS,
    processors: readonly ProcessorResponse[] = PROCESSORS,
    limits: MailFilterLimitsResponse = LIMITS,
  ): void {
    httpMock.expectOne('/api/v1/mail-filters/accounts').flush([...accounts]);
    httpMock.expectOne('/api/v1/mail-filters/processors').flush([...processors]);
    httpMock.expectOne('/api/v1/mail-filters/settings').flush(limits);
  }

  async function fillValidCreate(
    fixture: ComponentFixture<MailFilterFormDialogComponent>,
  ): Promise<HTMLElement> {
    const element = fixture.nativeElement as HTMLElement;
    setInputValue(input(element, 'name'), 'Facturas');
    await chooseOption(fixture, 'accountId', 'Support');
    await chooseOption(fixture, 'processorCode', 'EXAMPLE_LIGHT_INVOICE');
    setInputValue(input(element, 'periodicityValue'), '10');
    setInputValue(input(element, 'senderValue'), 'billing@example.com');
    fixture.detectChanges();
    return element;
  }

  afterEach(() => {
    httpMock?.verify();
    document.querySelectorAll('.cdk-overlay-container').forEach((node) => node.remove());
  });

  it('exposes the dialog config with width, autofocus and focus restore', () => {
    expect(mailFilterFormDialogConfig({ mode: 'create' })).toEqual({
      data: { mode: 'create' },
      width: MAIL_FILTER_FORM_DIALOG_WIDTH,
      maxWidth: '95vw',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
  });

  it('loads catalogs in parallel and creates an inactive filter without active field', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create' });
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    expect(element.querySelector('h2')?.textContent?.trim()).toBe('New mail filter');
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(element.textContent).toContain(
      'The filter will be created inactive. You can activate it from the list.',
    );
    expect(element.textContent).toContain(
      'Save the filter to preview matches; it is created inactive.',
    );
    const preview = Array.from(element.querySelectorAll('button')).find(
      (button) => button.textContent?.trim() === 'Preview',
    );
    expect(preview?.disabled).toBe(true);

    setInputValue(input(element, 'name'), '  Facturas  ');
    setInputValue(input(element, 'description'), '  Invoices  ');
    await chooseOption(fixture, 'accountId', 'Support');
    expect(element.textContent).toContain('Operaciones');
    await chooseOption(fixture, 'processorCode', 'EXAMPLE_LIGHT_INVOICE');
    setInputValue(input(element, 'periodicityValue'), '2');
    await chooseOption(fixture, 'periodicityUnit', 'Hours');

    await chooseOption(fixture, 'senderMode', 'Contains');
    setInputValue(input(element, 'senderValue'), ' billing@example.com ');
    await chooseOption(fixture, 'subjectMode', 'Regular expression');
    setInputValue(input(element, 'subjectValue'), '^Factura \\d+$');
    await chooseOption(fixture, 'attachmentState', 'With attachment');
    await chooseOption(fixture, 'attachmentFilenameMode', 'Contains');
    setInputValue(input(element, 'attachmentFilenameValue'), 'invoice.pdf');
    await chooseOption(fixture, 'attachmentMimeTypeMode', 'Contains');
    setInputValue(input(element, 'attachmentMimeTypeValue'), 'pdf');
    setInputValue(input(element, 'receivedFrom'), '2026-01-15T10:30');
    fixture.detectChanges();

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBeInstanceOf(FormGroup);
    expect(request.request.context.get(SILENCED_ERROR_CODES)).toEqual(SILENCED_CODES);
    expect(request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBeNull();
    expect(request.request.body).toEqual({
      name: 'Facturas',
      description: 'Invoices',
      accountId: 5,
      criteria: {
        sender: { mode: 'CONTAINS', value: 'billing@example.com' },
        subject: { mode: 'REGEX', value: '^Factura \\d+$' },
        hasAttachment: true,
        attachment: {
          filename: { mode: 'CONTAINS', value: 'invoice.pdf' },
          mimeType: { mode: 'CONTAINS', value: 'pdf' },
        },
        receivedFrom: localMinuteStartToIso('2026-01-15T10:30'),
      },
      processorCode: 'EXAMPLE_LIGHT_INVOICE',
      periodicityMinutes: 120,
    });
    expect(request.request.body).not.toHaveProperty('active');

    const saved = filterResponse({ id: 11, active: false });
    request.flush(saved);
    expect(dialogRef.close).toHaveBeenCalledWith(saved);
  });

  it('sends the optional processor password when creating a filter', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create' });
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();

    const element = await fillValidCreate(fixture);
    const password = input(element, 'processorPassword');
    expect(password.type).toBe('password');
    setInputValue(password, 'secret-pass');
    fixture.detectChanges();

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toMatchObject({
      processorPassword: 'secret-pass',
      processorCode: 'EXAMPLE_LIGHT_INVOICE',
    });
    const saved = filterResponse({ id: 11, hasProcessorPassword: true });
    request.flush(saved);
    expect(dialogRef.close).toHaveBeenCalledWith(saved);
  });

  it('shows configured password status in edit mode without prefilling it and keeps it when blank', async () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      filter: normalizedFilter({ hasProcessorPassword: true }),
    });
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('PDF password');
    expect(element.textContent).toContain('Configured');
    expect(input(element, 'processorPassword').value).toBe('');
    expect(element.textContent).toContain(
      'Leave it empty to keep the current password. If you enter a new one, it will replace it.',
    );
    expect(checkboxInput(element).checked).toBe(false);

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.body).not.toHaveProperty('processorPassword');
    expect(request.request.body).not.toHaveProperty('clearProcessorPassword');
    request.flush(filterResponse({ version: 5, hasProcessorPassword: true }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('sends a new password from edit mode without the clear flag', async () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      filter: normalizedFilter({ hasProcessorPassword: true }),
    });
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    setInputValue(input(element, 'processorPassword'), 'new-secret');
    fixture.detectChanges();

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.body).toMatchObject({ processorPassword: 'new-secret' });
    expect(request.request.body).not.toHaveProperty('clearProcessorPassword');
    request.flush(filterResponse({ version: 5, hasProcessorPassword: true }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('sends the clear flag from edit mode without a password', async () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      filter: normalizedFilter({ hasProcessorPassword: true }),
    });
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    checkboxInput(element).click();
    fixture.detectChanges();

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.body).toMatchObject({ clearProcessorPassword: true });
    expect(request.request.body).not.toHaveProperty('processorPassword');
    request.flush(filterResponse({ version: 5, hasProcessorPassword: false }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('blocks sending a new password and the clear flag at the same time', async () => {
    const { fixture } = setup({
      mode: 'edit',
      filter: normalizedFilter({ hasProcessorPassword: true }),
    });
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    setInputValue(input(element, 'processorPassword'), 'new-secret');
    checkboxInput(element).click();
    fixture.detectChanges();

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/mail-filters/7');
    expect(alerts(element)).toContain(
      'You cannot enter a new password and mark the stored password for removal at the same time.',
    );
  });

  it('validates required fields and periodicity minimum before sending', async () => {
    const { fixture } = setup({ mode: 'create' });
    const element = fixture.nativeElement as HTMLElement;
    flushCatalogs();
    fixture.detectChanges();

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toEqual(
      expect.arrayContaining([
        'Required field',
        'Provide at least one criterion.',
        'Provide the periodicity.',
      ]),
    );

    setInputValue(input(element, 'name'), 'Facturas');
    await chooseOption(fixture, 'accountId', 'Support');
    await chooseOption(fixture, 'processorCode', 'EXAMPLE_LIGHT_INVOICE');
    setInputValue(input(element, 'periodicityValue'), '5');
    setInputValue(input(element, 'senderValue'), 'billing@example.com');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('The minimum periodicity is 10 minutes.');

    setInputValue(input(element, 'periodicityValue'), '1.5');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('Periodicity must be a positive whole number.');

    setInputValue(input(element, 'periodicityValue'), '15');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.body).toMatchObject({ name: 'Facturas', periodicityMinutes: 15 });
    request.flush(filterResponse({ id: 12 }));
  });

  it('validates criteria lengths, regex and attachment coherence before sending', async () => {
    const { fixture } = setup({ mode: 'create' });
    const element = fixture.nativeElement as HTMLElement;
    flushCatalogs();
    fixture.detectChanges();
    setInputValue(input(element, 'name'), 'Facturas');
    await chooseOption(fixture, 'accountId', 'Support');
    await chooseOption(fixture, 'processorCode', 'EXAMPLE_LIGHT_INVOICE');
    setInputValue(input(element, 'periodicityValue'), '10');
    fixture.detectChanges();

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('Provide at least one criterion.');

    setInputValue(input(element, 'senderValue'), 'a'.repeat(1001));
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('Sender cannot exceed 1000 characters.');

    setInputValue(input(element, 'senderValue'), '^a$');
    await chooseOption(fixture, 'subjectMode', 'Regular expression');
    setInputValue(input(element, 'subjectValue'), '[');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('The regular expression pattern is invalid or too long.');

    setInputValue(input(element, 'subjectValue'), 'a'.repeat(21));
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('The regular expression pattern is invalid or too long.');

    await chooseOption(fixture, 'subjectMode', 'Equals');
    setInputValue(input(element, 'subjectValue'), 'a'.repeat(1001));
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    expect(alerts(element)).toContain('Subject cannot exceed 1000 characters.');
    setInputValue(input(element, 'subjectValue'), 'Factura');

    await chooseOption(fixture, 'attachmentState', 'With attachment');
    setInputValue(input(element, 'attachmentFilenameValue'), 'a'.repeat(501));
    setInputValue(input(element, 'attachmentMimeTypeValue'), 'a'.repeat(256));
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    expect(alerts(element)).toContain('Attachment filename cannot exceed 500 characters.');
    expect(alerts(element)).toContain('MIME type cannot exceed 255 characters.');

    await chooseOption(fixture, 'attachmentState', 'Without attachment');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain(
      'Attachment criteria cannot be set when the filter is "Without attachment".',
    );

    await chooseOption(fixture, 'attachmentState', 'With attachment');
    setInputValue(input(element, 'attachmentFilenameValue'), '');
    setInputValue(input(element, 'attachmentMimeTypeValue'), '');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.body).toMatchObject({
      criteria: { hasAttachment: true },
    });
    request.flush(filterResponse({ id: 13 }));
  });

  it('maps validation field errors and silenced codes to their fields', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create' });
    const element = fixture.nativeElement as HTMLElement;
    flushCatalogs();
    fixture.detectChanges();
    await fillValidCreate(fixture);

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters')
      .flush(
        { code: 'VALIDATION_ERROR', fieldErrors: [{ field: 'name', code: 'SIZE' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    fixture.detectChanges();
    expect(fieldErrorText(element, 'name')).toBe('Out of range');

    const cases: readonly [string, string, string][] = [
      ['INVALID_REGEX', 'subjectValue', 'The regular expression pattern is invalid or too long.'],
      ['INVALID_PERIODICITY', 'periodicityValue', 'The periodicity is below the allowed minimum.'],
      ['PROCESSOR_NOT_FOUND', 'processorCode', 'The selected processor does not exist.'],
      [
        'MAIL_FILTER_NAME_DUPLICATED',
        'name',
        'A filter with that name already exists in this account.',
      ],
    ];
    for (const [code, field, message] of cases) {
      submit.click();
      fixture.detectChanges();
      const request = httpMock.expectOne('/api/v1/mail-filters');
      request.flush({ code }, { status: 400, statusText: 'Bad Request' });
      fixture.detectChanges();
      expect(fieldErrorText(element, field), code).toBe(message);
      expect(notifications.showErrorCode, code).not.toHaveBeenCalled();
    }
    expect(dialogRef.close).not.toHaveBeenCalled();
  });

  it('uses documented limits as fallback when settings fails', async () => {
    const { fixture } = setup({ mode: 'create' });
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/mail-filters/accounts').flush([...ACCOUNTS]);
    httpMock.expectOne('/api/v1/mail-filters/processors').flush([...PROCESSORS]);
    httpMock
      .expectOne('/api/v1/mail-filters/settings')
      .flush(
        { code: 'SERVER_ERROR' },
        { status: 500, statusText: 'Internal Server Error' },
      );
    fixture.detectChanges();
    await fixture.whenStable();

    expect(element.textContent).toContain('Minimum 5 minutes.');
    setInputValue(input(element, 'name'), 'Facturas');
    await chooseOption(fixture, 'accountId', 'Support');
    await chooseOption(fixture, 'processorCode', 'EXAMPLE_LIGHT_INVOICE');
    setInputValue(input(element, 'periodicityValue'), '4');
    setInputValue(input(element, 'senderValue'), 'billing@example.com');
    fixture.detectChanges();
    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('The minimum periodicity is 5 minutes.');

    await chooseOption(fixture, 'subjectMode', 'Regular expression');
    setInputValue(input(element, 'subjectValue'), 'a'.repeat(201));
    setInputValue(input(element, 'periodicityValue'), '5');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters');
    expect(alerts(element)).toContain('The regular expression pattern is invalid or too long.');

    await chooseOption(fixture, 'subjectMode', 'Equals');
    setInputValue(input(element, 'subjectValue'), '');
    fixture.detectChanges();
    submit.click();
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.body).toMatchObject({ periodicityMinutes: 5 });
    request.flush(filterResponse({ id: 14 }));
  });

  it('shows a catalog error with retry and blocks saving', async () => {
    const { fixture } = setup({ mode: 'create' });
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/mail-filters/processors').flush([...PROCESSORS]);
    httpMock.expectOne('/api/v1/mail-filters/settings').flush(LIMITS);
    httpMock
      .expectOne('/api/v1/mail-filters/accounts')
      .flush(
        { code: 'SERVER_ERROR' },
        { status: 500, statusText: 'Internal Server Error' },
      );
    fixture.detectChanges();

    expect(element.textContent).toContain(
      'The accounts or processors could not be loaded. Try again.',
    );
    const save = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    expect(save.disabled).toBe(true);
    expect(element.querySelector('app-error-state')).not.toBeNull();

    const retry = Array.from(element.querySelectorAll('button')).find(
      (button) => button.textContent?.trim() === 'Retry',
    ) as HTMLButtonElement | undefined;
    retry?.click();
    fixture.detectChanges();
    flushCatalogs();
    fixture.detectChanges();
    expect(element.querySelector('app-error-state')).toBeNull();
    expect(element.querySelector('[formcontrolname="name"]')).not.toBeNull();
  });

  it('closes the dialog on 404 during catalog load', () => {
    const { dialogRef } = setup({ mode: 'create' });
    httpMock.expectOne('/api/v1/mail-filters/processors').flush([...PROCESSORS]);
    httpMock.expectOne('/api/v1/mail-filters/settings').flush(LIMITS);
    httpMock
      .expectOne('/api/v1/mail-filters/accounts')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    expect(dialogRef.close).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
  });

  it('initializes edit mode, warns about a missing processor and opens preview', async () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      filter: normalizedFilter({ processorCode: 'REMOVED_PROCESSOR' }),
    });
    const element = fixture.nativeElement as HTMLElement;
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Edit mail filter');
    expect(input(element, 'name').value).toBe('Facturas');
    expect(input(element, 'description').value).toBe('Invoices');
    expect(selectedText(element, 'accountId')).toBe('Support');
    expect(element.textContent).toContain('Operaciones');
    expect(selectedText(element, 'periodicityUnit')).toBe('Days');
    expect(input(element, 'periodicityValue').value).toBe('2');
    expect(selectedText(element, 'senderMode')).toBe('Contains');
    expect(selectedText(element, 'subjectMode')).toBe('Regular expression');
    expect(selectedText(element, 'attachmentState')).toBe('With attachment');
    expect(input(element, 'receivedFrom').value).toBe(
      isoToLocalMinute('2026-01-15T10:30:00.000Z'),
    );
    expect(element.textContent).toContain(
      'The current processor is no longer available. Choose a valid one to save.',
    );
    expect(fieldErrorText(element, 'processorCode')).toBe(
      'The selected processor does not exist.',
    );
    expect(element.textContent).not.toContain(
      'The filter will be created inactive. You can activate it from the list.',
    );

    const preview = Array.from(element.querySelectorAll('button')).find(
      (button) => button.textContent?.trim() === 'Preview',
    ) as HTMLButtonElement;
    expect(preview.disabled).toBe(false);
    const realDialog = fixture.debugElement.injector.get(MatDialog);
    const openSpy = vi.spyOn(realDialog, 'open').mockReturnValue(undefined as never);
    preview.click();
    expect(openSpy).toHaveBeenCalledWith(
      MailFilterPreviewDialogComponent,
      expect.objectContaining({
        data: { filterId: 7, filterName: 'Facturas' },
        width: MAIL_FILTER_FORM_DIALOG_WIDTH,
        autoFocus: 'dialog',
        restoreFocus: true,
      }),
    );

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/mail-filters/7');
    expect(fieldErrorText(element, 'processorCode')).toBe(
      'The selected processor does not exist.',
    );

    await chooseOption(fixture, 'processorCode', 'EXAMPLE_LIGHT_INVOICE');
    submit.click();
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBeInstanceOf(FormGroup);
    expect(request.request.context.get(SILENCED_ERROR_CODES)).toEqual(SILENCED_CODES);
    expect(typeof request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBe('function');
    expect(request.request.body).toEqual({
      name: 'Facturas',
      description: 'Invoices',
      accountId: 5,
      criteria: {
        sender: { mode: 'CONTAINS', value: 'billing@example.com' },
        subject: { mode: 'REGEX', value: '^Factura \\d+$' },
        hasAttachment: true,
        attachment: {
          filename: { mode: 'CONTAINS', value: 'pdf' },
          mimeType: { mode: 'EQUALS', value: 'application/pdf' },
        },
        receivedFrom: '2026-01-15T10:30:00.000Z',
      },
      processorCode: 'EXAMPLE_LIGHT_INVOICE',
      periodicityMinutes: 2880,
      version: 4,
    });
    const saved = filterResponse({
      processorCode: 'EXAMPLE_LIGHT_INVOICE',
      version: 5,
    });
    request.flush(saved);
    expect(TestBed.inject(EditVersionService).get('mail-filter:7')).toBe(5);
    expect(dialogRef.close).toHaveBeenCalledWith(saved);
  });

  it('uses the version stored in EditVersionService and converts hour/min periods', async () => {
    const data: MailFilterFormDialogData = {
      mode: 'edit',
      filter: normalizedFilter({ periodicityMinutes: 120 }),
    };
    const { fixture, dialogRef } = setup(data, 9);
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(selectedText(element, 'periodicityUnit')).toBe('Hours');
    expect(input(element, 'periodicityValue').value).toBe('2');

    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(request.request.body).toMatchObject({ version: 9, periodicityMinutes: 120 });
    request.flush(filterResponse({ version: 10, periodicityMinutes: 120 }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('reloads the latest filter on OPTIMISTIC_LOCK_CONFLICT and keeps the dialog open', async () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      filter: normalizedFilter({ processorCode: 'EXAMPLE_LIGHT_INVOICE' }),
    });
    flushCatalogs();
    fixture.detectChanges();
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    setInputValue(input(element, 'name'), 'Renamed');
    fixture.detectChanges();
    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledWith(
      expect.objectContaining({ messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT' }),
    );

    const updated = filterResponse({
      name: 'Server name',
      description: 'Server desc',
      accountId: 6,
      groupId: 3,
      criteria: { subject: { mode: 'CONTAINS', value: 'server' } },
      processorCode: 'EXAMPLE_LIGHT_INVOICE',
      periodicityMinutes: 60,
      version: 8,
    });
    httpMock.expectOne('/api/v1/mail-filters/7').flush(updated);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(TestBed.inject(EditVersionService).get('mail-filter:7')).toBe(8);
    expect(input(element, 'name').value).toBe('Server name');
    expect(input(element, 'description').value).toBe('Server desc');
    expect(selectedText(element, 'accountId')).toBe('Billing');
    expect(element.textContent).toContain('Group #3');
    expect(input(element, 'periodicityValue').value).toBe('1');
    expect(selectedText(element, 'periodicityUnit')).toBe('Hours');
    expect(input(element, 'subjectValue').value).toBe('server');
    expect(dialogRef.close).not.toHaveBeenCalled();

    submit.click();
    fixture.detectChanges();
    const retry = httpMock.expectOne('/api/v1/mail-filters/7');
    expect(retry.request.body).toMatchObject({
      name: 'Server name',
      accountId: 6,
      version: 8,
      periodicityMinutes: 60,
    });
    retry.flush(filterResponse({ ...updated, version: 9 }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('closes the dialog when conflict reload fails with 404', async () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      filter: normalizedFilter({ processorCode: 'EXAMPLE_LIGHT_INVOICE' }),
    });
    flushCatalogs();
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mail-filters/7')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    expect(dialogRef.close).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
  });

  it('closes without saving when cancel is clicked', () => {
    const { fixture, dialogRef } = setup({ mode: 'create' });
    flushCatalogs();
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const close = Array.from(element.querySelectorAll('button')).find(
      (button) => button.textContent?.trim() === 'Close',
    ) as HTMLButtonElement;
    close.click();
    expect(dialogRef.close).toHaveBeenCalledWith();
  });

  it('shows account fallback label when account name is empty', async () => {
    const { fixture } = setup({ mode: 'create' });
    flushCatalogs();
    fixture.detectChanges();
    await chooseOption(fixture, 'accountId', 'Account #8');
    const element = fixture.nativeElement as HTMLElement;
    expect(selectedText(element, 'accountId')).toBe('Account #8');
    expect(element.textContent).toContain('—');
  });

  it('shows translated processor options and sends the original processor code', async () => {
    const { fixture } = setup({ mode: 'create' });
    flushCatalogs(ACCOUNTS, [
      ...PROCESSORS,
      { code: 'IBERDROLA_ELECTRICITY_BILL' },
      { code: 'AQUALIA_WATER_BILL' },
    ]);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    const select = element.querySelector('mat-select[formcontrolname="processorCode"]');
    const trigger = select?.querySelector('.mat-mdc-select-trigger') as HTMLElement | null;
    trigger?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    const panes = document.querySelectorAll('.cdk-overlay-pane');
    const pane = panes[panes.length - 1];
    const options = Array.from(pane?.querySelectorAll('mat-option') ?? []);
    const optionTexts = options.map((option) => option.textContent?.trim());
    expect(optionTexts).toContain('Iberdrola electricity bills');
    expect(optionTexts).toContain('Aqualia water bills');
    expect(optionTexts).toContain('EXAMPLE_LIGHT_INVOICE');
    expect(optionTexts).not.toContain('IBERDROLA_ELECTRICITY_BILL');
    const knownOption = options.find(
      (option) => option.textContent?.trim() === 'Iberdrola electricity bills',
    );
    (knownOption as HTMLElement).click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(selectedText(element, 'processorCode')).toBe('Iberdrola electricity bills');
    setInputValue(input(element, 'name'), 'Facturas luz');
    await chooseOption(fixture, 'accountId', 'Support');
    setInputValue(input(element, 'periodicityValue'), '10');
    setInputValue(input(element, 'senderValue'), 'billing@example.com');
    const submit = element.querySelector('button[type="submit"]') as HTMLButtonElement;
    submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mail-filters');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toMatchObject({
      name: 'Facturas luz',
      accountId: 5,
      processorCode: 'IBERDROLA_ELECTRICITY_BILL',
      periodicityMinutes: 10,
      criteria: { sender: { mode: 'EQUALS', value: 'billing@example.com' } },
    });
    request.flush(filterResponse());
  });
});
