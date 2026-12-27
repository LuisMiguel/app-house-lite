import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatPaginator, type PageEvent } from '@angular/material/paginator';
import { MatSelect, type MatSelectChange } from '@angular/material/select';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UserPageResponse } from '../../core/api/generated/models/user-page-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { UserGroupSelectComponent } from './user-group-select.component';
import { UsersPageComponent } from './users-page.component';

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

function pageResponse(overrides: Partial<UserPageResponse> = {}): UserPageResponse {
  return {
    content: [
      {
        id: 7,
        email: 'ada@example.com',
        firstName: 'Ada',
        lastName: 'Lovelace',
        groupId: 2,
        status: 'PENDING',
        lastAccessAt: '2026-05-01T10:00:00Z',
        version: 3,
      },
      {
        id: 8,
        email: 'alan@example.com',
        firstName: 'Alan',
        lastName: 'Turing',
        status: 'APPROVED',
        version: 1,
      },
    ],
    page: 0,
    size: 20,
    totalElements: 25,
    totalPages: 2,
    ...overrides,
  };
}

describe('UsersPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;

  beforeEach(() => {
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [UsersPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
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

  function create(): HTMLElement {
    const fixture = TestBed.createComponent(UsersPageComponent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/users?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('loads the visible group tree and the first server page into a desktop table', () => {
    const element = create();
    const table = element.querySelector('table[mat-table]');

    expect(table).not.toBeNull();
    expect(table?.getAttribute('aria-label')).toBe('User list');
    const headers = Array.from(table?.querySelectorAll('th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual(['Email', 'Name', 'Group', 'Status', 'Last access', 'Actions']);
    expect(table?.textContent).toContain('ada@example.com');
    expect(table?.textContent).toContain('Ada Lovelace');
    expect(table?.textContent).toContain('Operaciones');
    expect(table?.textContent).toContain('No group');
    expect(table?.textContent).toContain('Pending');
    expect(table?.textContent).toContain('Never');
    const links = table?.querySelectorAll('a[href]') ?? [];
    expect(Array.from(links).map((link) => link.getAttribute('href'))).toEqual([
      '/mantenimiento/usuarios/7',
      '/mantenimiento/usuarios/8',
    ]);
    expect(element.querySelector('app-user-group-select')).not.toBeNull();
  });

  it('renders cards instead of a table below md, with group, last access and detail links', () => {
    viewport.setDesktop(false);
    const element = create();

    expect(element.querySelector('table[mat-table]')).toBeNull();
    const cards = element.querySelectorAll('.app-users-page__card');
    expect(cards).toHaveLength(2);
    expect(cards[0]?.textContent).toContain('ada@example.com');
    expect(cards[0]?.textContent).toContain('Operaciones');
    expect(cards[1]?.textContent).toContain('No group');
    expect(cards[1]?.textContent).toContain('Never');
    expect(cards[0]?.querySelector('a')?.getAttribute('href')).toBe(
      '/mantenimiento/usuarios/7',
    );
  });

  it('reloads from page 0 when filters change and uses server pagination', () => {
    const fixture = TestBed.createComponent(UsersPageComponent);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    httpMock.expectOne('/api/v1/groups/tree').flush(TREE);
    httpMock.expectOne('/api/v1/users?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.page.emit({ pageIndex: 1, pageSize: 10, length: 25 } as PageEvent);
    fixture.detectChanges();
    const pageRequest = httpMock.expectOne('/api/v1/users?page=1&size=10');
    pageRequest.flush(pageResponse({ page: 1, size: 10 }));
    fixture.detectChanges();

    const statusSelect = fixture.debugElement.queryAll(By.directive(MatSelect))[0]!
      .componentInstance as MatSelect;
    const statusEvent = { value: 'APPROVED', source: statusSelect } as MatSelectChange;
    statusSelect.selectionChange.emit(statusEvent);
    fixture.detectChanges();
    const statusRequest = httpMock.expectOne(
      '/api/v1/users?status=APPROVED&page=0&size=10',
    );
    statusRequest.flush(pageResponse());
    fixture.detectChanges();

    const groupSelect = fixture.debugElement.query(By.directive(UserGroupSelectComponent))
      .componentInstance as UserGroupSelectComponent;
    groupSelect.selectionChange.emit(2);
    fixture.detectChanges();
    const groupRequest = httpMock.expectOne(
      '/api/v1/users?status=APPROVED&groupId=2&page=0&size=10',
    );
    groupRequest.flush(pageResponse());
    fixture.detectChanges();

    expect(element.querySelector('table')?.textContent).toContain('Approved');
  });

  it('shows the shared error state with retry and keeps listing when the group tree fails', () => {
    const fixture = TestBed.createComponent(UsersPageComponent);
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/groups/tree')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    httpMock
      .expectOne('/api/v1/users?page=0&size=20')
      .flush({ code: 'SERVER_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The users could not be loaded.',
    );
    const retry = element.querySelector<HTMLButtonElement>('app-error-state button');
    retry?.click();
    fixture.detectChanges();
    const retryRequest = httpMock.expectOne('/api/v1/users?page=0&size=20');
    retryRequest.flush(pageResponse({ content: [], totalElements: 0 }));
    fixture.detectChanges();
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no users to display.',
    );
  });

  it('keeps the listing read-only for READER with only detail navigation', () => {
    const element = create();

    for (const label of ['Approve', 'Reject', 'Reopen', 'Disable', 'Enable']) {
      expect(
        Array.from(element.querySelectorAll('button')).some(
          (button) => button.textContent?.trim() === label,
        ),
      ).toBe(false);
    }
    expect(element.querySelector('a[href="/mantenimiento/usuarios/7"]')?.textContent).toContain(
      'View details',
    );
  });
});
