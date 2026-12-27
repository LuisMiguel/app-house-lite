import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { GroupsPageComponent } from './groups-page.component';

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

  beforeEach(() => {
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [GroupsPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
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
});
