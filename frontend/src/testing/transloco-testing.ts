import { Translation, TranslocoLoader, provideTransloco } from '@jsverse/transloco';
import { Observable, of } from 'rxjs';

const TEST_TRANSLATIONS: Translation = {
  errors: {
    UNKNOWN_CODE: 'Unknown error',
    VALIDATION_ERROR: 'Validation error',
    OPTIMISTIC_LOCK_CONFLICT: 'Data was modified by another user',
    REQUIRED: 'Required field',
    SIZE: 'Out of range',
    FORBIDDEN: 'You do not have permission',
    RESOURCE_NOT_FOUND: 'Resource not found',
    ROLE_EXCEEDS_OWN: 'Role exceeds own role',
  },
  menu: {
    title: 'Main menu',
    maintenance: 'Maintenance',
    users: 'Users',
    groups: 'Groups',
    modules: 'Modules',
    accessLogs: 'Access log',
    mailbox: 'Mailboxes',
    mailFilters: 'Mail filters',
  },
  layout: {
    appName: 'App House Lite',
    language: 'Language',
    openMenu: 'Open menu',
    languages: {
      es: 'Spanish',
      en: 'English',
    },
    home: {
      title: 'Home',
      welcome: 'Welcome to App House Lite',
      description: 'Select a section from the menu to get started.',
      greeting: 'Hello',
      modulesTitle: 'Your modules',
      noModules: 'You do not have access to any modules yet.',
    },
    errorPages: {
      forbiddenTitle: 'Access denied',
      notFoundTitle: 'Page not found',
      backHome: 'Back to home',
    },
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
    states: {
      loading: 'Loading…',
    },
    table: {
      label: 'Data table',
      empty: 'No data to display.',
    },
    placeholder: {
      description: 'This section will be available soon.',
    },
  },
  auth: {
    login: {
      title: 'Sign in',
      subtitle: 'Sign in with your Google account to access App House Lite.',
      googleButton: 'Sign in with Google',
      sessionExpired: 'Your session has expired. Please sign in again.',
      errors: {
        PENDING: 'Your account is pending approval.',
        REJECTED: 'Your access request has been rejected.',
        DISABLED: 'Your account is disabled.',
        DOMAIN_NOT_ALLOWED: 'Your email domain is not allowed.',
        EMAIL_NOT_VERIFIED: 'Your email address is not verified.',
        ERROR: 'Sign-in could not be completed. Please try again.',
        GENERIC: 'Sign-in failed. Please try again.',
      },
    },
    menu: {
      userMenu: 'User menu',
      logout: 'Sign out',
    },
    user: {
      greeting: 'Hello, {{ name }}',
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
