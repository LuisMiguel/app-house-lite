import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatSidenav } from '@angular/material/sidenav';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';

import { ApiConfiguration } from '../api/generated/api-configuration';
import type { MeModuleResponse } from '../api/generated/models';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { MainLayoutComponent } from './main-layout.component';
import { ViewportService } from './viewport.service';

@Component({
  template: '',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
class EmptyRouteComponent {}

class ViewportStub {
  private readonly state = signal(false);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const MODULES: readonly MeModuleResponse[] = [
  { code: 'users', active: true, role: 'ADMIN' },
  { code: 'groups', active: true, role: 'READER' },
];

describe('MainLayoutComponent', () => {
  let httpMock: HttpTestingController;
  let viewport: ViewportStub;

  beforeEach(() => {
    localStorage.clear();
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [MainLayoutComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'users', component: EmptyRouteComponent },
          { path: 'groups', component: EmptyRouteComponent },
        ]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  async function createLayout(): Promise<ComponentFixture<MainLayoutComponent>> {
    const fixture = TestBed.createComponent(MainLayoutComponent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/me/modules').flush(MODULES);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  it('shows a permanent side menu from the md breakpoint', async () => {
    viewport.setDesktop(true);
    const fixture = await createLayout();
    const element = fixture.nativeElement as HTMLElement;
    const sidenav = fixture.debugElement.query(By.directive(MatSidenav))
      .componentInstance as MatSidenav;

    expect(sidenav.mode).toBe('side');
    expect(sidenav.opened).toBe(true);
    expect(element.querySelector('button[aria-label="Open menu"]')).toBeNull();
    expect(element.querySelector('mat-toolbar')?.textContent).toContain('App House Lite');
    expect(element.querySelector('app-language-selector')).not.toBeNull();
    expect(element.querySelector('nav')?.textContent).toContain('Users');
  });

  it('uses an over panel closed by default below md and closes it after navigating', async () => {
    const fixture = await createLayout();
    const element = fixture.nativeElement as HTMLElement;
    const sidenav = fixture.debugElement.query(By.directive(MatSidenav))
      .componentInstance as MatSidenav;
    expect(sidenav.mode).toBe('over');
    expect(sidenav.opened).toBe(false);

    const menuButton = element.querySelector<HTMLButtonElement>(
      'button[aria-label="Open menu"]',
    );
    expect(menuButton).not.toBeNull();
    menuButton?.click();
    fixture.detectChanges();
    expect(sidenav.opened).toBe(true);

    const link = element.querySelector<HTMLAnchorElement>('a');
    link?.click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(sidenav.opened).toBe(false);
  });

  it('switches from over to side when crossing the md breakpoint', async () => {
    const fixture = await createLayout();
    const element = fixture.nativeElement as HTMLElement;
    const sidenav = fixture.debugElement.query(By.directive(MatSidenav))
      .componentInstance as MatSidenav;
    expect(sidenav.mode).toBe('over');
    expect(sidenav.opened).toBe(false);

    viewport.setDesktop(true);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(sidenav.mode).toBe('side');
    expect(sidenav.opened).toBe(true);
    expect(element.querySelector('button[aria-label="Open menu"]')).toBeNull();
  });

  it('stays usable when the modules request fails', async () => {
    const fixture = TestBed.createComponent(MainLayoutComponent);
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('mat-toolbar')).not.toBeNull();
    expect(element.querySelector('nav')).toBeNull();
  });
});
