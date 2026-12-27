import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatMenuTrigger } from '@angular/material/menu';
import { MatSidenav } from '@angular/material/sidenav';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';

import { AccessService } from '../access.service';
import { ApiConfiguration } from '../api/generated/api-configuration';
import type { MeModuleResponse } from '../api/generated/models';
import { SessionService, type SessionStatus } from '../auth-session/session.service';
import { PendingUsersService } from '../users-pending/pending-users.service';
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
  let sessionLogout: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    localStorage.clear();
    viewport = new ViewportStub();
    sessionLogout = vi.fn();
    const displayName = signal('Ada Lovelace').asReadonly();
    const status = signal<SessionStatus>('anonymous').asReadonly();
    TestBed.configureTestingModule({
      imports: [MainLayoutComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'mantenimiento/usuarios', component: EmptyRouteComponent },
          { path: 'users', component: EmptyRouteComponent },
          { path: 'groups', component: EmptyRouteComponent },
        ]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: ViewportService, useValue: viewport },
        {
          provide: SessionService,
          useValue: { displayName, logout: sessionLogout, status },
        },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    TestBed.inject(PendingUsersService).stop();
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
    expect(element.querySelector('app-language-selector')).toBeNull();
    const userButton = element.querySelector<HTMLButtonElement>('button[aria-haspopup="menu"]');
    expect(userButton?.getAttribute('aria-label')).toBe('User menu');
    expect(userButton?.textContent).toContain('Ada Lovelace');
    expect(userButton?.querySelector('.truncate')).not.toBeNull();
    expect(element.querySelector('nav')?.textContent).toContain('Users');
  });

  it('shows the language selector and logout action in the user menu', async () => {
    const fixture = await createLayout();
    const trigger = fixture.debugElement
      .query(By.directive(MatMenuTrigger))
      .injector.get(MatMenuTrigger);

    trigger.openMenu();
    fixture.detectChanges();
    await fixture.whenStable();

    const overlay = document.querySelector<HTMLElement>('.cdk-overlay-container');
    expect(overlay).not.toBeNull();
    expect(overlay?.querySelector('app-language-selector')).not.toBeNull();
    const logout = overlay?.querySelector<HTMLButtonElement>('button[mat-menu-item]');
    expect(logout?.textContent).toContain('Sign out');

    logout?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(sessionLogout).toHaveBeenCalledTimes(1);
    expect(trigger.menuOpen).toBe(false);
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

  it('starts pending users refresh after access loads and stops it on destroy', async () => {
    const pending = TestBed.inject(PendingUsersService);
    const startSpy = vi.spyOn(pending, 'start');
    const stopSpy = vi.spyOn(pending, 'stop');

    const fixture = await createLayout();
    expect(startSpy).toHaveBeenCalledTimes(1);

    fixture.destroy();
    expect(stopSpy).toHaveBeenCalledTimes(1);
  });

  it('does not start pending users refresh when the access request fails', async () => {
    const pending = TestBed.inject(PendingUsersService);
    const startSpy = vi.spyOn(pending, 'start');
    const fixture = TestBed.createComponent(MainLayoutComponent);
    fixture.detectChanges();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    await fixture.whenStable();

    expect(startSpy).not.toHaveBeenCalled();
    fixture.destroy();
  });

  it('resets the access cache on destroy so a new session loads modules again', async () => {
    const access = TestBed.inject(AccessService);
    const resetSpy = vi.spyOn(access, 'reset');
    const fixture = await createLayout();
    expect(access.canRead('users')).toBe(true);

    fixture.destroy();
    expect(resetSpy).toHaveBeenCalledTimes(1);
    expect(access.role('users')).toBe('NO_ACCESS');

    const nextFixture = await createLayout();
    expect(access.canRead('users')).toBe(true);
    nextFixture.destroy();
  });
});
