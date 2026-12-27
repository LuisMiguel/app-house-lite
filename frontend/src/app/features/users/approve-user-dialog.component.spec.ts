import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { type ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatSelect, type MatSelectChange } from '@angular/material/select';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UserDetailResponse } from '../../core/api/generated/models/user-detail-response';
import { AccessService } from '../../core/access.service';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { NotificationService } from '../../core/errors/notification.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import {
  ApproveUserDialogComponent,
  type ApproveUserDialogData,
} from './approve-user-dialog.component';
import { UserGroupSelectComponent } from './user-group-select.component';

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

function pendingUser(overrides: Partial<UserDetailResponse> = {}): UserDetailResponse {
  return {
    id: 7,
    email: 'pending@example.com',
    firstName: 'Pending',
    lastName: 'User',
    status: 'PENDING',
    version: 1,
    modules: [
      { code: 'users', name: 'Users', role: 'NO_ACCESS' },
      { code: 'groups', name: 'Groups', role: 'NO_ACCESS' },
      { code: 'mailbox', name: 'Mailbox', role: 'NO_ACCESS' },
    ],
    ...overrides,
  };
}

function selectByAriaLabel(
  fixture: ComponentFixture<ApproveUserDialogComponent>,
  label: string,
): MatSelect {
  const match = fixture.debugElement
    .queryAll(By.directive(MatSelect))
    .map((debugElement) => debugElement.componentInstance as MatSelect)
    .find((select) => select.ariaLabel === label);
  if (!match) {
    throw new Error(`Select with aria-label "${label}" not found`);
  }
  return match;
}

function emitSelection(select: MatSelect, value: unknown): void {
  select.selectionChange.emit({ value, source: select } as MatSelectChange);
}

function buttonByText(element: HTMLElement, label: string): HTMLButtonElement | null {
  return (
    Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find(
      (button) => button.textContent?.trim() === label,
    ) ?? null
  );
}

