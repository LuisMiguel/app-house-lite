import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed, type ComponentFixture } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatPaginator, type PageEvent } from '@angular/material/paginator';
import { By } from '@angular/platform-browser';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { MailFilterMatchPageResponse } from '../../core/api/generated/models/mail-filter-match-page-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import {
  MAIL_FILTER_PREVIEW_DIALOG_WIDTH,
  MailFilterPreviewDialogComponent,
  mailFilterPreviewDialogConfig,
  type MailFilterPreviewDialogData,
} from './mail-filter-preview-dialog.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const DATA: MailFilterPreviewDialogData = {
  filterId: 7,
  filterName: 'Invoice filter',
};

const MATCHES_PAGE: MailFilterMatchPageResponse = {
  content: [
    {
      id: 11,
      accountId: 5,
      threadId: 'thread-1',
      sender: 'billing@example.com',
      subject: 'Invoice 42',
      receivedAt: '2026-01-15T10:30:00.000Z',
      hasAttachments: true,
      snippet: 'SECRET SNIPPET SHOULD NEVER APPEAR',
    },
    {
      id: 12,
      accountId: 5,
      sender: ' no-reply@example.com ',
      subject: '   ',
      receivedAt: 'not-a-date',
      hasAttachments: false,
    },
  ],
  page: 0,
  size: 20,
  totalElements: 51,
  totalPages: 3,
};

