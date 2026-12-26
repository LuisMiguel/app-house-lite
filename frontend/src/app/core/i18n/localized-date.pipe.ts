import { inject, Pipe, PipeTransform } from '@angular/core';

import { LanguageService } from './language.service';

@Pipe({
  name: 'localizedDate',
  pure: false,
})
export class LocalizedDatePipe implements PipeTransform {
  private readonly languages = inject(LanguageService);

  transform(
    value: Date | string | number | null | undefined,
    options?: Intl.DateTimeFormatOptions,
  ): string {
    if (value === null || value === undefined || value === '') {
      return '';
    }

    const date = value instanceof Date ? value : new Date(value);
    if (Number.isNaN(date.getTime())) {
      return '';
    }

    return new Intl.DateTimeFormat(
      this.languages.locale(),
      options ?? { dateStyle: 'medium' },
    ).format(date);
  }
}
