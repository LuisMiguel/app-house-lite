import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';

import { LanguageService } from './language.service';
import { LocalizedDatePipe } from './localized-date.pipe';

describe('LocalizedDatePipe', () => {
  let locale: ReturnType<typeof signal<string>>;
  let pipe: LocalizedDatePipe;

  beforeEach(() => {
    locale = signal('es-ES');
    TestBed.configureTestingModule({
      providers: [{ provide: LanguageService, useValue: { locale } }],
    });
    pipe = TestBed.runInInjectionContext(() => new LocalizedDatePipe());
  });

  it('formats dates using the active locale and medium date style by default', () => {
    const date = new Date(2026, 11, 26, 12, 0, 0);
    const expected = new Intl.DateTimeFormat('es-ES', { dateStyle: 'medium' }).format(date);

    expect(pipe.transform(date)).toBe(expected);
  });

  it('accepts ISO strings, timestamps and custom options', () => {
    const value = new Date(2026, 0, 5, 9, 30, 0);
    const options: Intl.DateTimeFormatOptions = {
      year: 'numeric',
      month: 'long',
      day: 'numeric',
    };
    const expected = new Intl.DateTimeFormat('es-ES', options).format(value);

    expect(pipe.transform('2026-01-05T09:30:00', options)).toBe(expected);
    expect(pipe.transform(value.getTime(), options)).toBe(expected);
  });

  it('reacts to language changes', () => {
    const date = new Date(2026, 11, 26, 12, 0, 0);
    const expected = new Intl.DateTimeFormat('en-US', { dateStyle: 'medium' }).format(date);

    locale.set('en-US');

    expect(pipe.transform(date)).toBe(expected);
  });

  it('returns an empty string for empty or invalid dates', () => {
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform(undefined)).toBe('');
    expect(pipe.transform('')).toBe('');
    expect(pipe.transform('not-a-date')).toBe('');
  });
});
