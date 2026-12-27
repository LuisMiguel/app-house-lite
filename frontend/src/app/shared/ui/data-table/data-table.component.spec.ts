import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MatPaginator } from '@angular/material/paginator';
import { By } from '@angular/platform-browser';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { ViewportService } from '../../../core/layout/viewport.service';
import { type DataTableColumn, DataTableComponent } from './data-table.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const COLUMNS_WITH_FORMATTER: readonly DataTableColumn[] = [
  { key: 'name', headerKey: 'menu.users' },
  {
    key: 'status',
    headerKey: 'menu.modules',
    formatter: (value) => `status:${String(value ?? 'none')}`,
  },
];

const ROWS = Array.from({ length: 12 }, (_, index) => ({
  name: `User ${index + 1}`,
  status: index % 2 === 0 ? 'ACTIVE' : null,
}));

describe('DataTableComponent', () => {
  let viewport: ViewportStub;

  beforeEach(() => {
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [DataTableComponent],
      providers: [
        ...provideTranslocoTesting(),
        { provide: ViewportService, useValue: viewport },
      ],
    });
  });

  function create(
    columns: readonly DataTableColumn[] = COLUMNS_WITH_FORMATTER,
    rows: readonly object[] = ROWS,
  ) {
    const fixture = TestBed.createComponent(DataTableComponent);
    fixture.componentRef.setInput('columns', columns);
    fixture.componentRef.setInput('rows', rows);
    fixture.componentRef.setInput('pageSize', 5);
    fixture.detectChanges();
    return fixture;
  }

  it('renders a paginated table with translated headers and formatted cells on desktop', () => {
    const fixture = create();
    const element = fixture.nativeElement as HTMLElement;

    const headers = [...element.querySelectorAll('th')].map((header) =>
      header.textContent?.trim(),
    );
    expect(headers).toEqual(['Users', 'Modules']);
    expect(element.querySelector('table')?.getAttribute('aria-label')).toBe('Data table');
    expect(element.querySelectorAll('tbody tr')).toHaveLength(5);
    expect(element.querySelector('tbody tr')?.textContent).toContain('User 1');
    expect(element.querySelector('tbody tr')?.textContent).toContain('status:ACTIVE');

    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    expect(paginator.length).toBe(12);
    expect(paginator.pageSize).toBe(5);
    expect(paginator.pageIndex).toBe(0);

    paginator.nextPage();
    fixture.detectChanges();
    expect(element.querySelector('tbody tr')?.textContent).toContain('User 6');

    paginator.nextPage();
    fixture.detectChanges();
    expect(element.querySelectorAll('tbody tr')).toHaveLength(2);
    const lastPageRows = element.querySelectorAll('tbody tr');
    expect(lastPageRows[0]?.textContent).toContain('User 11');
    expect(lastPageRows[0]?.textContent).toContain('status:ACTIVE');
    expect(lastPageRows[1]?.textContent).toContain('User 12');
    expect(lastPageRows[1]?.textContent).toContain('status:none');
  });

  it('clamps the current page when rows shrink', () => {
    const fixture = create(COLUMNS_WITH_FORMATTER, ROWS);
    const paginator = fixture.debugElement.query(By.directive(MatPaginator))
      .componentInstance as MatPaginator;
    paginator.nextPage();
    paginator.nextPage();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr')).toHaveLength(2);

    fixture.componentRef.setInput('rows', ROWS.slice(0, 3));
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelectorAll('tbody tr')).toHaveLength(3);
    expect(paginator.pageIndex).toBe(0);
  });

  it('switches to cards with the same data below md', () => {
    viewport.setDesktop(false);
    const fixture = create();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('table')).toBeNull();
    const cards = element.querySelectorAll('.app-data-table__card');
    expect(cards).toHaveLength(5);
    expect(cards[0]?.textContent).toContain('Users');
    expect(cards[0]?.textContent).toContain('User 1');
    expect(cards[0]?.textContent).toContain('status:ACTIVE');
    expect(element.querySelector('mat-paginator')).not.toBeNull();
  });

  it('renders a loading state instead of the table', () => {
    const fixture = create();
    fixture.componentRef.setInput('loading', true);
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('app-loading-state')).not.toBeNull();
    expect(element.querySelector('table')).toBeNull();
    expect(element.querySelector('mat-paginator')).toBeNull();
  });

  it('renders the empty state when there are no rows', () => {
    const fixture = create(COLUMNS_WITH_FORMATTER, []);
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'No data to display.',
    );
    fixture.componentRef.setInput('emptyKey', 'shared.placeholder.description');
    fixture.detectChanges();
    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'This section will be available soon.',
    );
  });

  it('renders the error state and forwards retry', () => {
    const fixture = create();
    fixture.componentRef.setInput('errorKey', 'errors.VALIDATION_ERROR');
    fixture.detectChanges();
    const retry = vi.fn();
    fixture.componentInstance.retry.subscribe(retry);
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'Validation error',
    );
    element.querySelector('app-error-state button')?.dispatchEvent(new Event('click'));
    expect(retry).toHaveBeenCalledTimes(1);
  });

  it('supports custom empty values and page size inputs', () => {
    const fixture = create(
      [{ key: 'name', headerKey: 'menu.users' }],
      [{ name: 'Only' }, { name: null }, { name: 'Third' }],
    );
    fixture.componentRef.setInput('pageSize', 2);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(element.querySelectorAll('tbody tr')[1]?.textContent?.trim()).toBe('');
  });

  it('renders an optional action column on desktop and emits the clicked row', () => {
    const fixture = create();
    fixture.componentRef.setInput('actionLabelKey', 'shared.actions.confirm');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const headers = [...element.querySelectorAll('th')].map((header) =>
      header.textContent?.trim(),
    );
    expect(headers).toEqual(['Users', 'Modules', 'Actions']);

    const clicked: object[] = [];
    fixture.componentInstance.rowAction.subscribe((row: object) => clicked.push(row));
    const button = element.querySelector<HTMLButtonElement>('tbody tr button');
    expect(button?.textContent?.trim()).toBe('Confirm');
    button?.click();

    expect(clicked).toEqual([ROWS[0]]);
  });

  it('renders an action button per card below md and emits the clicked row', () => {
    viewport.setDesktop(false);
    const fixture = create();
    fixture.componentRef.setInput('actionLabelKey', 'shared.actions.confirm');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const cards = element.querySelectorAll('.app-data-table__card');
    expect(cards).toHaveLength(5);
    const buttons = element.querySelectorAll<HTMLButtonElement>('.app-data-table__card button');
    expect(buttons).toHaveLength(5);
    expect(buttons[0]?.textContent?.trim()).toBe('Confirm');

    const clicked: object[] = [];
    fixture.componentInstance.rowAction.subscribe((row: object) => clicked.push(row));
    buttons[1]?.click();

    expect(clicked).toEqual([ROWS[1]]);
  });

  it('treats a blank action label key as no action', () => {
    const fixture = create();
    fixture.componentRef.setInput('actionLabelKey', '   ');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const headers = [...element.querySelectorAll('th')].map((header) =>
      header.textContent?.trim(),
    );
    expect(headers).toEqual(['Users', 'Modules']);
    expect(element.querySelector('tbody button')).toBeNull();
  });
});
