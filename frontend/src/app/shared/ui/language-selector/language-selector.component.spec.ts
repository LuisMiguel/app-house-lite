import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MatSelect } from '@angular/material/select';
import { By } from '@angular/platform-browser';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { type SupportedLanguage } from '../../../core/i18n/language.service';
import { LanguageSelectorComponent } from './language-selector.component';
import { LanguageService } from '../../../core/i18n/language.service';

describe('LanguageSelectorComponent', () => {
  const activeLanguage = signal<SupportedLanguage>('es');
  const setLanguage = vi.fn((language: SupportedLanguage) => activeLanguage.set(language));

  beforeEach(() => {
    activeLanguage.set('es');
    setLanguage.mockClear();
    TestBed.configureTestingModule({
      imports: [LanguageSelectorComponent],
      providers: [
        ...provideTranslocoTesting(),
        {
          provide: LanguageService,
          useValue: { activeLanguage: activeLanguage.asReadonly(), setLanguage },
        },
      ],
    });
  });

  it('renders the translated label, current language and options', async () => {
    const fixture = TestBed.createComponent(LanguageSelectorComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('mat-label')?.textContent).toBe('Language');
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;
    expect(select.value).toBe('es');
    expect(select.options.map((option) => option.viewValue)).toEqual(['Spanish', 'English']);
    expect(select.ariaLabel).toBe('Language');
  });

  it('changes the language only for supported values', async () => {
    const fixture = TestBed.createComponent(LanguageSelectorComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    const component = fixture.componentInstance as unknown as {
      onSelectionChange(event: { value: unknown }): void;
    };

    component.onSelectionChange({ value: 'en' });
    expect(setLanguage).toHaveBeenCalledWith('en');

    component.onSelectionChange({ value: 'fr' });
    component.onSelectionChange({ value: null });
    expect(setLanguage).toHaveBeenCalledTimes(1);
  });
});