const EMPTY_PAGE: MailFilterMatchPageResponse = {
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

function formattedDateTime(iso: string): string {
  return new Intl.DateTimeFormat('es-ES', {
    dateStyle: 'medium',
    timeStyle: 'medium',
  }).format(new Date(iso));
}

describe('MailFilterPreviewDialogComponent', () => {
  let httpMock: HttpTestingController;
  let dialogRef: { close: ReturnType<typeof vi.fn> };
  let viewport: ViewportStub;

  function configure(): void {
    dialogRef = { close: vi.fn() };
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [MailFilterPreviewDialogComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: MAT_DIALOG_DATA, useValue: DATA },
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: ViewportService, useValue: viewport },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  }

  beforeEach(() => {
    localStorage.clear();
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  async function create(): Promise<{
    fixture: ComponentFixture<MailFilterPreviewDialogComponent>;
    element: HTMLElement;
  }> {
    const fixture = TestBed.createComponent(MailFilterPreviewDialogComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  it('builds a dialog config that focuses the dialog, restores focus and uses the agreed width', () => {
    configure();
    expect(mailFilterPreviewDialogConfig(DATA)).toEqual({
      data: DATA,
      width: MAIL_FILTER_PREVIEW_DIALOG_WIDTH,
      maxWidth: '95vw',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
    expect(MAIL_FILTER_PREVIEW_DIALOG_WIDTH).toBe('min(56rem, 95vw)');
  });

  it('loads matches with default pagination and renders the desktop table without snippet', async () => {
    configure();
    const { fixture, element } = await create();

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    expect(element.textContent).toContain('Invoice filter');

    const request = httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20');
    expect(request.request.method).toBe('GET');
    request.flush(MATCHES_PAGE);
    fixture.detectChanges();

    expect(element.querySelector('h2')?.textContent).toContain('Match preview');
    expect(element.querySelector('table')).not.toBeNull();
    expect(element.querySelector('table')?.getAttribute('aria-label')).toBe('Matching emails');
    expect(element.querySelector('ul.app-mail-filter-preview__cards')).toBeNull();

    const text = element.textContent ?? '';
    expect(text).toContain('billing@example.com');
    expect(text).toContain('Invoice 42');
    expect(text).toContain(formattedDateTime('2026-01-15T10:30:00.000Z'));
    expect(text).toContain('With attachment');
    expect(text).toContain('no-reply@example.com');
    expect(text).toContain('No subject');
    expect(text).toContain('Without attachment');
    expect(text).not.toContain('SECRET SNIPPET');
    expect(text).not.toContain('snippet');

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    expect(paginator.length).toBe(51);
    expect(paginator.pageIndex).toBe(0);
    expect(paginator.pageSize).toBe(20);
  });

  it('renders cards with dl fields on mobile and hides the table', async () => {
    configure();
    viewport.setDesktop(false);
    const { fixture, element } = await create();

    httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20').flush(MATCHES_PAGE);
    fixture.detectChanges();

    expect(element.querySelector('table')).toBeNull();
    const cards = element.querySelectorAll('li.app-mail-filter-preview__card');
    expect(cards).toHaveLength(2);
    expect(cards[0]?.querySelectorAll('dl dt')).toHaveLength(4);
    expect(cards[0]?.textContent).toContain('billing@example.com');
    expect(cards[0]?.textContent).toContain('Invoice 42');
    expect(cards[0]?.textContent).toContain(
      formattedDateTime('2026-01-15T10:30:00.000Z'),
    );
    expect(cards[0]?.textContent).toContain('With attachment');
    expect(cards[1]?.textContent).toContain('No subject');
    expect(cards[1]?.textContent).toContain('Without attachment');
    expect(element.textContent).not.toContain('SECRET SNIPPET');
  });

  it('requests the next page and resets to page zero when the page size changes', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20').flush(MATCHES_PAGE);
    fixture.detectChanges();

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;

    paginator.page.emit({ pageIndex: 1, pageSize: 20, length: 51 } satisfies PageEvent);
    fixture.detectChanges();

    const secondPage = httpMock.expectOne('/api/v1/mail-filters/7/matches?page=1&size=20');
    expect(secondPage.request.method).toBe('GET');
    secondPage.flush({ ...MATCHES_PAGE, page: 1 });
    fixture.detectChanges();

    const resizedPaginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    resizedPaginator.page.emit({ pageIndex: 1, pageSize: 50, length: 51 } satisfies PageEvent);
    fixture.detectChanges();

    const resized = httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=50');
    resized.flush({ ...MATCHES_PAGE, page: 0, size: 50 });
    fixture.detectChanges();

    const resetPaginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    resetPaginator.page.emit({ pageIndex: 0, pageSize: 20, length: 51 } satisfies PageEvent);
    fixture.detectChanges();

    const resetPage = httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20');
    resetPage.flush(EMPTY_PAGE);
    fixture.detectChanges();

    expect(element.querySelector('app-empty-state')).not.toBeNull();
  });

  it('shows the empty state when no emails match', async () => {
    configure();
    const { fixture, element } = await create();

    httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20').flush(EMPTY_PAGE);
    fixture.detectChanges();

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'No email matches the current criteria.',
    );
    expect(element.querySelector('table')).toBeNull();
    expect(element.querySelector('mat-paginator')).toBeNull();
  });

  it('shows an error state and retries the request', async () => {
    configure();
    const { fixture, element } = await create();

    httpMock
      .expectOne('/api/v1/mail-filters/7/matches?page=0&size=20')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The matching emails could not be loaded.',
    );

    const retryButton = element.querySelector<HTMLButtonElement>(
      'app-error-state button',
    );
    retryButton?.click();
    fixture.detectChanges();

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20').flush(MATCHES_PAGE);
    fixture.detectChanges();

    expect(element.querySelector('table')).not.toBeNull();
  });

  it('closes the dialog when the request error navigates to a uniform error page', async () => {
    configure();
    const { fixture, element } = await create();

    httpMock
      .expectOne('/api/v1/mail-filters/7/matches?page=0&size=20')
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(dialogRef.close).toHaveBeenCalledTimes(1);
    expect(element.querySelector('app-error-state')).toBeNull();
    expect(element.querySelector('app-loading-state')).toBeNull();
  });

  it('keeps the dialog open and shows the error for non-navigating errors', async () => {
    configure();
    const { fixture, element } = await create();

    httpMock
      .expectOne('/api/v1/mail-filters/7/matches?page=0&size=20')
      .flush(
        { code: 'CSRF_TOKEN_INVALID' },
        { status: 403, statusText: 'Forbidden' },
      );
    fixture.detectChanges();

    expect(dialogRef.close).not.toHaveBeenCalled();
    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The matching emails could not be loaded.',
    );
  });

  it('closes the dialog from the close button', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20').flush(EMPTY_PAGE);
    fixture.detectChanges();

    const closeButton = Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Close'),
    );
    closeButton?.click();

    expect(dialogRef.close).toHaveBeenCalledTimes(1);
  });

  it('ignores a page event that does not change page or size', async () => {
    configure();
    const { fixture, element } = await create();
    httpMock.expectOne('/api/v1/mail-filters/7/matches?page=0&size=20').flush(MATCHES_PAGE);
    fixture.detectChanges();

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.page.emit({ pageIndex: 0, pageSize: 20, length: 51 } satisfies PageEvent);
    fixture.detectChanges();

    httpMock.expectNone('/api/v1/mail-filters/7/matches?page=0&size=20');
    expect(paginator.pageIndex).toBe(0);
    expect(element.textContent).toContain('Invoice 42');
  });
});
