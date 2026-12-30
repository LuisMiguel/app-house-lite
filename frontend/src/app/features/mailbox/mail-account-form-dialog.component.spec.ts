import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatSelect } from '@angular/material/select';
import { By } from '@angular/platform-browser';
import { Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import {
  FIELD_ERRORS_CONTROL,
  OPTIMISTIC_LOCK_RELOAD,
} from '../../core/errors/error-context';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { NotificationService } from '../../core/errors/notification.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import {
  MailAccountFormDialogComponent,
  type MailAccountFormDialogData,
} from './mail-account-form-dialog.component';
import { normalizeMailAccount, type MailAccount } from './mail-account';

const TREE: readonly GroupTreeNodeResponse[] = [
  {
    id: 1,
    name: 'Dirección',
    description: 'Root',
    createdAt: '2026-01-01T00:00:00Z',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Operaciones',
        parentId: 1,
        description: 'Ops',
        createdAt: '2026-01-02T00:00:00Z',
        version: 1,
        children: [],
      },
    ],
  },
];

function accountResponse(overrides: Partial<MailAccountResponse> = {}): MailAccountResponse {
  return {
    id: 5,
    name: 'Support',
    email: 'support@example.com',
    groupId: 2,
    status: 'CONNECTED',
    connectedAt: '2026-05-01T10:00:00Z',
    createdAt: '2026-04-01T10:00:00Z',
    version: 3,
    ...overrides,
  };
}

function normalizedAccount(overrides: Partial<MailAccountResponse> = {}): MailAccount {
  const account = normalizeMailAccount(accountResponse(overrides));
  if (account === null) {
    throw new Error('Invalid account fixture');
  }
  return account;
}

function setInputValue(element: HTMLInputElement | HTMLTextAreaElement, value: string): void {
  element.value = value;
  element.dispatchEvent(new Event('input'));
}

