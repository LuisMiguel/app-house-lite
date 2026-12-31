import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';

import {
  FEATURE_TRANSLATION_FILES,
  FeatureTranslocoLoader,
} from './feature-transloco-loader';

describe('FeatureTranslocoLoader', () => {
  let loader: FeatureTranslocoLoader;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    loader = TestBed.inject(FeatureTranslocoLoader);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('loads every feature file for a language and merges them', async () => {
    const result = firstValueFrom(loader.getTranslation('es'));

    for (const file of FEATURE_TRANSLATION_FILES) {
      const request = httpMock.expectOne(`/i18n/es/${file}.json`);
      expect(request.request.method).toBe('GET');
      request.flush({ [file]: { key: `${file}-es` } });
    }

    await expect(result).resolves.toEqual({
      errors: { key: 'errors-es' },
      menu: { key: 'menu-es' },
      layout: { key: 'layout-es' },
      shared: { key: 'shared-es' },
      auth: { key: 'auth-es' },
      modules: { key: 'modules-es' },
      groups: { key: 'groups-es' },
      users: { key: 'users-es' },
      logs: { key: 'logs-es' },
      mailbox: { key: 'mailbox-es' },
      'mail-filters': { key: 'mail-filters-es' },
      invoices: { key: 'invoices-es' },
    });
  });

  it('rejects when a feature file request fails', async () => {
    const result = firstValueFrom(loader.getTranslation('en'));

    for (const file of FEATURE_TRANSLATION_FILES) {
      if (file === 'errors') {
        continue;
      }
      const request = httpMock.expectOne(`/i18n/en/${file}.json`);
      request.flush({ [file]: { key: `${file}-en` } });
    }
    // Flush the failing request last so forkJoin never cancels in-flight requests.
    httpMock
      .expectOne('/i18n/en/errors.json')
      .flush('failure', { status: 500, statusText: 'Server Error' });

    await expect(result).rejects.toThrow();
  });
});
