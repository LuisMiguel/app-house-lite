import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { TranslocoService } from '@jsverse/transloco';
import { firstValueFrom } from 'rxjs';

import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { ModuleResponse } from '../../core/api/generated/models/module-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { ModulesListPageComponent } from './modules-list-page.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const MODULES: readonly ModuleResponse[] = [
  {
    id: 1,
    code: 'users',
    name: 'Users',
    description: 'Users module',
    active: true,
    version: 1,
  },
  {
    id: 2,
    code: 'mailbox',
    name: 'Mailbox',
    description: 'Mailbox module',
    active: false,
    version: 3,
  },
];

describe('ModulesListPageComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;
  let routerNavigate: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    viewport = new ViewportStub();
    routerNavigate = vi.fn().mockResolvedValue(true);
    TestBed.configureTestingModule({
      imports: [ModulesListPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        { provide: Router, useValue: { navigate: routerNavigate } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  function create() {
    const fixture = TestBed.createComponent(ModulesListPageComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('loads modules with GET /api/v1/modules and renders translated columns and status', () => {
    const fixture = create();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-loading-state')).not.toBeNull();
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Modules');
    expect(element.textContent).toContain('Review and manage the module catalog.');

    const request = httpMock.expectOne('/api/v1/modules');
    expect(request.request.method).toBe('GET');
    request.flush(MODULES);
    fixture.detectChanges();

    const headers = [...element.querySelectorAll('th')].map((header) =>
      header.textContent?.trim(),
    );
    expect(headers).toEqual(['Code', 'Name', 'Description', 'Status', 'Actions']);

    const rows = [...element.querySelectorAll('tbody tr')];
    expect(rows).toHaveLength(2);
    expect(rows[0]?.textContent).toContain('users');
    expect(rows[0]?.textContent).toContain('Users module');
    expect(rows[0]?.textContent).toContain('Active');
    expect(rows[1]?.textContent).toContain('mailbox');
    expect(rows[1]?.textContent).toContain('Inactive');

    const actionButtons = [...element.querySelectorAll('tbody button')];
    expect(actionButtons).toHaveLength(2);
    expect(actionButtons[0]?.textContent?.trim()).toBe('View details');
    expect(element.querySelector('app-error-state')).toBeNull();
    expect(element.querySelector('app-empty-state')).toBeNull();
  });

  it('updates the translated status when the active language changes', async () => {
    const transloco = TestBed.inject(TranslocoService);
    await firstValueFrom(transloco.load('es'));
    await firstValueFrom(transloco.load('en'));
    transloco.setTranslation(
      { modules: { status: { active: 'Activo', inactive: 'Inactivo' } } },
      'es',
    );
    transloco.setTranslation(
      { modules: { status: { active: 'Active', inactive: 'Inactive' } } },
      'en',
    );
    transloco.setActiveLang('es');

    const fixture = create();
    httpMock.expectOne('/api/v1/modules').flush(MODULES);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('tbody tr')?.textContent).toContain('Activo');
    expect(element.querySelectorAll('tbody tr')[1]?.textContent).toContain('Inactivo');

    transloco.setActiveLang('en');
    fixture.detectChanges();

    expect(element.querySelector('tbody tr')?.textContent).toContain('Active');
    expect(element.querySelectorAll('tbody tr')[1]?.textContent).toContain('Inactive');
  });

  it('shows the empty state when there are no modules', () => {
    const fixture = create();
    httpMock.expectOne('/api/v1/modules').flush([]);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-empty-state')?.textContent).toContain(
      'There are no modules to display.',
    );
    expect(element.querySelector('table')).toBeNull();
    expect(element.querySelector('app-error-state')).toBeNull();
  });

  it('shows the error state and retries the request', () => {
    const fixture = create();
    httpMock
      .expectOne('/api/v1/modules')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('app-error-state')?.textContent).toContain(
      'The modules could not be loaded.',
    );

    const retryButton = [...element.querySelectorAll('button')].find(
      (button) => button.textContent?.trim() === 'Retry',
    );
    retryButton?.click();
    fixture.detectChanges();

    const second = httpMock.expectOne('/api/v1/modules');
    second.flush(MODULES);
    fixture.detectChanges();

    expect(element.querySelector('app-error-state')).toBeNull();
    expect(element.querySelectorAll('tbody tr')).toHaveLength(2);
  });

  it('navigates to the module detail when the row action is used on desktop', () => {
    const fixture = create();
    httpMock.expectOne('/api/v1/modules').flush(MODULES);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const actionButton = element.querySelector('tbody button') as HTMLButtonElement;
    actionButton.click();

    expect(routerNavigate).toHaveBeenCalledWith(['/mantenimiento/modulos', 'users']);
  });

  it('renders cards and a per-card action on mobile', () => {
    viewport.setDesktop(false);
    const fixture = create();
    httpMock.expectOne('/api/v1/modules').flush(MODULES);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('table')).toBeNull();
    const cards = element.querySelectorAll('.app-data-table__card');
    expect(cards).toHaveLength(2);
    expect(cards[0]?.textContent).toContain('Code');
    expect(cards[0]?.textContent).toContain('users');
    expect(cards[0]?.textContent).toContain('Active');
    expect(cards[1]?.textContent).toContain('Inactive');

    const cardAction = cards[1]?.querySelector('button') as HTMLButtonElement;
    expect(cardAction.textContent?.trim()).toBe('View details');
    cardAction.click();

    expect(routerNavigate).toHaveBeenCalledWith(['/mantenimiento/modulos', 'mailbox']);
  });

  it('ignores rows without a valid code and does not render create or delete buttons', () => {
    const fixture = create();
    httpMock.expectOne('/api/v1/modules').flush([{ name: 'No code', active: true }]);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const actionButton = element.querySelector('tbody button') as HTMLButtonElement;
    actionButton.click();

    expect(routerNavigate).not.toHaveBeenCalled();
    const labels = [...element.querySelectorAll('button')].map((button) =>
      (button.textContent ?? '').trim(),
    );
    expect(labels.some((label) => /create|new|delete|remove/i.test(label))).toBe(false);
  });
});
