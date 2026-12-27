import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';

import { AccessService } from '../../core/access.service';
import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupResponse } from '../../core/api/generated/models/group-response';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import { ViewportService } from '../../core/layout/viewport.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import {
  GroupFormDialogComponent,
  type GroupFormDialogData,
} from './group-form-dialog.component';
import { GroupsPageComponent } from './groups-page.component';
import type { GroupNode } from './group-tree';
import {
  MoveGroupDialogComponent,
  type MoveGroupDialogData,
} from './move-group-dialog.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const TREE: readonly GroupTreeNodeResponse[] = [
  {
    id: 1,
    name: 'Root',
    description: 'Root group',
    createdAt: '2026-01-01T00:00:00Z',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Child',
        description: 'Child group',
        parentId: 1,
        createdAt: '2026-01-02T00:00:00Z',
        version: 2,
        children: [
          {
            id: 3,
            name: 'Grandchild',
            description: '',
            parentId: 2,
            createdAt: '',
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
        createdAt: '',
        version: 1,
        children: [],
      },
    ],
  },
];

const GRANDCHILD: GroupTreeNodeResponse = {
  id: 3,
  name: 'Grandchild',
  description: '',
  parentId: 2,
  createdAt: '',
  version: 3,
  children: [],
};

const SIBLING: GroupTreeNodeResponse = {
  id: 4,
  name: 'Sibling',
  description: '',
  parentId: 1,
  createdAt: '',
  version: 1,
  children: [],
};

const TREE_WITH_CREATED_CHILD: readonly GroupTreeNodeResponse[] = [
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
          GRANDCHILD,
          {
            id: 10,
            name: 'New',
            description: '',
            parentId: 2,
            version: 1,
            children: [],
          },
        ],
      },
      SIBLING,
    ],
  },
];

const TREE_WITHOUT_CHILD: readonly GroupTreeNodeResponse[] = [
  {
    id: 1,
    name: 'Root',
    description: 'Root group',
    version: 1,
    children: [SIBLING],
  },
];

