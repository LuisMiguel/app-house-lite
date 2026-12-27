import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatPaginator } from '@angular/material/paginator';
import { By } from '@angular/platform-browser';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { GroupUserPageResponse } from '../../core/api/generated/models/group-user-page-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { GroupUsersComponent } from './group-users.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

function pageResponse(overrides: Partial<GroupUserPageResponse> = {}): GroupUserPageResponse {
  return {
    content: [
      {
        id: 1,
        email: 'ada@example.com',
        firstName: 'Ada',
        lastName: 'Lovelace',
        status: 'APPROVED',
      },
      {
        id: 2,
        email: 'alan@example.com',
        firstName: 'Alan',
        lastName: 'Turing',
        status: 'PENDING',
      },
    ],
    page: 0,
    size: 20,
    totalElements: 25,
    totalPages: 2,
    ...overrides,
  };
}

describe('GroupUsersComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;

  beforeEach(() => {
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [GroupUsersComponent],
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

  function create(groupId = 1) {
    const fixture = TestBed.createComponent(GroupUsersComponent);
    fixture.componentRef.setInput('groupId', groupId);
    fixture.detectChanges();
    return fixture;
  }

  it('loads the first page from the server and renders a desktop Material table', () => {
    const fixture = create(1);
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    const request = httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20');
    expect(request.request.method).toBe('GET');
    request.flush(pageResponse());
    fixture.detectChanges();

    const headers = [...element.querySelectorAll('th')].map((header) =>
      header.textContent?.trim(),
    );
    expect(headers).toEqual(['Email', 'Name', 'Status']);
    expect(element.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(element.textContent).toContain('ada@example.com');
    expect(element.textContent).toContain('Ada Lovelace');
    expect(element.textContent).toContain('Approved');
    expect(element.textContent).toContain('Pending');

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    expect(paginator.length).toBe(25);
    expect(paginator.pageSize).toBe(20);
    expect(paginator.pageIndex).toBe(0);
    expect(element.querySelector('mat-paginator')?.getAttribute('aria-label')).toBe(
      'Group users',
    );
  });

  it('requests the next server page when the paginator advances', () => {
    const fixture = create(1);
    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.nextPage();
    fixture.detectChanges();

    const request = httpMock.expectOne('/api/v1/groups/1/users?page=1&size=20');
    expect(request.request.method).toBe('GET');
    request.flush(
      pageResponse({
        content: [
          {
            id: 21,
            email: 'grace@example.com',
            firstName: 'Grace',
            lastName: 'Hopper',
            status: 'DISABLED',
          },
        ],
        page: 1,
        totalElements: 21,
      }),
    );
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('grace@example.com');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Disabled');
  });

  it('uses the selected page size for the next server request', () => {
    const fixture = create(1);
    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();

    const component = fixture.componentInstance as unknown as {
      onPage(event: { pageIndex: number; pageSize: number; length: number }): void;
    };
    component.onPage({ pageIndex: 2, pageSize: 10, length: 25 });
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/groups/1/users?page=2&size=10').flush(
      pageResponse({
        content: [],
        page: 2,
        size: 10,
        totalElements: 25,
      }),
    );
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'This group has no users.',
    );
  });

  it('resets to page 0 when the group changes', () => {
    const fixture = create(1);
    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.nextPage();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/groups/1/users?page=1&size=20').flush(pageResponse());
    fixture.detectChanges();

    fixture.componentRef.setInput('groupId', 5);
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/groups/5/users?page=0&size=20');
    request.flush(pageResponse({ totalElements: 0, content: [] }));
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'This group has no users.',
    );
  });

  it('renders cards on mobile with translated user states', () => {
    viewport.setDesktop(false);
    const fixture = create(1);
    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(
      pageResponse({
        content: [
          { id: 1, email: 'ada@example.com', firstName: 'Ada', lastName: 'Lovelace', status: 'APPROVED' },
          { id: 2, email: 'pending@example.com', firstName: 'Pat', lastName: '', status: 'PENDING' },
          { id: 3, email: 'rejected@example.com', firstName: '', lastName: 'Reed', status: 'REJECTED' },
          { id: 4, email: 'disabled@example.com', firstName: 'Di', lastName: 'Sabled', status: 'DISABLED' },
          { id: 5, email: 'unknown@example.com', firstName: 'Un', lastName: 'Known', status: 'ARCHIVED' },
          { id: 6, email: 'none@example.com' },
        ],
      }),
    );
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('table')).toBeNull();
    const cards = element.querySelectorAll('.app-group-users__card');
    expect(cards).toHaveLength(6);
    const text = element.textContent ?? '';
    expect(text).toContain('Approved');
    expect(text).toContain('Pending');
    expect(text).toContain('Rejected');
    expect(text).toContain('Disabled');
    expect(text).toContain('Unknown');
    expect(text).toContain('Reed');
  });

  it('shows the empty state when the group has no users', () => {
    const fixture = create(1);
    httpMock
      .expectOne('/api/v1/groups/1/users?page=0&size=20')
      .flush(pageResponse({ content: [], totalElements: 0 }));
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'This group has no users.',
    );
  });

  it('shows an error state and retries the same page', () => {
    const fixture = create(1);
    httpMock
      .expectOne('/api/v1/groups/1/users?page=0&size=20')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'The users could not be loaded.',
    );
    element.querySelector<HTMLButtonElement>('button')?.click();
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/groups/1/users?page=0&size=20').flush(pageResponse());
    fixture.detectChanges();

    expect(element.querySelector('table')).not.toBeNull();
  });
});
