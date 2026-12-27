import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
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
  GroupFormDialogComponent,
  type GroupFormDialogData,
} from './group-form-dialog.component';
import type { GroupNode } from './group-tree';

const EDIT_NODE: GroupNode = {
  id: 2,
  name: 'Child',
  description: 'Child group',
  parentId: 1,
  createdAt: '2026-01-02T00:00:00Z',
  version: 3,
  children: [],
};

function setValue(element: HTMLInputElement | HTMLTextAreaElement, value: string): void {
  element.value = value;
  element.dispatchEvent(new Event('input'));
}

describe('GroupFormDialogComponent', () => {
  let httpMock: HttpTestingController;
  let notifications: { showErrorCode: ReturnType<typeof vi.fn>; showErrorKey: ReturnType<typeof vi.fn> };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let session: { handleUnauthorized: ReturnType<typeof vi.fn> };
  let router: { navigate: ReturnType<typeof vi.fn> };

  function setup(data: GroupFormDialogData) {
    notifications = { showErrorCode: vi.fn(), showErrorKey: vi.fn() };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    session = { handleUnauthorized: vi.fn() };
    router = { navigate: vi.fn().mockResolvedValue(true) };
    const dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [GroupFormDialogComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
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
    const fixture = TestBed.createComponent(GroupFormDialogComponent);
    fixture.detectChanges();
    return { fixture, dialogRef };
  }

  afterEach(() => {
    httpMock.verify();
  });

  function inputs(element: HTMLElement) {
    return {
      name: element.querySelector('input[formcontrolname="name"]') as HTMLInputElement,
      description: element.querySelector(
        'textarea[formcontrolname="description"]',
      ) as HTMLTextAreaElement,
      submit: element.querySelector('button[type="submit"]') as HTMLButtonElement,
      cancel: element.querySelector('button[type="button"]') as HTMLButtonElement,
    };
  }

  it('validates required non-blank name and maximum lengths on create without sending', () => {
    const { fixture } = setup({ mode: 'create', parentId: 1 });
    const element = fixture.nativeElement as HTMLElement;
    const fields = inputs(element);

    expect(element.querySelector('h2')?.textContent?.trim()).toBe('New subgroup');
    expect(fields.name.value).toBe('');
    expect(fields.description.value).toBe('');
    expect(fields.submit.textContent?.trim()).toBe('Create');
    expect(fields.cancel.textContent?.trim()).toBe('Cancel');

    setValue(fields.name, '   ');
    setValue(fields.description, 'x'.repeat(501));
    fixture.detectChanges();
    fields.submit.click();
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/groups');
    const alerts = [...element.querySelectorAll('app-field-error [role="alert"]')].map((node) =>
      node.textContent?.trim(),
    );
    expect(alerts).toContain('Required field');
    expect(alerts).toContain('Out of range');

    setValue(fields.name, 'a'.repeat(121));
    setValue(fields.description, '');
    fixture.detectChanges();
    fields.submit.click();
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/groups');
    expect(
      [...element.querySelectorAll('app-field-error [role="alert"]')].map((node) =>
        node.textContent?.trim(),
      ),
    ).toEqual(['Out of range']);
  });

  it('creates a group under the parent with trimmed values, CSRF, context and closes with the saved group', () => {
    const { fixture, dialogRef } = setup({ mode: 'create', parentId: 7 });
    const element = fixture.nativeElement as HTMLElement;
    const fields = inputs(element);

    setValue(fields.name, '  Child  ');
    setValue(fields.description, '  Child group  ');
    fixture.detectChanges();
    fields.submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/groups');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual({
      name: 'Child',
      description: 'Child group',
      parentId: 7,
    });
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBeInstanceOf(FormGroup);
    expect(request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBeNull();
    expect(fields.submit.disabled).toBe(true);
    expect(fields.submit.textContent?.trim()).toBe('Saving…');

    const saved = { id: 5, name: 'Child', version: 2 };
    request.flush(saved);
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledWith(saved);
    expect(TestBed.inject(EditVersionService).get('group:5')).toBe(2);
    expect(fields.submit.disabled).toBe(false);
  });

  it('updates a group with the version from EditVersionService and the optimistic lock reload callback', () => {
    const { fixture, dialogRef } = setup({ mode: 'edit', node: EDIT_NODE });
    const element = fixture.nativeElement as HTMLElement;
    const fields = inputs(element);
    const versions = TestBed.inject(EditVersionService);

    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Edit group');
    expect(fields.name.value).toBe('Child');
    expect(fields.description.value).toBe('Child group');
    expect(fields.submit.textContent?.trim()).toBe('Save');
    expect(versions.get('group:2')).toBe(3);
    versions.set('group:2', 7);

    setValue(fields.name, '  Renamed  ');
    setValue(fields.description, '  New description  ');
    fixture.detectChanges();
    fields.submit.click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/groups/2');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual({
      name: 'Renamed',
      description: 'New description',
      version: 7,
    });
    expect(request.request.context.get(FIELD_ERRORS_CONTROL)).toBeInstanceOf(FormGroup);
    expect(typeof request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBe('function');

    const saved = { id: 2, name: 'Renamed', version: 8 };
    request.flush(saved);
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledWith(saved);
    expect(versions.get('group:2')).toBe(8);
  });

  it('applies 400 field errors to the form and clears them before the next save', () => {
    const { fixture, dialogRef } = setup({ mode: 'edit', node: EDIT_NODE });
    const element = fixture.nativeElement as HTMLElement;
    const fields = inputs(element);

    fields.submit.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/2').flush(
      {
        status: 400,
        code: 'VALIDATION_ERROR',
        message: 'internal backend message',
        fieldErrors: [{ field: 'name', code: 'REQUIRED', message: 'must not be blank' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(element.querySelector('app-field-error [role="alert"]')?.textContent).toContain(
      'Required field',
    );
    expect(element.textContent).not.toContain('internal backend message');

    setValue(fields.name, 'Valid name');
    fixture.detectChanges();
    fields.submit.click();
    fixture.detectChanges();

    expect(element.querySelector('app-field-error [role="alert"]')).toBeNull();
    const retry = httpMock.expectOne('/api/v1/groups/2');
    expect(retry.request.body).toMatchObject({ name: 'Valid name', version: 3 });
    retry.flush({ id: 2, name: 'Valid name', version: 4 });
    fixture.detectChanges();
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('shows GROUP_NAME_DUPLICATED through the central notification and keeps the dialog open', () => {
    const { fixture, dialogRef } = setup({ mode: 'edit', node: EDIT_NODE });
    const element = fixture.nativeElement as HTMLElement;
    const fields = inputs(element);

    fields.submit.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/2')
      .flush(
        { code: 'GROUP_NAME_DUPLICATED', message: 'duplicate raw backend message' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(notifications.showErrorCode).toHaveBeenCalledWith('GROUP_NAME_DUPLICATED');
    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(fields.submit.disabled).toBe(false);
    expect(element.textContent).not.toContain('duplicate raw backend message');
  });

  it('reloads only the version on OPTIMISTIC_LOCK_CONFLICT, keeps form values and allows retrying', () => {
    const { fixture, dialogRef } = setup({ mode: 'edit', node: EDIT_NODE });
    const element = fixture.nativeElement as HTMLElement;
    const fields = inputs(element);
    const versions = TestBed.inject(EditVersionService);

    setValue(fields.name, '  Edited  ');
    setValue(fields.description, '  Kept  ');
    fixture.detectChanges();
    fields.submit.click();
    fixture.detectChanges();

    httpMock
      .expectOne('/api/v1/groups/2')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT', message: 'conflict' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'shared.dialog.conflictTitle',
      messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
      confirmKey: 'shared.actions.reload',
      cancelKey: 'shared.actions.cancel',
      confirmTone: 'warn',
    });
    expect(dialogRef.close).not.toHaveBeenCalled();

    const versionRequest = httpMock.expectOne('/api/v1/groups/2');
    expect(versionRequest.request.method).toBe('GET');
    versionRequest.flush({ id: 2, name: 'Changed elsewhere', version: 12 });
    fixture.detectChanges();

    expect(versions.get('group:2')).toBe(12);
    expect(fields.name.value).toBe('  Edited  ');
    expect(fields.description.value).toBe('  Kept  ');
    expect(fields.submit.disabled).toBe(false);

    fields.submit.click();
    fixture.detectChanges();
    const retry = httpMock.expectOne('/api/v1/groups/2');
    expect(retry.request.method).toBe('PUT');
    expect(retry.request.body).toEqual({
      name: 'Edited',
      description: 'Kept',
      version: 12,
    });
    retry.flush({ id: 2, name: 'Edited', version: 13 });
    fixture.detectChanges();
    expect(dialogRef.close).toHaveBeenCalledWith({ id: 2, name: 'Edited', version: 13 });
  });

  it('closes the dialog without result when cancelling', () => {
    const { fixture, dialogRef } = setup({ mode: 'create', parentId: 1 });
    const element = fixture.nativeElement as HTMLElement;

    inputs(element).cancel.click();

    expect(dialogRef.close).toHaveBeenCalledWith();
  });

  it.each([
    { status: 401, code: 'UNAUTHORIZED', statusText: 'Unauthorized' },
    { status: 403, code: 'FORBIDDEN', statusText: 'Forbidden' },
    { status: 404, code: 'RESOURCE_NOT_FOUND', statusText: 'Not Found' },
  ])('closes the dialog on global navigation errors ($status $code)', ({ status, code, statusText }) => {
    const { fixture, dialogRef } = setup({ mode: 'create', parentId: 1 });
    const fields = inputs(fixture.nativeElement as HTMLElement);
    setValue(fields.name, 'Child');
    fixture.detectChanges();

    fields.submit.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups')
      .flush({ code }, { status, statusText });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledWith();
  });

  it('keeps the dialog open on CSRF_TOKEN_INVALID 403 errors', () => {
    const { fixture, dialogRef } = setup({ mode: 'create', parentId: 1 });
    const fields = inputs(fixture.nativeElement as HTMLElement);
    setValue(fields.name, 'Child');
    fixture.detectChanges();

    fields.submit.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups')
      .flush({ code: 'CSRF_TOKEN_INVALID' }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(fields.submit.disabled).toBe(false);
  });

  it('closes the dialog when the conflict version reload hits a navigation error', () => {
    const { fixture, dialogRef } = setup({ mode: 'edit', node: EDIT_NODE });
    const fields = inputs(fixture.nativeElement as HTMLElement);

    fields.submit.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/2')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/2')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledWith();
  });
});
