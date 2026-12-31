import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { DOCUMENT } from '@angular/common';
import { TestBed } from '@angular/core/testing';
import { provideTransloco, TranslocoService } from '@jsverse/transloco';

import {
  FEATURE_TRANSLATION_FILES,
  FeatureTranslocoLoader,
} from './feature-transloco-loader';
import {
  AVAILABLE_LANGUAGES,
  DEFAULT_LANGUAGE,
  LANGUAGE_STORAGE_KEY,
  LanguageService,
} from './language.service';

const PAYLOADS: Record<(typeof FEATURE_TRANSLATION_FILES)[number], object> = {
  errors: { errors: { VALIDATION_ERROR: 'Validation error', REQUIRED: 'Required field' } },
  menu: { menu: { title: 'Menu' } },
  layout: { layout: { appName: 'App House Lite' } },
  shared: { shared: { actions: { retry: 'Retry' } } },
  auth: { auth: { login: { title: 'Sign in' } } },
  modules: { modules: { title: 'Modules' } },
  groups: { groups: { title: 'Groups' } },
  users: { users: { title: 'Users' } },
  logs: { logs: { title: 'Logs' } },
  mailbox: { mailbox: { title: 'Mail accounts' } },
  'mail-filters': { mailFilters: { title: 'Mail filters' } },
  invoices: { invoices: { title: 'Invoices' } },
};

function configureTestingModule(): void {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      ...provideTransloco({
        config: {
          availableLangs: [...AVAILABLE_LANGUAGES],
          defaultLang: DEFAULT_LANGUAGE,
          fallbackLang: DEFAULT_LANGUAGE,
          reRenderOnLangChange: true,
          prodMode: true,
        },
        loader: FeatureTranslocoLoader,
      }),
    ],
  });
}

describe('LanguageService', () => {
  let httpMock: HttpTestingController;

  function flushLanguage(lang: string): void {
    for (const file of FEATURE_TRANSLATION_FILES) {
      httpMock.expectOne(`/i18n/${lang}/${file}.json`).flush(PAYLOADS[file]);
    }
  }

  beforeEach(() => {
    localStorage.clear();
    configureTestingModule();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('defaults to Spanish when no language is stored', () => {
    const service = TestBed.inject(LanguageService);
    flushLanguage('es');

    const document = TestBed.inject(DOCUMENT);
    expect(service.activeLanguage()).toBe('es');
    expect(service.locale()).toBe('es-ES');
    expect(document.documentElement.lang).toBe('es');
    expect(localStorage.getItem(LANGUAGE_STORAGE_KEY)).toBeNull();

    const transloco = TestBed.inject(TranslocoService);
    expect(transloco.getActiveLang()).toBe('es');
    expect(transloco.translate('errors.REQUIRED')).toBe('Required field');
  });

  it('initializes with the stored supported language', () => {
    localStorage.setItem(LANGUAGE_STORAGE_KEY, 'en');
    const service = TestBed.inject(LanguageService);
    flushLanguage('en');

    expect(service.activeLanguage()).toBe('en');
    expect(service.locale()).toBe('en-US');
    expect(TestBed.inject(DOCUMENT).documentElement.lang).toBe('en');
    expect(localStorage.length).toBe(1);
  });

  it('falls back to the default language when the stored value is unsupported', () => {
    localStorage.setItem(LANGUAGE_STORAGE_KEY, 'fr');
    const service = TestBed.inject(LanguageService);
    flushLanguage('es');

    expect(service.activeLanguage()).toBe('es');
    expect(service.locale()).toBe('es-ES');
  });

  it('changes the active language without reload and persists only the language', () => {
    const service = TestBed.inject(LanguageService);
    flushLanguage('es');

    service.setLanguage('en');
    flushLanguage('en');

    const document = TestBed.inject(DOCUMENT);
    expect(service.activeLanguage()).toBe('en');
    expect(service.locale()).toBe('en-US');
    expect(document.documentElement.lang).toBe('en');
    expect(localStorage.length).toBe(1);
    expect(localStorage.getItem(LANGUAGE_STORAGE_KEY)).toBe('en');
    expect(TestBed.inject(TranslocoService).translate('errors.VALIDATION_ERROR')).toBe(
      'Validation error',
    );

    service.setLanguage('es');
    expect(service.activeLanguage()).toBe('es');
    expect(localStorage.length).toBe(1);
    expect(localStorage.getItem(LANGUAGE_STORAGE_KEY)).toBe('es');
  });

  it('works without browser storage available', () => {
    TestBed.resetTestingModule();
    const documentElement = { lang: '' };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DOCUMENT,
          useValue: { documentElement, defaultView: null } as unknown as Document,
        },
        ...provideTransloco({
          config: {
            availableLangs: [...AVAILABLE_LANGUAGES],
            defaultLang: DEFAULT_LANGUAGE,
            fallbackLang: DEFAULT_LANGUAGE,
            prodMode: true,
          },
          loader: FeatureTranslocoLoader,
        }),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);

    const service = TestBed.inject(LanguageService);
    flushLanguage('es');
    service.setLanguage('en');
    flushLanguage('en');

    expect(service.activeLanguage()).toBe('en');
    expect(documentElement.lang).toBe('en');
  });
});
