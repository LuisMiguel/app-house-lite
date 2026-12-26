import { computed, DOCUMENT, inject, Injectable, signal } from '@angular/core';
import { TranslocoService } from '@jsverse/transloco';

export const AVAILABLE_LANGUAGES = ['es', 'en'] as const;
export const DEFAULT_LANGUAGE: SupportedLanguage = 'es';
export const LANGUAGE_STORAGE_KEY = 'app-house-lite.language';

export type SupportedLanguage = (typeof AVAILABLE_LANGUAGES)[number];

const LOCALES: Record<SupportedLanguage, string> = {
  es: 'es-ES',
  en: 'en-US',
};

export function isSupportedLanguage(value: string | null): value is SupportedLanguage {
  return value !== null && (AVAILABLE_LANGUAGES as readonly string[]).includes(value);
}

@Injectable({ providedIn: 'root' })
export class LanguageService {
  private readonly transloco = inject(TranslocoService);
  private readonly document = inject(DOCUMENT);
  private readonly activeLanguageState = signal<SupportedLanguage>(
    this.resolveInitialLanguage(),
  );

  readonly activeLanguage = this.activeLanguageState.asReadonly();
  readonly locale = computed(() => LOCALES[this.activeLanguage()]);

  constructor() {
    this.applyLanguage(this.activeLanguage());
  }

  setLanguage(language: SupportedLanguage): void {
    this.activeLanguageState.set(language);
    this.persist(language);
    this.applyLanguage(language);
  }

  private resolveInitialLanguage(): SupportedLanguage {
    const stored = this.document.defaultView?.localStorage.getItem(LANGUAGE_STORAGE_KEY) ?? null;
    return isSupportedLanguage(stored) ? stored : DEFAULT_LANGUAGE;
  }

  private persist(language: SupportedLanguage): void {
    this.document.defaultView?.localStorage.setItem(LANGUAGE_STORAGE_KEY, language);
  }

  private applyLanguage(language: SupportedLanguage): void {
    this.document.documentElement.lang = language;
    this.transloco.setActiveLang(language);
    this.transloco.load(language).subscribe();
  }
}