describe('MailAccountFormDialogComponent', () => {
  let httpMock: HttpTestingController;
  let notifications: {
    showErrorCode: ReturnType<typeof vi.fn>;
    showErrorKey: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let router: { navigate: ReturnType<typeof vi.fn> };

  function setup(data: MailAccountFormDialogData) {
    notifications = { showErrorCode: vi.fn(), showErrorKey: vi.fn() };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    const session = { handleUnauthorized: vi.fn() };
    router = { navigate: vi.fn().mockResolvedValue(true) };
    const dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [MailAccountFormDialogComponent],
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
        { provide: SessionService, useValue: session },
        { provide: Router, useValue: router },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MailAccountFormDialogComponent);
    fixture.detectChanges();
    return { fixture, dialogRef };
  }

  afterEach(() => {
    httpMock.verify();
    document.querySelectorAll('.cdk-overlay-container').forEach((node) => node.remove());
  });

  function nameInput(element: HTMLElement): HTMLInputElement {
    return element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
  }

  function emailInput(element: HTMLElement): HTMLInputElement {
    return element.querySelector('input[formcontrolname="email"]') as HTMLInputElement;
  }

  function descriptionInput(element: HTMLElement): HTMLTextAreaElement {
    return element.querySelector('textarea[formcontrolname="description"]') as HTMLTextAreaElement;
  }

  function submitButton(element: HTMLElement): HTMLButtonElement {
    return element.querySelector('button[type="submit"]') as HTMLButtonElement;
  }

  function alerts(element: HTMLElement): (string | undefined)[] {
    return Array.from(element.querySelectorAll('app-field-error [role="alert"]')).map((node) =>
      node.textContent?.trim(),
    );
  }

  async function chooseOption(
    fixture: ComponentFixture<MailAccountFormDialogComponent>,
    text: string,
  ): Promise<void> {
    const element = fixture.nativeElement as HTMLElement;
    const trigger = element.querySelector('.mat-mdc-select-trigger') as HTMLElement | null;
    trigger?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    const option = Array.from(document.querySelectorAll('mat-option')).find(
      (candidate) => candidate.textContent?.trim() === text,
    );
    expect(option, `option "${text}"`).toBeTruthy();
    (option as HTMLElement).click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function selectOptions(fixture: ComponentFixture<MailAccountFormDialogComponent>): string[] {
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;
    return select.options.map((option) => option.viewValue);
  }

  it('validates required non-blank name, email, description max length and group on create without sending', () => {
    const { fixture } = setup({ mode: 'create', groups: TREE });
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('h2')?.textContent?.trim()).toBe('New mail account');
    expect(nameInput(element).value).toBe('');
    expect(emailInput(element).value).toBe('');
    expect(descriptionInput(element).value).toBe('');
    expect(submitButton(element).textContent?.trim()).toBe('Create account');
    expect(element.querySelector('app-user-group-select')).not.toBeNull();

    setInputValue(nameInput(element), '   ');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/mailbox/accounts');
    expect(alerts(element)).toEqual(['Required field', 'Required field', 'Required field']);

    setInputValue(nameInput(element), 'a'.repeat(121));
    setInputValue(emailInput(element), 'invalid-email');
    setInputValue(descriptionInput(element), 'd'.repeat(501));
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/mailbox/accounts');
    expect(alerts(element)).toEqual([
      'Out of range',
      'Invalid format',
      'Out of range',
      'Required field',
    ]);

    setInputValue(nameInput(element), 'Support');
    setInputValue(emailInput(element), 'a'.repeat(321));
    setInputValue(descriptionInput(element), 'Descripción válida');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/mailbox/accounts');
    expect(alerts(element)).toEqual(['Out of range', 'Required field']);

    setInputValue(emailInput(element), 'support@example.com');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/mailbox/accounts');
    expect(alerts(element)).toEqual(['Required field']);
  });

  it('creates an account with trimmed name, email and description, selected visible group, CSRF, context and closes with the response', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create', groups: TREE });
    const element = fixture.nativeElement as HTMLElement;

    setInputValue(nameInput(element), '  Support  ');
    setInputValue(emailInput(element), '  support@example.com  ');
    setInputValue(descriptionInput(element), '  Support mailbox  ');
    await chooseOption(fixture, 'Operaciones');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mailbox/accounts');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual({
      name: 'Support',
      email: 'support@example.com',
      description: 'Support mailbox',
      groupId: 2,
    });
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBeInstanceOf(FormGroup);
    expect(request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBeNull();

    const saved = accountResponse({ id: 11, status: 'PENDING_AUTH', version: 1 });
    request.flush(saved);
    expect(dialogRef.close).toHaveBeenCalledWith(saved);
  });

  it('omits an empty description when creating an account', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create', groups: TREE });
    const element = fixture.nativeElement as HTMLElement;

    setInputValue(nameInput(element), 'Support');
    setInputValue(emailInput(element), 'support@example.com');
    setInputValue(descriptionInput(element), '   ');
    await chooseOption(fixture, 'Operaciones');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mailbox/accounts');
    expect(request.request.body).toEqual({
      name: 'Support',
      email: 'support@example.com',
      groupId: 2,
    });
    request.flush(accountResponse({ id: 11, status: 'PENDING_AUTH', version: 1 }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('shows 400 field errors next to name, email and description and keeps the dialog open', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create', groups: TREE });
    const element = fixture.nativeElement as HTMLElement;

    setInputValue(nameInput(element), 'Support');
    setInputValue(emailInput(element), 'support@example.com');
    await chooseOption(fixture, 'Dirección');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/mailbox/accounts').flush(
      {
        code: 'VALIDATION_ERROR',
        fieldErrors: [
          { field: 'name', code: 'REQUIRED' },
          { field: 'email', code: 'PATTERN' },
          { field: 'description', code: 'SIZE' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(alerts(element)).toEqual(['Required field', 'Invalid format', 'Out of range']);
    expect(dialogRef.close).not.toHaveBeenCalled();
  });

  it('shows 409 MAIL_ACCOUNT_EMAIL_DUPLICATED through the central interceptor, keeps values and the dialog open', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create', groups: TREE });
    const element = fixture.nativeElement as HTMLElement;

    setInputValue(nameInput(element), 'Support');
    setInputValue(emailInput(element), 'support@example.com');
    setInputValue(descriptionInput(element), 'Support mailbox');
    await chooseOption(fixture, 'Operaciones');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts')
      .flush(
        { code: 'MAIL_ACCOUNT_EMAIL_DUPLICATED' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(notifications.showErrorCode).toHaveBeenCalledWith('MAIL_ACCOUNT_EMAIL_DUPLICATED');
    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(nameInput(element).value).toBe('Support');
    expect(emailInput(element).value).toBe('support@example.com');
    expect(descriptionInput(element).value).toBe('Support mailbox');
  });

  it('closes the dialog when the create request fails with 404', async () => {
    const { fixture, dialogRef } = setup({ mode: 'create', groups: TREE });
    const element = fixture.nativeElement as HTMLElement;

    setInputValue(nameInput(element), 'Support');
    setInputValue(emailInput(element), 'support@example.com');
    await chooseOption(fixture, 'Operaciones');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
  });

  it('edits name, description and status with the stored version, readonly email and closes with the saved account', async () => {
    const data: MailAccountFormDialogData = {
      mode: 'edit',
      account: normalizedAccount({ description: '  Initial description  ' }),
    };
    const { fixture, dialogRef } = setup(data);
    const element = fixture.nativeElement as HTMLElement;
    const editVersion = TestBed.inject(EditVersionService);

    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Edit mail account');
    expect(nameInput(element).value).toBe('Support');
    expect(emailInput(element).value).toBe('support@example.com');
    expect(emailInput(element).readOnly).toBe(true);
    expect(descriptionInput(element).value).toBe('Initial description');
    expect(editVersion.get('mail-account:5')).toBe(3);
    expect(element.querySelector('app-user-group-select')).toBeNull();

    setInputValue(nameInput(element), '  Renamed  ');
    setInputValue(descriptionInput(element), '  Edited description  ');
    await chooseOption(fixture, 'Disabled');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual({
      name: 'Renamed',
      description: 'Edited description',
      status: 'DISABLED',
      version: 3,
    });
    expect(request.request.body).not.toHaveProperty('email');
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBeInstanceOf(FormGroup);
    expect(typeof request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBe('function');

    const saved = accountResponse({ status: 'DISABLED', version: 4 });
    request.flush(saved);
    expect(dialogRef.close).toHaveBeenCalledWith(saved);
    expect(editVersion.get('mail-account:5')).toBe(4);
  });

  it('omits the description when emptied on edit and never sends the email', async () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      account: normalizedAccount({ description: 'Initial description' }),
    });
    const element = fixture.nativeElement as HTMLElement;

    setInputValue(descriptionInput(element), '   ');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(request.request.body).toEqual({
      name: 'Support',
      status: 'CONNECTED',
      version: 3,
    });
    expect(request.request.body).not.toHaveProperty('email');
    request.flush(accountResponse({ description: undefined, version: 4 }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('offers DISABLED and PENDING_AUTH for a DISABLED account without previous connection even when it has email', () => {
    const { fixture } = setup({
      mode: 'edit',
      account: normalizedAccount({
        status: 'DISABLED',
        email: 'support@example.com',
        connectedAt: undefined,
      }),
    });

    expect(selectOptions(fixture)).toEqual(['Disabled', 'Pending connection']);
  });

  it('offers DISABLED and CONNECTED for a DISABLED account with previous connection', () => {
    const { fixture } = setup({
      mode: 'edit',
      account: normalizedAccount({ status: 'DISABLED' }),
    });

    expect(selectOptions(fixture)).toEqual(['Disabled', 'Connected']);
  });

  it('offers the current status and DISABLED for CONNECTED and ERROR accounts', () => {
    const connected = setup({ mode: 'edit', account: normalizedAccount() });
    expect(selectOptions(connected.fixture)).toEqual(['Connected', 'Disabled']);

    TestBed.resetTestingModule();
    const errored = setup({
      mode: 'edit',
      account: normalizedAccount({ status: 'ERROR', lastErrorMessage: 'MAIL_ACCOUNT_EMAIL_MISMATCH' }),
    });
    expect(selectOptions(errored.fixture)).toEqual(['Error', 'Disabled']);
  });

  it('reloads the version on OPTIMISTIC_LOCK_CONFLICT, keeps values and retries with the new version', () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      account: normalizedAccount(),
    });
    const element = fixture.nativeElement as HTMLElement;
    const editVersion = TestBed.inject(EditVersionService);

    setInputValue(nameInput(element), 'Renamed');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledWith(
      expect.objectContaining({ messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT' }),
    );
    httpMock.expectOne('/api/v1/mailbox/accounts/5').flush(
      accountResponse({ name: 'Server name', version: 8 }),
    );
    fixture.detectChanges();

    expect(editVersion.get('mail-account:5')).toBe(8);
    expect(nameInput(element).value).toBe('Renamed');
    expect(dialogRef.close).not.toHaveBeenCalled();

    submitButton(element).click();
    fixture.detectChanges();
    const retry = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(retry.request.method).toBe('PUT');
    expect(retry.request.body).toEqual({
      name: 'Renamed',
      status: 'CONNECTED',
      version: 8,
    });
    retry.flush(accountResponse({ name: 'Renamed', version: 9 }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('shows a translated state transition error on 409 and keeps the dialog open', () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      account: normalizedAccount(),
    });
    const element = fixture.nativeElement as HTMLElement;

    submitButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush(
        { code: 'MAIL_ACCOUNT_INVALID_STATE_TRANSITION' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(notifications.showErrorCode).toHaveBeenCalledWith(
      'MAIL_ACCOUNT_INVALID_STATE_TRANSITION',
    );
    expect(confirmDialog.confirm).not.toHaveBeenCalled();
    expect(dialogRef.close).not.toHaveBeenCalled();
  });

  it('closes the edit dialog on 403 or 404 navigation errors', () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      account: normalizedAccount(),
    });
    const element = fixture.nativeElement as HTMLElement;

    submitButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/mailbox/accounts/5')
      .flush({ code: 'FORBIDDEN' }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('loads the current version when the account has no version before sending the update', () => {
    const { fixture, dialogRef } = setup({
      mode: 'edit',
      account: normalizedAccount({ version: undefined }),
    });
    const element = fixture.nativeElement as HTMLElement;
    const editVersion = TestBed.inject(EditVersionService);

    expect(editVersion.get('mail-account:5')).toBeNull();
    submitButton(element).click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/mailbox/accounts/5').flush(accountResponse({ version: 6 }));
    fixture.detectChanges();
    expect(editVersion.get('mail-account:5')).toBe(6);

    submitButton(element).click();
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/mailbox/accounts/5');
    expect(request.request.body).toEqual({
      name: 'Support',
      status: 'CONNECTED',
      version: 6,
    });
    request.flush(accountResponse({ version: 7 }));
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('cancels without sending any request', () => {
    const { fixture, dialogRef } = setup({ mode: 'create', groups: TREE });
    const element = fixture.nativeElement as HTMLElement;

    const cancel = Array.from(element.querySelectorAll('button')).find(
      (button) => button.textContent?.trim() === 'Cancel',
    ) as HTMLButtonElement;
    cancel.click();
    httpMock.expectNone('/api/v1/mailbox/accounts');
    expect(dialogRef.close).toHaveBeenCalledWith();
  });
});