const EMPTY_USERS = {
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

describe('GroupsPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;
  let dialog: { open: ReturnType<typeof vi.fn> };
  let confirmDialog: { confirm: ReturnType<typeof vi.fn> };
  let access: { canWrite: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    viewport = new ViewportStub();
    dialog = { open: vi.fn() };
    confirmDialog = { confirm: vi.fn(() => of(true)) };
    access = { canWrite: vi.fn(() => false) };
    TestBed.configureTestingModule({
      imports: [GroupsPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        { provide: MatDialog, useValue: dialog },
        { provide: ConfirmDialogService, useValue: confirmDialog },
        { provide: AccessService, useValue: access },
        { provide: CsrfTokenService, useValue: { getToken: () => 'csrf-token' } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  function create() {
    const fixture = TestBed.createComponent(GroupsPageComponent);
    fixture.detectChanges();
    return fixture;
  }

  function flushTree(fixture: ReturnType<typeof create>, tree = TREE): void {
    httpMock.expectOne('/api/v1/groups/tree').flush(tree);
    fixture.detectChanges();
  }

  function rows(element: HTMLElement): HTMLElement[] {
    return [...element.querySelectorAll<HTMLElement>('.app-group-tree__row')];
  }

  function rowByName(element: HTMLElement, name: string): HTMLElement | undefined {
    return rows(element).find((row) => row.textContent?.trim() === name);
  }

  function selectRow(element: HTMLElement, name: string): void {
    rowByName(element, name)?.querySelector<HTMLButtonElement>('.app-group-tree__label')?.click();
  }

  function actionButton(element: HTMLElement, label: string): HTMLButtonElement | undefined {
    return [...element.querySelectorAll<HTMLButtonElement>('app-group-detail button')].find(
      (button) => button.textContent?.trim() === label,
    );
  }

  function selectChildWithUsers(
    fixture: ReturnType<typeof create>,
    element: HTMLElement,
  ): void {
    selectRow(element, 'Child');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/2/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();
  }

  function dialogResult(result: GroupResponse | undefined): void {
    dialog.open.mockReturnValue({ afterClosed: () => of(result) });
  }

  function isSelected(element: HTMLElement, name: string): boolean {
    return (
      rowByName(element, name)?.closest('mat-nested-tree-node')?.getAttribute('aria-selected') ===
      'true'
    );
  }

  it('loads the tree, expands only the root level and registers node versions', () => {
    const fixture = create();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Groups');
    flushTree(fixture);

    expect(rows(element).map((row) => row.textContent?.trim())).toEqual([
      'Root',
      'Child',
      'Sibling',
    ]);
    expect(element.textContent).toContain('Select a group to view its details.');
    expect(element.querySelector('app-group-detail')).toBeNull();

    const versions = TestBed.inject(EditVersionService);
    expect(versions.get('group:1')).toBe(1);
    expect(versions.get('group:2')).toBe(2);
    expect(versions.get('group:3')).toBe(3);
    expect(versions.get('group:4')).toBe(1);
  });

  it('selects a node and loads its detail and paginated users on desktop', () => {
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Child');
    fixture.detectChanges();

    const usersRequest = httpMock.expectOne('/api/v1/groups/2/users?page=0&size=20');
    usersRequest.flush(EMPTY_USERS);
    fixture.detectChanges();

    const detail = element.querySelector('app-group-detail');
    expect(detail?.textContent).toContain('Child');
    expect(detail?.textContent).toContain('Child group');
    expect(detail?.textContent).toContain('Root');
    expect(detail?.querySelector('button')).toBeNull();
    expect(element.querySelector('app-group-users')).not.toBeNull();
    expect(element.querySelector('button.app-groups-page__back')).toBeNull();
    expect(rowByName(element, 'Child')?.closest('mat-nested-tree-node')?.getAttribute('aria-selected')).toBe(
      'true',
    );
  });

  it('shows read-only detail without write actions and maps out-of-scope parents', () => {
    const tree: readonly GroupTreeNodeResponse[] = [
      {
        id: 5,
        name: 'Scoped root',
        description: '',
        parentId: 99,
        version: 1,
        children: [],
      },
    ];
    const fixture = create();
    flushTree(fixture, tree);
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Scoped root');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/5/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    const detail = element.querySelector('app-group-detail');
    expect(detail?.textContent).toContain('Outside your scope');
    expect(detail?.textContent).toContain('No description');
    const buttons = [...element.querySelectorAll('app-group-detail button')];
    expect(buttons).toHaveLength(0);
  });

  it('expands and collapses nodes through the controlled expansion state', () => {
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;

    expect(rows(element)).toHaveLength(3);
    const rootNode = element.querySelector('mat-nested-tree-node');
    rootNode?.querySelector<HTMLButtonElement>('button[matTreeNodeToggle]')?.click();
    fixture.detectChanges();

    expect(rows(element).map((row) => row.textContent?.trim())).toEqual(['Root']);

    rootNode?.querySelector<HTMLButtonElement>('button[matTreeNodeToggle]')?.click();
    fixture.detectChanges();
    expect(rows(element)).toHaveLength(3);
  });

  it('uses separate tree and detail views on mobile and preserves state when going back', () => {
    viewport.setDesktop(false);
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('.app-groups-page__mobile-tree')).not.toBeNull();
    expect(element.querySelector('app-group-detail')).toBeNull();

    selectRow(element, 'Child');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/2/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    expect(element.querySelector('.app-groups-page__mobile-tree')).toBeNull();
    expect(element.querySelector('app-group-detail')).not.toBeNull();
    const backButton = element.querySelector<HTMLButtonElement>('button.app-groups-page__back');
    expect(backButton?.textContent?.trim()).toBe('Back to tree');

    backButton?.click();
    fixture.detectChanges();

    expect(element.querySelector('.app-groups-page__mobile-detail')).toBeNull();
    expect(rows(element).map((row) => row.textContent?.trim())).toEqual([
      'Root',
      'Child',
      'Sibling',
    ]);
    expect(rowByName(element, 'Child')?.closest('mat-nested-tree-node')?.getAttribute('aria-selected')).toBe(
      'true',
    );

    selectRow(element, 'Child');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/2/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();
    expect(element.querySelector('app-group-detail')?.textContent).toContain('Child');
  });

  it('reconciles selection and expansion after a tree refresh and clears missing selection', () => {
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;

    const childNode = rowByName(element, 'Child')?.closest('mat-nested-tree-node');
    childNode?.querySelector<HTMLButtonElement>('button[matTreeNodeToggle]')?.click();
    fixture.detectChanges();
    selectRow(element, 'Grandchild');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/3/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    const component = fixture.componentInstance as unknown as { load(): void };
    component.load();
    fixture.detectChanges();
    flushTree(fixture, TREE);
    httpMock.expectOne('/api/v1/groups/3/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    expect(rowByName(element, 'Grandchild')).toBeDefined();
    expect(
      rowByName(element, 'Grandchild')?.closest('mat-nested-tree-node')?.getAttribute('aria-selected'),
    ).toBe('true');

    component.load();
    fixture.detectChanges();
    flushTree(fixture, [
      {
        id: 1,
        name: 'Root',
        description: 'Root group',
        version: 2,
        children: [
          {
            id: 4,
            name: 'Sibling',
            parentId: 1,
            version: 1,
            children: [],
          },
        ],
      },
    ]);

    expect((element.querySelector('app-group-detail') as HTMLElement | null)).toBeNull();
    expect(element.textContent).toContain('Select a group to view its details.');
  });

  it('shows an error state when the tree fails and retries', () => {
    const fixture = create();
    httpMock
      .expectOne('/api/v1/groups/tree')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'The groups could not be loaded.',
    );
    element.querySelector<HTMLButtonElement>('button')?.click();
    fixture.detectChanges();

    flushTree(fixture);
    expect(element.querySelector('app-group-tree')).not.toBeNull();
  });

  it('shows an empty state when no groups are visible', () => {
    const fixture = create();
    flushTree(fixture, []);
    const element = fixture.nativeElement as HTMLElement;

    expect(element.textContent).toContain('There are no visible groups.');
    expect(element.querySelector('app-group-tree')).toBeNull();
  });

  it('hides move and delete for the visible root even for ADMIN', () => {
    access.canWrite.mockReturnValue(true);
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Root');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    expect(actionButton(element, 'New subgroup')).toBeDefined();
    expect(actionButton(element, 'Edit')).toBeDefined();
    expect(actionButton(element, 'Move')).toBeUndefined();
    expect(actionButton(element, 'Delete')).toBeUndefined();
  });

  it('opens the create dialog for the selected group and refreshes keeping selection and expanding ancestors', () => {
    access.canWrite.mockReturnValue(true);
    dialogResult({ id: 10, name: 'New', version: 1 });
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;
    selectChildWithUsers(fixture, element);

    actionButton(element, 'New subgroup')?.click();
    fixture.detectChanges();

    expect(dialog.open).toHaveBeenCalledWith(GroupFormDialogComponent, {
      data: { mode: 'create', parentId: 2 } satisfies GroupFormDialogData,
      autoFocus: 'first-tabbable',
      restoreFocus: true,
      width: 'min(32rem, 90vw)',
    });
    expect(element.querySelector('app-loading-state')).toBeNull();
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE_WITH_CREATED_CHILD);
    fixture.detectChanges();

    expect(rows(element).map((row) => row.textContent?.trim())).toEqual([
      'Root',
      'Child',
      'Grandchild',
      'New',
      'Sibling',
    ]);
    expect(isSelected(element, 'Child')).toBe(true);
    expect(TestBed.inject(EditVersionService).get('group:10')).toBe(1);
    httpMock.expectNone('/api/v1/groups/2/users?page=0&size=20');
  });

  it('opens the edit dialog with the node, keeps values after refresh and ignores closed dialogs', () => {
    access.canWrite.mockReturnValue(true);
    dialogResult(undefined);
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;
    selectChildWithUsers(fixture, element);

    actionButton(element, 'Edit')?.click();
    fixture.detectChanges();
    expect(dialog.open).toHaveBeenCalledWith(GroupFormDialogComponent, {
      data: { mode: 'edit', node: expect.objectContaining({ id: 2 }) } satisfies GroupFormDialogData,
      autoFocus: 'first-tabbable',
      restoreFocus: true,
      width: 'min(32rem, 90vw)',
    });
    httpMock.expectNone('/api/v1/groups/tree');

    dialogResult({ id: 2, name: 'Renamed', version: 3 });
    actionButton(element, 'Edit')?.click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush([
      {
        id: 1,
        name: 'Root',
        description: 'Root group',
        version: 1,
        children: [
          {
            id: 2,
            name: 'Renamed',
            description: 'Child group',
            parentId: 1,
            version: 3,
            children: [GRANDCHILD],
          },
          SIBLING,
        ],
      },
    ]);
    fixture.detectChanges();

    expect(element.querySelector('app-group-detail')?.textContent).toContain('Renamed');
    expect(isSelected(element, 'Renamed')).toBe(true);
    expect(TestBed.inject(EditVersionService).get('group:2')).toBe(3);
  });

  it('opens the move dialog with the tree and target, then refreshes and preserves selection', () => {
    access.canWrite.mockReturnValue(true);
    dialogResult({ id: 4, name: 'Sibling', version: 2 });
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Sibling');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/4/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    actionButton(element, 'Move')?.click();
    fixture.detectChanges();
    expect(dialog.open).toHaveBeenCalledWith(MoveGroupDialogComponent, {
      data: {
        tree: expect.any(Array),
        target: expect.objectContaining({ id: 4 }),
      } satisfies MoveGroupDialogData,
      autoFocus: 'dialog',
      restoreFocus: true,
      width: 'min(32rem, 90vw)',
    });
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    fixture.detectChanges();

    expect(isSelected(element, 'Sibling')).toBe(true);
  });

  it('confirms deletion, sends DELETE and selects the parent in the refreshed tree', () => {
    access.canWrite.mockReturnValue(true);
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;
    selectChildWithUsers(fixture, element);

    confirmDialog.confirm.mockReturnValue(of(false));
    actionButton(element, 'Delete')?.click();
    fixture.detectChanges();
    expect(confirmDialog.confirm).toHaveBeenCalledWith({
      titleKey: 'groups.delete.confirmTitle',
      messageKey: 'groups.delete.confirmMessage',
      confirmKey: 'groups.delete.confirm',
      cancelKey: 'shared.actions.cancel',
      confirmTone: 'warn',
    });
    httpMock.expectNone({ method: 'DELETE', url: '/api/v1/groups/2' });

    confirmDialog.confirm.mockReturnValue(of(true));
    actionButton(element, 'Delete')?.click();
    fixture.detectChanges();
    const deleteRequest = httpMock.expectOne({ method: 'DELETE', url: '/api/v1/groups/2' });
    expect(deleteRequest.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
    deleteRequest.flush(null);
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE_WITHOUT_CHILD);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    expect(element.querySelector('app-group-detail')?.textContent).toContain('Root');
    expect(isSelected(element, 'Root')).toBe(true);
    expect(rowByName(element, 'Child')).toBeUndefined();
  });

  it('keeps the selection and shows no refresh when deleting fails', () => {
    access.canWrite.mockReturnValue(true);
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;
    selectChildWithUsers(fixture, element);

    actionButton(element, 'Delete')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne({ method: 'DELETE', url: '/api/v1/groups/2' })
      .flush({ code: 'GROUP_HAS_CHILDREN' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/groups/tree');
    expect(isSelected(element, 'Child')).toBe(true);
    expect(element.querySelector('app-group-detail')?.textContent).toContain('Child');
  });

  it('returns to the tree on mobile after deleting the selected group', () => {
    viewport.setDesktop(false);
    access.canWrite.mockReturnValue(true);
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;

    selectRow(element, 'Child');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/2/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();
    expect(element.querySelector('.app-groups-page__mobile-detail')).not.toBeNull();

    actionButton(element, 'Delete')?.click();
    fixture.detectChanges();
    httpMock.expectOne({ method: 'DELETE', url: '/api/v1/groups/2' }).flush(null);
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE_WITHOUT_CHILD);
    fixture.detectChanges();

    expect(element.querySelector('.app-groups-page__mobile-tree')).not.toBeNull();
    expect(element.querySelector('app-group-detail')).toBeNull();
    expect(rowByName(element, 'Child')).toBeUndefined();
  });

  it('shows an error state when the tree refresh after a mutation fails', () => {
    access.canWrite.mockReturnValue(true);
    dialogResult({ id: 2, name: 'Renamed', version: 3 });
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;
    selectChildWithUsers(fixture, element);

    actionButton(element, 'Edit')?.click();
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/tree')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')).not.toBeNull();
  });

  it('ignores read-only actions when invoked directly', () => {
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;
    selectChildWithUsers(fixture, element);

    const component = fixture.componentInstance as unknown as {
      onMove(node: GroupNode): void;
      onDelete(node: GroupNode): void;
      onCreateChild(node: GroupNode): void;
      onEdit(node: GroupNode): void;
    };
    const node: GroupNode = {
      id: 2,
      name: 'Child',
      description: 'Child group',
      parentId: 1,
      createdAt: '',
      version: 2,
      children: [],
    };
    component.onMove(node);
    component.onDelete(node);
    component.onCreateChild(node);
    component.onEdit(node);
    fixture.detectChanges();

    expect(dialog.open).not.toHaveBeenCalled();
    expect(confirmDialog.confirm).not.toHaveBeenCalled();
  });

  it('ignores move and delete of the visible root when invoked directly', () => {
    access.canWrite.mockReturnValue(true);
    dialogResult(undefined);
    const fixture = create();
    flushTree(fixture);
    const element = fixture.nativeElement as HTMLElement;
    selectRow(element, 'Root');
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(EMPTY_USERS);
    fixture.detectChanges();

    const component = fixture.componentInstance as unknown as {
      onMove(node: GroupNode): void;
      onDelete(node: GroupNode): void;
    };
    const root: GroupNode = {
      id: 1,
      name: 'Root',
      description: 'Root group',
      parentId: null,
      createdAt: '',
      version: 1,
      children: [],
    };
    component.onMove(root);
    component.onDelete(root);
    fixture.detectChanges();

    expect(dialog.open).not.toHaveBeenCalled();
    expect(confirmDialog.confirm).not.toHaveBeenCalled();
  });
});
