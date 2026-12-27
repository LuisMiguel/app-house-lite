import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { provideTranslocoTesting } from '../testing/transloco-testing';
import { ApiConfiguration } from './core/api/generated/api-configuration';
import { App } from './app.component';

describe('App', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        ...provideTranslocoTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('shows the loading state while the session is resolved and keeps the router outlet', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('app-loading-state')).not.toBeNull();
    expect(element.querySelector('router-outlet')).not.toBeNull();

    httpMock.expectOne('/api/v1/auth/me').flush({
      email: 'ada@example.com',
      firstName: 'Ada',
      lastName: 'Lovelace',
    });
    fixture.detectChanges();
    await fixture.whenStable();

    expect(element.querySelector('app-loading-state')).toBeNull();
    expect(element.querySelector('router-outlet')).not.toBeNull();
  });

  it('stops loading and stays anonymous when the session request fails', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    httpMock
      .expectOne('/api/v1/auth/me')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('app-loading-state')).toBeNull();
    expect(element.querySelector('router-outlet')).not.toBeNull();
  });
});
