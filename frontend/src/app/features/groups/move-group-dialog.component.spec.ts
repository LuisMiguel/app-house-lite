import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import { SessionService } from '../../core/auth-session/session.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { OPTIMISTIC_LOCK_RELOAD } from '../../core/errors/error-context';
import { errorInterceptor } from '../../core/errors/error.interceptor';
import { NotificationService } from '../../core/errors/notification.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import { type GroupNode, findNode, normalizeGroupTree } from './group-tree';
import {
  MoveGroupDialogComponent,
  type MoveGroupDialogData,
} from './move-group-dialog.component';

const RAW_TREE: readonly GroupTreeNodeResponse[] = [
  {
    id: 1,
    name: 'Root',
    description: 'Root group',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Child',
        description: 'Child group',
        parentId: 1,
        version: 2,
        children: [
          {
            id: 3,
            name: 'Grandchild',
            description: '',
            parentId: 2,
            version: 3,
            children: [],
          },
        ],
      },
      {
        id: 4,
        name: 'Sibling',
        description: '',
        parentId: 1,
        version: 1,
        children: [],
      },
    ],
  },
];

const RAW_TREE_WITH_SIBLING_UNDER_CHILD: readonly GroupTreeNodeResponse[] = [
  {
    id: 1,
    name: 'Root',
    description: 'Root group',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Child',
        description: 'Child group',
        parentId: 1,
        version: 9,
        children: [
          {
            id: 3,
            name: 'Grandchild',
            description: '',
            parentId: 2,
            version: 3,
            children: [],
          },
          {
            id: 4,
            name: 'Sibling',
            description: '',
            parentId: 2,
            version: 1,
            children: [],
          },
        ],
      },
    ],
  },
];

const TREE = normalizeGroupTree(RAW_TREE);

function nodeById(id: number): GroupNode {
  const node = findNode(TREE, id);
  if (node === null) {
    throw new Error(`Missing test node ${id}`);
  }
  return node;
}