describe('ApproveUserDialogComponent', () => {
  let httpMock: HttpTestingController;
  let dialogRef: { close: ReturnType<typeof vi.fn> };
  let notifications: {
    showErrorCode: ReturnType<typeof vi.fn>;
    showErrorKey: ReturnType<typeof vi.fn>;
    showSuccessKey: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let access: { role: ReturnType<typeof vi.fn> };
  let ownRoles: Record<string, string>;

  function configure(data: ApproveUserDialogData): ComponentFixture<ApproveUserDialogComponent> {
    dialogRef = { close: vi.fn() };
    notifications = {
      showErrorCode: vi.fn(),
      showErrorKey: vi.fn(),
      showSuccessKey: vi.fn(),
    };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    ownRoles = { users: 'ADMIN', groups: 'READER' };
    access = { role: vi.fn((code: string) => ownRoles[code] ?? 'NO_ACCESS') };

    TestBed.configureTestingModule({
      imports: [ApproveUserDialogComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token' } },
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: AccessService, useValue: access },
        { provide: SessionService, useValue: { handleUnauthorized: vi.fn() } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ApproveUserDialogComponent);
    fixture.detectChanges();
    return fixture;
  }

  afterEach(() => {
    httpMock.verify();
  });

  function defaultData(overrides: Partial<ApproveUserDialogData> = {}): ApproveUserDialogData {
    return { user: pendingUser(), groups: TREE, isSelf: false, ...overrides };
  }

  async function selectGroup(
    fixture: ComponentFixture<ApproveUserDialogComponent>,
    groupId: number,
  ): Promise<void> {
    const groupSelect = fixture.debugElement.query(By.directive(UserGroupSelectComponent))
      .componentInstance as UserGroupSelectComponent;
    groupSelect.selectionChange.emit(groupId);
    fixture.detectChanges();
    await fixture.whenStable();
  }

  it('requires a group to enable submission and sends only assigned roles', async () => {
    const saved = pendingUser({
      status: 'APPROVED',
      version: 2,
      groupId: 1,
      modules: [
        { code: 'users', name: 'Users', role: 'NO_ACCESS' },
        { code: 'groups', name: 'Groups', role: 'READER' },
        { code: 'mailbox', name: 'Mailbox', role: 'NO_ACCESS' },
      ],
    });
    const fixture = configure(defaultData());
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const submit = buttonByText(element, 'Approve');
    expect(submit).not.toBeNull();
    expect(submit?.disabled).toBe(true);

    await selectGroup(fixture, 1);
    expect(buttonByText(element, 'Approve')?.disabled).toBe(false);

    const groupsSelect = selectByAriaLabel(fixture, 'Role in Groups');
    expect(groupsSelect.options.map((option) => [option.value, option.disabled])).toEqual([
      ['NO_ACCESS', false],
      ['READER', false],
      ['ADMIN', true],
    ]);
    emitSelection(groupsSelect, 'READER');
    fixture.detectChanges();

    buttonByText(element, 'Approve')?.click();
    fixture.detectChanges();
    const request = httpMock.expectOne(
      (candidate) =>
        candidate.method === 'POST' && candidate.url === '/api/v1/users/7/approve',
    );
    expect(request.request.body).toEqual({
      groupId: 1,
      modules: { groups: 'READER' },
    });
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    request.flush(saved);
    expect(dialogRef.close).toHaveBeenCalledWith(saved);
  });

  it('applies the same matrix limits and absent-module rule with self protection', async () => {
    const fixture = configure(
      defaultData({
        isSelf: true,
        user: pendingUser({
          modules: [
            { code: 'users', name: 'Users', role: 'NO_ACCESS' },
            { code: 'mailbox', name: 'Mailbox', role: 'NO_ACCESS' },
          ],
        }),
      }),
    );
    await fixture.whenStable();

    const usersSelect = selectByAriaLabel(fixture, 'Role in Users');
    expect(usersSelect.options.map((option) => [option.value, option.disabled])).toEqual([
      ['NO_ACCESS', true],
      ['READER', true],
      ['ADMIN', false],
    ]);
    const mailboxSelect = selectByAriaLabel(fixture, 'Role in Mailbox');
    expect(mailboxSelect.options.map((option) => [option.value, option.disabled])).toEqual([
      ['NO_ACCESS', false],
      ['READER', true],
      ['ADMIN', true],
    ]);
  });

  it('keeps the dialog open and maps group validation errors on 400', async () => {
    const fixture = configure(defaultData());
    await selectGroup(fixture, 1);
    const element = fixture.nativeElement as HTMLElement;
    buttonByText(element, 'Approve')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne((candidate) => candidate.method === 'POST')
      .flush(
        {
          code: 'VALIDATION_ERROR',
          fieldErrors: [{ field: 'groupId', code: 'REQUIRED' }],
        },
        { status: 400, statusText: 'Bad Request' },
      );
    fixture.detectChanges();

    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(element.textContent).toContain('Required field');
  });

  it('keeps the dialog open with a translated notice on non-navigation errors', async () => {
    const fixture = configure(defaultData());
    await selectGroup(fixture, 1);
    const element = fixture.nativeElement as HTMLElement;
    buttonByText(element, 'Approve')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne((candidate) => candidate.method === 'POST')
      .flush(
        { code: 'INVALID_STATE_TRANSITION' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(notifications.showErrorCode).toHaveBeenCalledWith('INVALID_STATE_TRANSITION');
    expect(buttonByText(element, 'Approve')?.disabled).toBe(false);
  });

  it('closes on errors that navigate to a uniform error screen', async () => {
    const fixture = configure(defaultData());
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await selectGroup(fixture, 1);
    const element = fixture.nativeElement as HTMLElement;
    buttonByText(element, 'Approve')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne((candidate) => candidate.method === 'POST')
      .flush({ code: 'ROLE_EXCEEDS_OWN' }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledWith();
    expect(navigate).toHaveBeenCalledWith(['/forbidden'], {
      state: { code: 'ROLE_EXCEEDS_OWN' },
    });
  });

  it('cancels without sending a request', () => {
    const fixture = configure(defaultData());
    const element = fixture.nativeElement as HTMLElement;
    buttonByText(element, 'Cancel')?.click();
    httpMock.expectNone((request) => request.method === 'POST');
    expect(dialogRef.close).toHaveBeenCalledWith();
  });
});
