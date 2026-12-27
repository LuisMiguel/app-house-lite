import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { type ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { MatSelect, type MatSelectChange } from '@angular/material/select';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UserDetailResponse } from '../../core/api/generated/models/user-detail-response';
import { AccessService } from '../../core/access.service';
import { type SessionUser, SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { NotificationService } from '../../core/errors/notification.service';
import { PendingUsersService } from '../../core/users-pending/pending-users.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { ApproveUserDialogComponent } from './approve-user-dialog.component';
import { UserGroupSelectComponent } from './user-group-select.component';
import { UserDetailPageComponent } from './user-detail-page.component';

const ACTOR_EMAIL = 'admin@example.com';
const TARGET_EMAIL = 'target@example.com';
const CSRF_TOKEN = 'csrf-token';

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

function detailResponse(overrides: Partial<UserDetailResponse> = {}): UserDetailResponse {
  return {
    id: 7,
    email: TARGET_EMAIL,
    firstName: 'Target',
    lastName: 'User',
    groupId: 2,
    status: 'APPROVED',
    createdAt: '2026-01-10T10:00:00Z',
    approvedAt: '2026-01-11T10:00:00Z',
    lastAccessAt: undefined,
    version: 4,
    modules: [
      { code: 'users', name: 'Users', role: 'READER' },
      { code: 'groups', name: 'Groups', role: 'NO_ACCESS' },
      { code: 'mailbox', name: 'Mailbox', role: 'NO_ACCESS' },
    ],
    ...overrides,
  };
}

function setInputValue(element: HTMLInputElement, value: string): void {
  element.value = value;
  element.dispatchEvent(new Event('input'));
}

function buttonByText(element: HTMLElement, label: string): HTMLButtonElement | null {
  return (
    Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find(
      (button) => button.textContent?.trim() === label,
    ) ?? null
  );
}

function selectByAriaLabel(
  fixture: ComponentFixture<UserDetailPageComponent>,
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

describe('UserDetailPageComponent', () => {
  let httpMock: HttpTestingController;
  let notifications: {
    showErrorCode: ReturnType<typeof vi.fn>;
    showErrorKey: ReturnType<typeof vi.fn>;
    showSuccessKey: ReturnType<typeof vi.fn>;
  };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let access: {
    canWrite: ReturnType<typeof vi.fn>;
    role: ReturnType<typeof vi.fn>;
    reload: ReturnType<typeof vi.fn>;
  };
  let sessionUser: ReturnType<typeof signal<SessionUser | null>>;
  let pendingUsers: { refresh: ReturnType<typeof vi.fn> };
  let dialog: { open: ReturnType<typeof vi.fn> };
  let ownRoles: Record<string, string>;

  beforeEach(() => {
    ownRoles = { users: 'ADMIN', groups: 'READER' };
    notifications = {
      showErrorCode: vi.fn(),
      showErrorKey: vi.fn(),
      showSuccessKey: vi.fn(),
    };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    access = {
      canWrite: vi.fn(() => true),
      role: vi.fn((code: string) => ownRoles[code] ?? 'NO_ACCESS'),
      reload: vi.fn(() => of(undefined)),
    };
    sessionUser = signal<SessionUser | null>({
      email: ACTOR_EMAIL,
      firstName: 'Admin',
      lastName: 'User',
      group: 'Administradores',
    });
    pendingUsers = { refresh: vi.fn(() => of(undefined)) };
    dialog = {
      open: vi.fn(() => ({ afterClosed: () => of(undefined) })),
    };

    TestBed.configureTestingModule({
      imports: [UserDetailPageComponent],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: AccessService, useValue: access },
        {
          provide: SessionService,
          useValue: { user: sessionUser.asReadonly(), handleUnauthorized: vi.fn() },
        },
        { provide: CsrfTokenService, useValue: { getToken: () => CSRF_TOKEN } },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: PendingUsersService, useValue: pendingUsers },
        { provide: MatDialog, useValue: dialog },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  function createFixture(id = '7') {
    const fixture = TestBed.createComponent(UserDetailPageComponent);
    fixture.componentRef.setInput('id', id);
    fixture.detectChanges();
    return fixture;
  }

  function flushInitial(
    detail: UserDetailResponse = detailResponse(),
    tree: readonly GroupTreeNodeResponse[] = TREE,
  ): void {
    httpMock.expectOne('/api/v1/groups/tree').flush(tree);
    httpMock.expectOne('/api/v1/users/7').flush(detail);
  }

  async function render(
    detail: UserDetailResponse = detailResponse(),
    tree: readonly GroupTreeNodeResponse[] = TREE,
  ) {
    const fixture = createFixture();
    flushInitial(detail, tree);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  it('loads detail and visible tree, stores the version and renders the user data', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    expect(TestBed.inject(EditVersionService).get('user:7')).toBe(4);
    expect(element.textContent).toContain('User details');
    expect(element.textContent).toContain(TARGET_EMAIL);
    expect(element.textContent).toContain('Approved');
    expect(element.textContent).toContain('Operaciones');
    expect(element.textContent).toContain('Never');
    expect(element.querySelector('input[formcontrolname="firstName"]')).not.toBeNull();
    expect(element.querySelector('input[formcontrolname="lastName"]')).not.toBeNull();
    expect(buttonByText(element, 'Disable')).not.toBeNull();
    expect(buttonByText(element, 'Change group')).not.toBeNull();
    expect(element.querySelector('.app-user-detail__matrix-table')?.textContent).toContain(
      'Users',
    );
  });

  it('renders the detail and role matrix read-only for READER', async () => {
    access.canWrite.mockReturnValue(false);
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.textContent).toContain('You have read-only access.');
    expect(element.querySelector('input[formcontrolname="firstName"]')).toBeNull();
    expect(element.querySelector('app-user-group-select')).toBeNull();
    for (const label of ['Approve', 'Reject', 'Reopen', 'Disable', 'Enable', 'Save name']) {
      expect(buttonByText(element, label), label).toBeNull();
    }
    expect(fixture.debugElement.queryAll(By.directive(MatSelect))).toHaveLength(0);
    expect(element.querySelector('.app-user-detail__matrix-table')?.textContent).toContain(
      'Read only',
    );
    expect(element.querySelector('.app-user-detail__matrix-table')?.textContent).toContain(
      'No access',
    );
  });

  it('sends 404 responses to /not-found without rendering the detail error state', async () => {
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const fixture = createFixture();
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock
      .expectOne('/api/v1/users/7')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(navigate).toHaveBeenCalledWith(['/not-found'], {
      state: { code: 'RESOURCE_NOT_FOUND' },
    });
    expect((fixture.nativeElement as HTMLElement).querySelector('app-error-state')).toBeNull();
  });

  it('shows the load error state with retry and tolerates a failing group tree', async () => {
    const fixture = createFixture();
    httpMock
      .expectOne('/api/v1/groups/tree')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock
      .expectOne('/api/v1/users/7')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    let element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The user could not be loaded.',
    );

    element.querySelector<HTMLButtonElement>('app-error-state button')?.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush([]);
    httpMock.expectOne('/api/v1/users/7').flush(detailResponse());
    fixture.detectChanges();
    element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain(TARGET_EMAIL);

    const invalid = createFixture('not-a-number');
    invalid.detectChanges();
    expect((invalid.nativeElement as HTMLElement).querySelector('app-error-state')).not.toBeNull();
  });

  it('validates names, saves with version and CSRF, and applies the response', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;
    const firstName = element.querySelector<HTMLInputElement>(
      'input[formcontrolname="firstName"]',
    );
    const lastName = element.querySelector<HTMLInputElement>(
      'input[formcontrolname="lastName"]',
    );
    if (!firstName || !lastName) {
      throw new Error('Missing name inputs');
    }

    setInputValue(firstName, '   ');
    fixture.detectChanges();
    buttonByText(element, 'Save name')?.click();
    fixture.detectChanges();
    httpMock.expectNone((request) => request.method === 'PATCH');
    expect(element.textContent).toContain('Required field');

    setInputValue(firstName, 'Ada');
    setInputValue(lastName, 'Lovelace');
    fixture.detectChanges();
    buttonByText(element, 'Save name')?.click();
    fixture.detectChanges();
    const request = httpMock.expectOne(
      (candidate) => candidate.method === 'PATCH' && candidate.url === '/api/v1/users/7',
    );
    expect(request.request.body).toEqual({
      firstName: 'Ada',
      lastName: 'Lovelace',
      version: 4,
    });
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe(CSRF_TOKEN);
    request.flush(
      detailResponse({ firstName: 'Ada', lastName: 'Lovelace', version: 5 }),
    );
    fixture.detectChanges();

    expect(TestBed.inject(EditVersionService).get('user:7')).toBe(5);
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.updated');
    expect(pendingUsers.refresh).toHaveBeenCalledTimes(1);
    expect(access.reload).not.toHaveBeenCalled();
  });

  it('maps a 400 validation error to the form control', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;
    const firstName = element.querySelector<HTMLInputElement>(
      'input[formcontrolname="firstName"]',
    );
    if (!firstName) {
      throw new Error('Missing first name input');
    }
    setInputValue(firstName, 'Ada');
    fixture.detectChanges();
    buttonByText(element, 'Save name')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne((candidate) => candidate.method === 'PATCH')
      .flush(
        {
          code: 'VALIDATION_ERROR',
          fieldErrors: [{ field: 'firstName', code: 'SIZE' }],
        },
        { status: 400, statusText: 'Bad Request' },
      );
    fixture.detectChanges();

    expect(element.textContent).toContain('Out of range');
    expect(notifications.showSuccessKey).not.toHaveBeenCalled();
    expect(pendingUsers.refresh).not.toHaveBeenCalled();
  });

  it('reloads detail, version and forms after OPTIMISTIC_LOCK_CONFLICT confirmation', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;
    const firstName = element.querySelector<HTMLInputElement>(
      'input[formcontrolname="firstName"]',
    );
    if (!firstName) {
      throw new Error('Missing first name input');
    }
    setInputValue(firstName, 'Retry');
    fixture.detectChanges();
    buttonByText(element, 'Save name')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne((candidate) => candidate.method === 'PATCH')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(confirmDialog.confirm).toHaveBeenCalledWith(
      expect.objectContaining({
        titleKey: 'shared.dialog.conflictTitle',
        messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
        confirmTone: 'warn',
      }),
    );
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock
      .expectOne('/api/v1/users/7')
      .flush(detailResponse({ firstName: 'Server', lastName: 'Value', version: 9 }));
    fixture.detectChanges();

    expect(
      element.querySelector<HTMLInputElement>('input[formcontrolname="firstName"]')?.value,
    ).toBe('Server');
    expect(TestBed.inject(EditVersionService).get('user:7')).toBe(9);
  });

  it('changes the group with the selected subtree node and version', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;
    const groupSelect = fixture.debugElement.query(By.directive(UserGroupSelectComponent))
      .componentInstance as UserGroupSelectComponent;
    groupSelect.selectionChange.emit(1);
    fixture.detectChanges();
    buttonByText(element, 'Change group')?.click();
    fixture.detectChanges();

    const request = httpMock.expectOne(
      (candidate) =>
        candidate.method === 'PUT' && candidate.url === '/api/v1/users/7/group',
    );
    expect(request.request.body).toEqual({ groupId: 1, version: 4 });
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe(CSRF_TOKEN);
    request.flush(detailResponse({ groupId: 1, version: 5 }));
    fixture.detectChanges();

    expect(element.textContent).toContain('Dirección');
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.groupChanged');
    expect(pendingUsers.refresh).toHaveBeenCalledTimes(1);
  });

  it('applies matrix role limits from me/modules, absent modules and self protection', async () => {
    const fixture = await render(
      detailResponse({
        email: ACTOR_EMAIL,
        modules: [
          { code: 'users', name: 'Users', role: 'ADMIN' },
          { code: 'groups', name: 'Groups', role: 'NO_ACCESS' },
          { code: 'mailbox', name: 'Mailbox', role: 'NO_ACCESS' },
        ],
      }),
    );

    const usersSelect = selectByAriaLabel(fixture, 'Role in Users');
    expect(usersSelect.options.map((option) => [option.value, option.disabled])).toEqual([
      ['NO_ACCESS', true],
      ['READER', true],
      ['ADMIN', false],
    ]);
    const groupsSelect = selectByAriaLabel(fixture, 'Role in Groups');
    expect(groupsSelect.options.map((option) => [option.value, option.disabled])).toEqual([
      ['NO_ACCESS', false],
      ['READER', false],
      ['ADMIN', true],
    ]);
    const mailboxSelect = selectByAriaLabel(fixture, 'Role in Mailbox');
    expect(mailboxSelect.options.map((option) => [option.value, option.disabled])).toEqual([
      ['NO_ACCESS', false],
      ['READER', true],
      ['ADMIN', true],
    ]);
  });

  it('updates a module role and handles ROLE_EXCEEDS_OWN through the error interceptor', async () => {
    const fixture = await render();
    const grantsSelect = selectByAriaLabel(fixture, 'Role in Groups');
    emitSelection(grantsSelect, 'READER');
    fixture.detectChanges();
    const request = httpMock.expectOne(
      (candidate) =>
        candidate.method === 'PUT' &&
        candidate.url === '/api/v1/users/7/modules/groups/role',
    );
    expect(request.request.body).toEqual({ role: 'READER' });
    request.flush(
      detailResponse({
        version: 6,
        modules: [
          { code: 'users', name: 'Users', role: 'READER' },
          { code: 'groups', name: 'Groups', role: 'READER' },
          { code: 'mailbox', name: 'Mailbox', role: 'NO_ACCESS' },
        ],
      }),
    );
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.roleChanged');
    expect(TestBed.inject(EditVersionService).get('user:7')).toBe(6);

    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const nextFixture = await render();
    const select = selectByAriaLabel(nextFixture, 'Role in Groups');
    emitSelection(select, 'ADMIN');
    nextFixture.detectChanges();
    httpMock
      .expectOne(
        (candidate) =>
          candidate.method === 'PUT' &&
          candidate.url === '/api/v1/users/7/modules/groups/role',
      )
      .flush({ code: 'ROLE_EXCEEDS_OWN' }, { status: 403, statusText: 'Forbidden' });
    nextFixture.detectChanges();
    expect(navigate).toHaveBeenCalledWith(['/forbidden'], {
      state: { code: 'ROLE_EXCEEDS_OWN' },
    });
  });

  it('shows SELF_ROLE_REDUCTION_FORBIDDEN and LAST_ADMIN_PROTECTED via the interceptor', async () => {
    const selfFixture = await render(
      detailResponse({
        email: ACTOR_EMAIL,
        modules: [{ code: 'users', name: 'Users', role: 'ADMIN' }],
      }),
    );
    const selfSelect = selectByAriaLabel(selfFixture, 'Role in Users');
    emitSelection(selfSelect, 'READER');
    selfFixture.detectChanges();
    httpMock
      .expectOne(
        (candidate) =>
          candidate.method === 'PUT' &&
          candidate.url === '/api/v1/users/7/modules/users/role',
      )
      .flush(
        { code: 'SELF_ROLE_REDUCTION_FORBIDDEN' },
        { status: 409, statusText: 'Conflict' },
      );
    selfFixture.detectChanges();
    expect(notifications.showErrorCode).toHaveBeenCalledWith(
      'SELF_ROLE_REDUCTION_FORBIDDEN',
    );

    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;
    buttonByText(element, 'Disable')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne(
        (candidate) =>
          candidate.method === 'POST' && candidate.url === '/api/v1/users/7/disable',
      )
      .flush(
        { code: 'LAST_ADMIN_PROTECTED' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();
    expect(notifications.showErrorCode).toHaveBeenCalledWith('LAST_ADMIN_PROTECTED');
  });

  it('shows only the actions valid for the status and hides disabling yourself', async () => {
    const cases: readonly {
      status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED';
      self: boolean;
      visible: readonly string[];
      hidden: readonly string[];
    }[] = [
      {
        status: 'PENDING',
        self: false,
        visible: ['Approve', 'Reject'],
        hidden: ['Reopen', 'Disable', 'Enable'],
      },
      {
        status: 'REJECTED',
        self: false,
        visible: ['Reopen'],
        hidden: ['Approve', 'Reject', 'Disable', 'Enable'],
      },
      {
        status: 'APPROVED',
        self: false,
        visible: ['Disable'],
        hidden: ['Approve', 'Reject', 'Reopen', 'Enable'],
      },
      {
        status: 'DISABLED',
        self: false,
        visible: ['Enable'],
        hidden: ['Approve', 'Reject', 'Reopen', 'Disable'],
      },
      {
        status: 'APPROVED',
        self: true,
        visible: [],
        hidden: ['Approve', 'Reject', 'Reopen', 'Disable', 'Enable'],
      },
    ];

    for (const testCase of cases) {
      const fixture = createFixture();
      flushInitial(
        detailResponse({
          status: testCase.status,
          email: testCase.self ? ACTOR_EMAIL : TARGET_EMAIL,
        }),
      );
      fixture.detectChanges();
      const element = fixture.nativeElement as HTMLElement;
      for (const label of testCase.visible) {
        expect(buttonByText(element, label), `${testCase.status} ${label}`).not.toBeNull();
      }
      for (const label of testCase.hidden) {
        expect(buttonByText(element, label), `${testCase.status} ${label}`).toBeNull();
      }
      const hasGroupChange =
        element.textContent?.includes('Change group') === true;
      expect(hasGroupChange).toBe(testCase.status === 'APPROVED' || testCase.status === 'DISABLED');
      fixture.destroy();
    }
  });

  it('rejects and reopens after confirmation, honoring cancel and warn tone', async () => {
    confirmDialog.confirm.mockReturnValueOnce(of(false));
    const fixture = await render(detailResponse({ status: 'PENDING' }));
    const element = fixture.nativeElement as HTMLElement;

    buttonByText(element, 'Reject')?.click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledWith(
      expect.objectContaining({
        titleKey: 'users.confirm.rejectTitle',
        messageKey: 'users.confirm.rejectMessage',
        confirmTone: 'warn',
      }),
    );
    httpMock.expectNone((request) => request.method === 'POST');

    buttonByText(element, 'Reject')?.click();
    fixture.detectChanges();
    const rejectRequest = httpMock.expectOne(
      (candidate) =>
        candidate.method === 'POST' && candidate.url === '/api/v1/users/7/reject',
    );
    expect(rejectRequest.request.headers.get('X-XSRF-TOKEN')).toBe(CSRF_TOKEN);
    rejectRequest.flush(detailResponse({ status: 'REJECTED', version: 5 }));
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.rejected');
    expect(buttonByText(element, 'Reopen')).not.toBeNull();

    buttonByText(element, 'Reopen')?.click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenLastCalledWith(
      expect.objectContaining({
        titleKey: 'users.confirm.reopenTitle',
        messageKey: 'users.confirm.reopenMessage',
        confirmTone: 'warn',
      }),
    );
    httpMock
      .expectOne(
        (candidate) =>
          candidate.method === 'POST' && candidate.url === '/api/v1/users/7/reopen',
      )
      .flush(
        detailResponse({
          status: 'PENDING',
          version: 6,
          groupId: undefined,
          modules: [],
        }),
      );
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.reopened');
    expect(element.textContent).toContain('No group');
  });

  it('disables and enables a user after confirmation', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    buttonByText(element, 'Disable')?.click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledWith(
      expect.objectContaining({
        titleKey: 'users.confirm.disableTitle',
        messageKey: 'users.confirm.disableMessage',
        confirmTone: 'warn',
      }),
    );
    httpMock
      .expectOne(
        (candidate) =>
          candidate.method === 'POST' && candidate.url === '/api/v1/users/7/disable',
      )
      .flush(detailResponse({ status: 'DISABLED', version: 5 }));
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.disabled');

    buttonByText(element, 'Enable')?.click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenLastCalledWith(
      expect.objectContaining({
        titleKey: 'users.confirm.enableTitle',
        messageKey: 'users.confirm.enableMessage',
        confirmTone: 'warn',
      }),
    );
    httpMock
      .expectOne(
        (candidate) =>
          candidate.method === 'POST' && candidate.url === '/api/v1/users/7/enable',
      )
      .flush(detailResponse({ status: 'APPROVED', version: 6 }));
    fixture.detectChanges();
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.enabled');
  });

  it('opens the approval dialog with the visible tree and applies its result', async () => {
    dialog.open.mockReturnValue({
      afterClosed: () =>
        of(detailResponse({ status: 'APPROVED', version: 5, groupId: 1 })),
    });
    const fixture = await render(detailResponse({ status: 'PENDING' }));
    const element = fixture.nativeElement as HTMLElement;

    buttonByText(element, 'Approve')?.click();
    fixture.detectChanges();

    expect(dialog.open).toHaveBeenCalledWith(
      ApproveUserDialogComponent,
      expect.objectContaining({
        data: expect.objectContaining({
          user: expect.objectContaining({ id: 7 }),
          groups: TREE,
          isSelf: false,
        }),
      }),
    );
    expect(notifications.showSuccessKey).toHaveBeenCalledWith('users.messages.approved');
    expect(pendingUsers.refresh).toHaveBeenCalledTimes(1);
    expect(element.textContent).toContain('Approved');
  });

  it('reloads AccessService and pending count after changing the current actor', async () => {
    const fixture = await render(detailResponse({ email: ACTOR_EMAIL }));
    const element = fixture.nativeElement as HTMLElement;
    const firstName = element.querySelector<HTMLInputElement>(
      'input[formcontrolname="firstName"]',
    );
    if (!firstName) {
      throw new Error('Missing first name input');
    }
    setInputValue(firstName, 'Admin');
    fixture.detectChanges();
    buttonByText(element, 'Save name')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne((candidate) => candidate.method === 'PATCH')
      .flush(detailResponse({ email: ACTOR_EMAIL, firstName: 'Admin', version: 5 }));
    fixture.detectChanges();

    expect(access.reload).toHaveBeenCalledTimes(1);
    expect(pendingUsers.refresh).toHaveBeenCalledTimes(1);
  });
});
