import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';

import { LanguageService } from './language.service';
import { LocalizedNumberPipe } from './localized-number.pipe';

describe('LocalizedNumberPipe', () => {
  let locale: ReturnType<typeof signal<string>>;
  let pipe: LocalizedNumberPipe;

  beforeEach(() => {
    locale = signal('es-ES');
    TestBed.configureTestingModule({
      providers: [{ provide: LanguageService, useValue: { locale } }],
    });
    pipe = TestBed.runInInjectionContext(() => new LocalizedNumberPipe());
  });

  it('formats numbers using the active locale', () => {
    expect(pipe.transform(1234.5)).toBe(new Intl.NumberFormat('es-ES').format(1234.5));
    expect(pipe.transform(-0.25)).toBe(new Intl.NumberFormat('es-ES').format(-0.25));
  });

  it('accepts custom formatting options', () => {
    const options: Intl.NumberFormatOptions = {
      style: 'currency',
      currency: 'EUR',
    };

    expect(pipe.transform(10, options)).toBe(new Intl.NumberFormat('es-ES', options).format(10));
  });

  it('reacts to language changes', () => {
    locale.set('en-US');

    expect(pipe.transform(1234.5)).toBe(new Intl.NumberFormat('en-US').format(1234.5));
  });

  it('returns an empty string for missing or non-finite values', () => {
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform(undefined)).toBe('');
    expect(pipe.transform(Number.NaN)).toBe('');
    expect(pipe.transform(Number.POSITIVE_INFINITY)).toBe('');
  });
});
