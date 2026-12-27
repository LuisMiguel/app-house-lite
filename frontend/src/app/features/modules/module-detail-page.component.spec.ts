import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { FormGroup } from '@angular/forms';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { ModuleResponse } from '../../core/api/generated/models/module-response';
import { AccessService } from '../../core/access.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { FIELD_ERRORS_CONTROL, OPTIMISTIC_LOCK_RELOAD } from '../../core/errors/error-context';
import { SessionService } from '../../core/auth-session/session.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { ModuleDetailPageComponent } from './module-detail-page.component';

function moduleResponse(overrides: Partial<ModuleResponse> = {}): ModuleResponse {
  return {
    id: 2,
    code: 'mailbox',
    name: 'Mailbox',
    description: 'Mailbox module',
    active: true,
    version: 3,
    ...overrides,
  };
}

function setInputValue(
  element: HTMLInputElement | HTMLTextAreaElement,
  value: string,
): void {
  element.value = value;
  element.dispatchEvent(new Event('input'));
}

describe('ModuleDetailPageComponent', () => {
  let httpMock: HttpTestingController;
  let access: {
    canWrite: ReturnType<typeof vi.fn>;
    reload: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let snackBar: { open: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    access = {
      canWrite: vi.fn(() => true),
      reload: vi.fn(() => of(undefined)),
    };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    snackBar = { open: vi.fn() };
    TestBed.configureTestingModule({
      imports: [ModuleDetailPageComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: AccessService, useValue: access },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token' } },
        { provide: SessionService, useValue: { handleUnauthorized: vi.fn() } },
        { provide: MatSnackBar, useValue: snackBar },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  function create(code: string) {
    const fixture = TestBed.createComponent(ModuleDetailPageComponent);
    fixture.componentRef.setInput('code', code);
    fixture.detectChanges();
    return fixture;
  }

  function submitButton(element: HTMLElement): HTMLButtonElement {
    return element.querySelector('button[type="submit"]') as HTMLButtonElement;
  }

  it('loads the module, shows the read-only detail for READER and registers the version', () => {
    access.canWrite.mockReturnValue(false);
    const fixture = create('users');
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    const request = httpMock.expectOne('/api/v1/modules/users');
    expect(request.request.method).toBe('GET');
    request.flush(moduleResponse({ code: 'users', name: 'Users', description: 'Users module' }));
    fixture.detectChanges();

    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Module details');
    const backLink = element.querySelector('a');
    expect(backLink?.getAttribute('href')).toBe('/mantenimiento/modulos');
    expect(backLink?.textContent).toContain('Back to list');
    expect(element.querySelector('.app-module-detail__read-only')?.textContent).toContain(
      'You have read-only access to this module.',
    );
    const text = element.textContent ?? '';
    expect(text).toContain('users');
    expect(text).toContain('Users module');
    expect(text).toContain('Active');
    expect(element.querySelector('form')).toBeNull();
    expect(element.querySelector('button[type="submit"]')).toBeNull();
    const labels = [...element.querySelectorAll('button')].map((button) =>
      (button.textContent ?? '').trim(),
    );
    expect(labels.some((label) => /create|new|delete|remove|save/i.test(label))).toBe(false);
    expect(TestBed.inject(EditVersionService).get('module:users')).toBe(3);
  });

  it('shows an error state and retries the detail request', () => {
    access.canWrite.mockReturnValue(false);
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;

    httpMock
      .expectOne('/api/v1/modules/mailbox')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The modules could not be loaded.',
    );

    const retryButton = [...element.querySelectorAll('app-error-state button')][0] as HTMLButtonElement;
    retryButton.click();
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')).toBeNull();
    expect(element.querySelector('dl')?.textContent).toContain('Mailbox');
  });

  it('renders the edit form for ADMIN with a locked code and no system explanation', () => {
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;

    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    const form = element.querySelector('form');
    expect(form).not.toBeNull();
    expect(element.querySelector('.app-module-detail__read-only')).toBeNull();

    const codeInput = element.querySelector('input[readonly]') as HTMLInputElement;
    expect(codeInput).not.toBeNull();
    expect(codeInput.value).toBe('mailbox');
    expect(codeInput.hasAttribute('disabled')).toBe(false);

    const nameInput = element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
    expect(nameInput.value).toBe('Mailbox');
    expect(nameInput.disabled).toBe(false);
    const descriptionInput = element.querySelector(
      'textarea[formcontrolname="description"]',
    ) as HTMLTextAreaElement;
    expect(descriptionInput.value).toBe('Mailbox module');

    const switchButton = element.querySelector('button[role="switch"]') as HTMLButtonElement;
    expect(switchButton.disabled).toBe(false);
    expect(switchButton.getAttribute('aria-checked')).toBe('true');
    expect(switchButton.getAttribute('aria-describedby')).toBeFalsy();
    expect(element.querySelector('#module-system-protected')).toBeNull();
    expect(element.querySelectorAll('app-field-error')).toHaveLength(2);
    expect(element.querySelectorAll('button[type="submit"]')).toHaveLength(1);
  });

  it.each(['users', 'groups', 'modules', 'access-logs'])(
    'disables the active switch with an explanation for system module %s',
    (code) => {
      const fixture = create(code);
      const element = fixture.nativeElement as HTMLElement;

      httpMock.expectOne(`/api/v1/modules/${code}`).flush(moduleResponse({ code }));
      fixture.detectChanges();

      const switchButton = element.querySelector('button[role="switch"]') as HTMLButtonElement;
      expect(switchButton.disabled).toBe(true);
      expect(switchButton.getAttribute('aria-describedby')).toBe('module-system-protected');
      const hint = element.querySelector('#module-system-protected');
      expect(hint?.textContent?.trim()).toBe('System modules cannot be deactivated.');
      const nameInput = element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
      expect(nameInput.disabled).toBe(false);
      expect(nameInput.hasAttribute('readonly')).toBe(false);
    },
  );

  it('validates name and description on the client without sending the request', () => {
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    const nameInput = element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
    const descriptionInput = element.querySelector(
      'textarea[formcontrolname="description"]',
    ) as HTMLTextAreaElement;

    setInputValue(nameInput, '   ');
    setInputValue(descriptionInput, 'x'.repeat(501));
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    httpMock.expectNone({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    let alerts = [...element.querySelectorAll('app-field-error [role="alert"]')].map((node) =>
      node.textContent?.trim(),
    );
    expect(alerts).toContain('Required field');
    expect(alerts).toContain('Out of range');

    setInputValue(nameInput, 'a'.repeat(121));
    setInputValue(descriptionInput, '');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    httpMock.expectNone({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    alerts = [...element.querySelectorAll('app-field-error [role="alert"]')].map((node) =>
      node.textContent?.trim(),
    );
    expect(alerts).toEqual(['Out of range']);
  });

  it('sends the trimmed values with version, disables the button while saving, updates version and reloads access', () => {
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    const nameInput = element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
    const descriptionInput = element.querySelector(
      'textarea[formcontrolname="description"]',
    ) as HTMLTextAreaElement;
    setInputValue(nameInput, '  Mailbox 2  ');
    setInputValue(descriptionInput, '  Updated description  ');
    fixture.detectChanges();

    const button = submitButton(element);
    button.click();
    fixture.detectChanges();

    const request = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual({
      name: 'Mailbox 2',
      description: 'Updated description',
      active: true,
      version: 3,
    });
    expect((request.request.body as Record<string, unknown>)['code']).toBeUndefined();
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBeInstanceOf(FormGroup);
    expect(typeof request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBe('function');
    expect(button.disabled).toBe(true);
    expect(button.textContent?.trim()).toBe('Saving…');

    request.flush(
      moduleResponse({ name: 'Mailbox 2', description: 'Updated description', version: 4 }),
    );
    fixture.detectChanges();

    expect(submitButton(element).disabled).toBe(false);
    expect(submitButton(element).textContent?.trim()).toBe('Save');
    expect(nameInput.value).toBe('Mailbox 2');
    expect(TestBed.inject(EditVersionService).get('module:mailbox')).toBe(4);
    expect(access.reload).toHaveBeenCalledTimes(1);

    setInputValue(descriptionInput, '   ');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();
    const second = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    expect(second.request.body).toEqual({
      name: 'Mailbox 2',
      description: '',
      active: true,
      version: 4,
    });
    second.flush(moduleResponse({ name: 'Mailbox 2', description: '', version: 5 }));
    fixture.detectChanges();
    expect(TestBed.inject(EditVersionService).get('module:mailbox')).toBe(5);
  });

  it('confirms deactivation of a business module, reverts on cancel and does not confirm reactivation', () => {
    confirmDialog.confirm.mockReturnValue(of(false));
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    const switchButton = element.querySelector('button[role="switch"]') as HTMLButtonElement;
    switchButton.click();
    fixture.detectChanges();
    expect(switchButton.getAttribute('aria-checked')).toBe('false');

    submitButton(element).click();
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'modules.confirm.deactivateTitle',
      messageKey: 'modules.confirm.deactivateMessage',
      confirmTone: 'warn',
    });
    httpMock.expectNone({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    expect(switchButton.getAttribute('aria-checked')).toBe('true');

    confirmDialog.confirm.mockReturnValue(of(true));
    switchButton.click();
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    const put = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    expect(put.request.body).toMatchObject({ active: false, version: 3 });
    put.flush(moduleResponse({ active: false, version: 4 }));
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledTimes(2);
    expect(switchButton.getAttribute('aria-checked')).toBe('false');

    switchButton.click();
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();
    const reactivate = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    expect(reactivate.request.body).toMatchObject({ active: true, version: 4 });
    expect(confirmDialog.confirm).toHaveBeenCalledTimes(2);
    reactivate.flush(moduleResponse({ active: true, version: 5 }));
    fixture.detectChanges();
  });

  it('shows 400 field errors next to the controls and clears previous server errors on the next save', () => {
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    const nameInput = element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
    setInputValue(nameInput, 'Typed name');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();

    const put = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    put.flush(
      {
        status: 400,
        code: 'VALIDATION_ERROR',
        fieldErrors: [
          { field: 'name', code: 'SIZE' },
          { field: 'description', code: 'PATTERN' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    const alerts = [...element.querySelectorAll('app-field-error [role="alert"]')].map((node) =>
      node.textContent?.trim(),
    );
    expect(alerts).toEqual(['Out of range', 'Invalid format']);
    expect(submitButton(element).disabled).toBe(false);

    submitButton(element).click();
    fixture.detectChanges();
    expect(element.querySelectorAll('app-field-error [role="alert"]')).toHaveLength(0);

    const retry = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    retry.flush(moduleResponse({ name: 'Typed name', version: 4 }));
    fixture.detectChanges();
    expect(element.querySelectorAll('app-field-error [role="alert"]')).toHaveLength(0);
  });

  it('translates 409 SYSTEM_MODULE_PROTECTED through the central notification', () => {
    const fixture = create('users');
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/modules/users').flush(moduleResponse({ code: 'users' }));
    fixture.detectChanges();

    submitButton(element).click();
    fixture.detectChanges();
    const put = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/users' });
    put.flush(
      { status: 409, code: 'SYSTEM_MODULE_PROTECTED' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(snackBar.open).toHaveBeenCalledWith(
      'System modules cannot be deactivated',
      'Close',
      expect.anything(),
    );
    expect(submitButton(element).disabled).toBe(false);
  });

  it('reloads baseline and version after OPTIMISTIC_LOCK_CONFLICT without losing typed values', () => {
    confirmDialog.confirm.mockReturnValue(of(true));
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    const nameInput = element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
    const descriptionInput = element.querySelector(
      'textarea[formcontrolname="description"]',
    ) as HTMLTextAreaElement;
    setInputValue(nameInput, 'Typed name');
    setInputValue(descriptionInput, 'Typed description');
    fixture.detectChanges();
    expect(nameInput.classList.contains('ng-dirty')).toBe(true);

    submitButton(element).click();
    fixture.detectChanges();
    const first = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    expect(first.request.body).toMatchObject({ version: 3 });
    first.flush(
      { status: 409, code: 'OPTIMISTIC_LOCK_CONFLICT' },
      { status: 409, statusText: 'Conflict' },
    );

    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'shared.dialog.conflictTitle',
      messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
      confirmKey: 'shared.actions.reload',
      cancelKey: 'shared.actions.cancel',
      confirmTone: 'warn',
    });
    const reload = httpMock.expectOne('/api/v1/modules/mailbox');
    expect(reload.request.method).toBe('GET');
    reload.flush(
      moduleResponse({
        name: 'Server name',
        description: 'Server description',
        version: 4,
      }),
    );
    fixture.detectChanges();

    expect(nameInput.value).toBe('Typed name');
    expect(descriptionInput.value).toBe('Typed description');
    expect(nameInput.classList.contains('ng-dirty')).toBe(true);
    expect(TestBed.inject(EditVersionService).get('module:mailbox')).toBe(4);

    const dialogsBefore = confirmDialog.confirm.mock.calls.length;
    submitButton(element).click();
    fixture.detectChanges();
    const second = httpMock.expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' });
    expect(second.request.body).toEqual({
      name: 'Typed name',
      description: 'Typed description',
      active: true,
      version: 4,
    });
    second.flush(
      moduleResponse({
        name: 'Typed name',
        description: 'Typed description',
        version: 5,
      }),
    );
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledTimes(dialogsBefore);
    expect(TestBed.inject(EditVersionService).get('module:mailbox')).toBe(5);
    expect(access.reload).toHaveBeenCalledTimes(1);
  });

  it('does not reload after a cancelled OPTIMISTIC_LOCK_CONFLICT dialog', () => {
    confirmDialog.confirm.mockReturnValue(of(false));
    const fixture = create('mailbox');
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/modules/mailbox').flush(moduleResponse());
    fixture.detectChanges();

    const nameInput = element.querySelector('input[formcontrolname="name"]') as HTMLInputElement;
    setInputValue(nameInput, 'Typed name');
    fixture.detectChanges();
    submitButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne({ method: 'PUT', url: '/api/v1/modules/mailbox' })
      .flush(
        { status: 409, code: 'OPTIMISTIC_LOCK_CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledTimes(1);
    httpMock.expectNone('/api/v1/modules/mailbox');
    expect(nameInput.value).toBe('Typed name');
    expect(TestBed.inject(EditVersionService).get('module:mailbox')).toBe(3);
  });
});