describe('MoveGroupDialogComponent', () => {
  let httpMock: HttpTestingController;
  let notifications: { showErrorCode: ReturnType<typeof vi.fn>; showErrorKey: ReturnType<typeof vi.fn> };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let session: { handleUnauthorized: ReturnType<typeof vi.fn> };
  let router: { navigate: ReturnType<typeof vi.fn> };

  function setup(data: MoveGroupDialogData = { tree: TREE, target: nodeById(2) }) {
    notifications = { showErrorCode: vi.fn(), showErrorKey: vi.fn() };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    session = { handleUnauthorized: vi.fn() };
    router = { navigate: vi.fn().mockResolvedValue(true) };
    const dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [MoveGroupDialogComponent],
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
    const fixture = TestBed.createComponent(MoveGroupDialogComponent);
    fixture.detectChanges();
    return { fixture, dialogRef };
  }

  afterEach(() => {
    httpMock.verify();
  });

  function rows(element: HTMLElement): HTMLElement[] {
    return [...element.querySelectorAll<HTMLElement>('.app-group-tree__row')];
  }

  function rowByName(element: HTMLElement, name: string): HTMLElement | undefined {
    return rows(element).find((row) => row.textContent?.trim() === name);
  }

  function selectRow(element: HTMLElement, name: string): void {
    rowByName(element, name)?.querySelector<HTMLButtonElement>('.app-group-tree__label')?.click();
  }

  function confirmButton(element: HTMLElement): HTMLButtonElement {
    const buttons = [...element.querySelectorAll<HTMLButtonElement>('mat-dialog-actions button')];
    const button = buttons[1];
    if (!button) {
      throw new Error('Confirm button not found');
    }
    return button;
  }

  function cancelButton(element: HTMLElement): HTMLButtonElement {
    const buttons = [...element.querySelectorAll<HTMLButtonElement>('mat-dialog-actions button')];
    const button = buttons[0];
    if (!button) {
      throw new Error('Cancel button not found');
    }
    return button;
  }

  it('renders destination nodes expanded, disables the group and descendants and starts without selection', () => {
    const { fixture } = setup();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Move group');
    expect(element.textContent).toContain(
      'Select the new parent group. The group itself and its descendants are not valid destinations.',
    );
    expect(element.querySelector('mat-tree')?.getAttribute('aria-label')).toBe(
      'Destination groups',
    );
    expect(rows(element).map((row) => row.textContent?.trim())).toEqual([
      'Root',
      'Child',
      'Grandchild',
      'Sibling',
    ]);
    expect(rowByName(element, 'Child')?.closest('mat-nested-tree-node')?.getAttribute('aria-disabled')).toBe(
      'true',
    );
    expect(
      rowByName(element, 'Grandchild')?.closest('mat-nested-tree-node')?.getAttribute('aria-disabled'),
    ).toBe('true');
    expect(rowByName(element, 'Root')?.closest('mat-nested-tree-node')?.getAttribute('aria-disabled')).toBeNull();
    expect(rowByName(element, 'Sibling')?.closest('mat-nested-tree-node')?.getAttribute('aria-disabled')).toBeNull();
    expect(
      [...element.querySelectorAll('mat-nested-tree-node')].some(
        (node) => node.getAttribute('aria-selected') === 'true',
      ),
    ).toBe(false);
    expect(confirmButton(element).disabled).toBe(true);

    selectRow(element, 'Child');
    selectRow(element, 'Grandchild');
    fixture.detectChanges();
    expect(confirmButton(element).disabled).toBe(true);
  });

  it('ignores selecting disabled nodes through the component handler', () => {
    const { fixture } = setup();
    const component = fixture.componentInstance as unknown as {
      onSelect(node: GroupNode): void;
    };
    component.onSelect(nodeById(2));
    component.onSelect(nodeById(3));
    fixture.detectChanges();

    expect(confirmButton(fixture.nativeElement as HTMLElement).disabled).toBe(true);
  });

  it('collapses and expands destinations through the controlled state', () => {
    const { fixture } = setup();
    const element = fixture.nativeElement as HTMLElement;
    const rootNode = element.querySelector('mat-nested-tree-node');
    const toggle = rootNode?.querySelector<HTMLButtonElement>('button[matTreeNodeToggle]');

    toggle?.click();
    fixture.detectChanges();
    expect(rows(element).map((row) => row.textContent?.trim())).toEqual(['Root']);

    toggle?.click();
    fixture.detectChanges();
    expect(rows(element).map((row) => row.textContent?.trim())).toEqual([
      'Root',
      'Child',
      'Grandchild',
      'Sibling',
    ]);
  });

  it('enables confirmation only for a valid destination and sends PUT with parentId, version and CSRF', () => {
    const { fixture, dialogRef } = setup();
    const element = fixture.nativeElement as HTMLElement;
    const versions = TestBed.inject(EditVersionService);

    expect(versions.get('group:2')).toBe(2);
    selectRow(element, 'Sibling');
    fixture.detectChanges();
    expect(rowByName(element, 'Sibling')?.closest('mat-nested-tree-node')?.getAttribute('aria-selected')).toBe(
      'true',
    );
    expect(confirmButton(element).disabled).toBe(false);

    confirmButton(element).click();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/groups/2/parent');
    expect(request.request.method).toBe('PUT');
    expect(request.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    expect(request.request.body).toEqual({ parentId: 4, version: 2 });
    expect(typeof request.request.context.get(OPTIMISTIC_LOCK_RELOAD)).toBe('function');
    expect(confirmButton(element).disabled).toBe(true);
    expect(confirmButton(element).textContent?.trim()).toBe('Moving…');

    const saved = { id: 2, name: 'Child', version: 3 };
    request.flush(saved);
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledWith(saved);
    expect(versions.get('group:2')).toBe(3);
  });

  it('closes without result when cancelling', () => {
    const { fixture, dialogRef } = setup();

    cancelButton(fixture.nativeElement as HTMLElement).click();

    expect(dialogRef.close).toHaveBeenCalledWith();
  });

  it('shows an empty state when there are no destination nodes', () => {
    const { fixture } = setup({ tree: [], target: nodeById(2) });
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no visible groups.',
    );
    expect(confirmButton(element).disabled).toBe(true);
  });

  it.each(['GROUP_CYCLE', 'GROUP_MOVE_OUT_OF_SCOPE', 'GROUP_NAME_DUPLICATED'])(
    'translates %s through the central notification, stays open and allows retrying',
    (code) => {
      const { fixture, dialogRef } = setup();
      const element = fixture.nativeElement as HTMLElement;

      selectRow(element, 'Sibling');
      fixture.detectChanges();
      confirmButton(element).click();
      fixture.detectChanges();
      httpMock
        .expectOne('/api/v1/groups/2/parent')
        .flush({ code, message: 'raw backend message' }, { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();

      expect(notifications.showErrorCode).toHaveBeenCalledWith(code);
      expect(dialogRef.close).not.toHaveBeenCalled();
      expect(confirmButton(element).disabled).toBe(false);
      expect(element.textContent).not.toContain('raw backend message');
    },
  );

  it('reloads tree and version on OPTIMISTIC_LOCK_CONFLICT keeping a still valid selection and retries', () => {
    const { fixture, dialogRef } = setup();
    const element = fixture.nativeElement as HTMLElement;
    const versions = TestBed.inject(EditVersionService);

    selectRow(element, 'Sibling');
    fixture.detectChanges();
    confirmButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/2/parent')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT' },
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

    httpMock.expectOne('/api/v1/groups/tree').flush(RAW_TREE);
    httpMock.expectOne('/api/v1/groups/2').flush({ id: 2, name: 'Child', version: 5 });
    fixture.detectChanges();

    expect(versions.get('group:2')).toBe(5);
    expect(rowByName(element, 'Sibling')?.closest('mat-nested-tree-node')?.getAttribute('aria-selected')).toBe(
      'true',
    );
    expect(confirmButton(element).disabled).toBe(false);

    confirmButton(element).click();
    fixture.detectChanges();
    const retry = httpMock.expectOne('/api/v1/groups/2/parent');
    expect(retry.request.body).toEqual({ parentId: 4, version: 5 });
    retry.flush({ id: 2, name: 'Child', version: 6 });
    fixture.detectChanges();
    expect(dialogRef.close).toHaveBeenCalledWith({ id: 2, name: 'Child', version: 6 });
  });

  it('recomputes disabled nodes after a conflict reload and clears a destination that became a descendant', () => {
    const { fixture } = setup();
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Sibling');
    fixture.detectChanges();
    confirmButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/2/parent')
      .flush(
        { code: 'OPTIMISTIC_LOCK_CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    httpMock
      .expectOne('/api/v1/groups/tree')
      .flush(RAW_TREE_WITH_SIBLING_UNDER_CHILD);
    httpMock.expectOne('/api/v1/groups/2').flush({ id: 2, name: 'Child', version: 9 });
    fixture.detectChanges();

    expect(confirmButton(element).disabled).toBe(true);
    expect(rowByName(element, 'Sibling')?.closest('mat-nested-tree-node')?.getAttribute('aria-disabled')).toBe(
      'true',
    );
    expect(
      [...element.querySelectorAll('mat-nested-tree-node')].some(
        (node) => node.getAttribute('aria-selected') === 'true',
      ),
    ).toBe(false);

    selectRow(element, 'Root');
    fixture.detectChanges();
    expect(confirmButton(element).disabled).toBe(false);
    confirmButton(element).click();
    fixture.detectChanges();
    const retry = httpMock.expectOne('/api/v1/groups/2/parent');
    expect(retry.request.body).toEqual({ parentId: 1, version: 9 });
    retry.flush({ id: 2, name: 'Child', version: 10 });
    fixture.detectChanges();
  });

  it.each([
    { status: 401, code: 'UNAUTHORIZED', statusText: 'Unauthorized' },
    { status: 403, code: 'FORBIDDEN', statusText: 'Forbidden' },
    { status: 404, code: 'RESOURCE_NOT_FOUND', statusText: 'Not Found' },
  ])('closes the dialog on global navigation errors ($status $code)', ({ status, code, statusText }) => {
    const { fixture, dialogRef } = setup();
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Sibling');
    fixture.detectChanges();
    confirmButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/2/parent')
      .flush({ code }, { status, statusText });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledWith();
  });

  it('keeps the dialog open on CSRF_TOKEN_INVALID 403 errors', () => {
    const { fixture, dialogRef } = setup();
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Sibling');
    fixture.detectChanges();
    confirmButton(element).click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/2/parent')
      .flush({ code: 'CSRF_TOKEN_INVALID' }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(confirmButton(element).disabled).toBe(false);
  });
});
