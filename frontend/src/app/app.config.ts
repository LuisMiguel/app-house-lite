import {
  ApplicationConfig,
  ErrorHandler,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
  provideZonelessChangeDetection,
} from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';

import { environment } from '../environments/environment';
import { routes } from './app.routes';
import { ApiConfiguration } from './core/api/generated/api-configuration';
import { csrfInterceptor } from './core/csrf/csrf.interceptor';
import { errorInterceptor } from './core/errors/error.interceptor';
import { GlobalErrorHandler } from './core/errors/global-error-handler';
import { FeatureTranslocoLoader } from './core/i18n/feature-transloco-loader';
import { AVAILABLE_LANGUAGES, DEFAULT_LANGUAGE, LanguageService } from './core/i18n/language.service';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideZonelessChangeDetection(),
    provideHttpClient(withInterceptors([errorInterceptor, csrfInterceptor])),
    { provide: ErrorHandler, useClass: GlobalErrorHandler },
    {
      provide: ApiConfiguration,
      useFactory: () => {
        const configuration = new ApiConfiguration();
        configuration.rootUrl = '';
        return configuration;
      },
    },
    provideRouter(routes, withComponentInputBinding()),
    ...provideTransloco({
      config: {
        availableLangs: [...AVAILABLE_LANGUAGES],
        defaultLang: DEFAULT_LANGUAGE,
        fallbackLang: DEFAULT_LANGUAGE,
        reRenderOnLangChange: true,
        prodMode: environment.production,
        missingHandler: {
          useFallbackTranslation: true,
        },
      },
      loader: FeatureTranslocoLoader,
    }),
    provideAppInitializer(() => {
      inject(LanguageService);
    }),
  ],
};
