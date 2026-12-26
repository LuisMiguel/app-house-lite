import { Translation, TranslocoLoader, provideTransloco } from '@jsverse/transloco';
import { Observable, of } from 'rxjs';

const TEST_TRANSLATIONS: Translation = {
  errors: {
    UNKNOWN_CODE: 'Unknown error',
    VALIDATION_ERROR: 'Validation error',
    OPTIMISTIC_LOCK_CONFLICT: 'Data was modified by another user',
    REQUIRED: 'Required field',
    SIZE: 'Out of range',
  },
  shared: {
    actions: {
      retry: 'Retry',
      close: 'Close',
      confirm: 'Confirm',
      cancel: 'Cancel',
      reload: 'Reload',
    },
    dialog: {
      conflictTitle: 'Outdated data',
    },
  },
};

class InlineTranslocoLoader implements TranslocoLoader {
  getTranslation(): Observable<Translation> {
    return of(TEST_TRANSLATIONS);
  }
}

export function provideTranslocoTesting(): ReturnType<typeof provideTransloco> {
  return provideTransloco({
    config: {
      availableLangs: ['es', 'en'],
      defaultLang: 'es',
      fallbackLang: 'es',
      reRenderOnLangChange: true,
      prodMode: true,
    },
    loader: InlineTranslocoLoader,
  });
}
