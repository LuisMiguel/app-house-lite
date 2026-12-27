import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { ApiConfiguration } from '../../core/api/generated/api-configuration';
import type { MeModuleResponse } from '../../core/api/generated/models';
import { AccessService } from '../../core/access.service';
import {
  type SessionUser,
  SessionService,
} from '../../core/auth-session/session.service';
import { HomeComponent } from './home.component';

class SessionStub {
  private readonly userState = signal<SessionUser | null>(null);
  readonly user = this.userState.asReadonly();
  readonly displayName = computed(() => {
    const user = this.userState();
    if (user === null) {
      return '';
    }
    const fullName = `${user.firstName} ${user.lastName}`.trim();
    return fullName.length > 0 ? fullName : user.email;
  });

  setUser(user: SessionUser | null): void {
    this.userState.set(user);
  }
}

const ADA: SessionUser = {
  email: 'ada@example.com',
  firstName: 'Ada',
  lastName: 'Lovelace',
  group: null,
};

describe('HomeComponent', () => {
  let httpMock: HttpTestingController;
  let session: SessionStub;

  beforeEach(() => {
    session = new SessionStub();
    TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        { provide: SessionService, useValue: session },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  async function renderHome(modules: readonly MeModuleResponse[]): Promise<HTMLElement> {
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(modules);
    const fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('greets the user and links only accessible modules', async () => {
    session.setUser(ADA);
    const element = await renderHome([
      { code: 'users', active: true, role: 'ADMIN' },
      { code: 'groups', active: true, role: 'READER' },
      { code: 'modules', active: false, role: 'ADMIN' },
      { code: 'mailbox', active: true, role: 'NO_ACCESS' },
    ]);

    expect(element.querySelector('.app-home__greeting')?.textContent?.trim()).toBe(
      'Hello, Ada Lovelace',
    );
    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Your modules');
    const links = [...element.querySelectorAll('a')];
    expect(links.map((link) => link.getAttribute('href'))).toEqual([
      '/mantenimiento/usuarios',
      '/mantenimiento/grupos',
    ]);
    expect(links[0]?.textContent).toContain('Users');
    expect(links[1]?.textContent).toContain('Groups');
    expect(links[0]?.querySelector('mat-icon')).not.toBeNull();
  });

  it('shows the no modules message when no module is accessible', async () => {
    session.setUser(ADA);
    const element = await renderHome([]);

    expect(element.querySelector('.app-home__no-modules')?.textContent?.trim()).toBe(
      'You do not have access to any modules yet.',
    );
    expect(element.querySelectorAll('a')).toHaveLength(0);
  });

  it('updates the accessible module links when access roles are reloaded', async () => {
    session.setUser(ADA);
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'users', active: true, role: 'ADMIN' }]);
    const fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    expect([...element.querySelectorAll('a')].map((link) => link.getAttribute('href'))).toEqual([
      '/mantenimiento/usuarios',
    ]);

    TestBed.inject(AccessService)
      .reload()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([{ code: 'groups', active: true, role: 'READER' }]);
    fixture.detectChanges();
    await fixture.whenStable();

    expect([...element.querySelectorAll('a')].map((link) => link.getAttribute('href'))).toEqual([
      '/mantenimiento/grupos',
    ]);
  });

  it('falls back to the generic greeting when there is no user', async () => {
    session.setUser(null);
    const element = await renderHome([]);

    expect(element.querySelector('.app-home__greeting')?.textContent?.trim()).toBe('Hello');
  });
});
