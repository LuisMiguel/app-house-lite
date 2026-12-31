import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { TranslocoLoader, Translation } from '@jsverse/transloco';
import { forkJoin, map, Observable } from 'rxjs';

export const FEATURE_TRANSLATION_FILES = [
  'errors',
  'menu',
  'layout',
  'shared',
  'auth',
  'modules',
  'groups',
  'users',
  'logs',
  'mailbox',
  'mail-filters',
  'invoices',
] as const;

@Injectable({ providedIn: 'root' })
export class FeatureTranslocoLoader implements TranslocoLoader {
  private readonly http = inject(HttpClient);

  getTranslation(lang: string): Observable<Translation> {
    const requests = FEATURE_TRANSLATION_FILES.map((file) =>
      this.http.get<Translation>(`/i18n/${lang}/${file}.json`),
    );

    return forkJoin(requests).pipe(
      map((parts) =>
        parts.reduce<Translation>((merged, part) => ({ ...merged, ...part }), {}),
      ),
    );
  }
}
