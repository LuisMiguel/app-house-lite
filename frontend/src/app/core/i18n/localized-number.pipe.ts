import { inject, Pipe, PipeTransform } from '@angular/core';

import { LanguageService } from './language.service';

@Pipe({
  name: 'localizedNumber',
  pure: false,
})
export class LocalizedNumberPipe implements PipeTransform {
  private readonly languages = inject(LanguageService);

  transform(
    value: number | null | undefined,
    options?: Intl.NumberFormatOptions,
  ): string {
    if (value === null || value === undefined || !Number.isFinite(value)) {
      return '';
    }

    return new Intl.NumberFormat(this.languages.locale(), options).format(value);
  }
}
