import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatSelectChange, MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { TranslocoPipe } from '@jsverse/transloco';

import {
  AVAILABLE_LANGUAGES,
  isSupportedLanguage,
  LanguageService,
  type SupportedLanguage,
} from '../../../core/i18n/language.service';

@Component({
  selector: 'app-language-selector',
  imports: [MatFormFieldModule, MatSelectModule, TranslocoPipe],
  template: `
    <mat-form-field class="app-language-selector" appearance="outline" subscriptSizing="dynamic">
      <mat-label>{{ 'layout.language' | transloco }}</mat-label>
      <mat-select
        [value]="languageService.activeLanguage()"
        [aria-label]="'layout.language' | transloco"
        (selectionChange)="onSelectionChange($event)"
      >
        @for (language of languages; track language) {
          <mat-option [value]="language">{{ labelKey(language) | transloco }}</mat-option>
        }
      </mat-select>
    </mat-form-field>
  `,
  styles: `
    :host {
      display: inline-flex;
      width: 8.5rem;
      max-width: 45vw;
    }

    .app-language-selector {
      width: 100%;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LanguageSelectorComponent {
  protected readonly languageService = inject(LanguageService);
  protected readonly languages = AVAILABLE_LANGUAGES;

  protected labelKey(language: SupportedLanguage): string {
    return `layout.languages.${language}`;
  }

  protected onSelectionChange(event: MatSelectChange): void {
    const value: unknown = event.value;
    if (typeof value === 'string' && isSupportedLanguage(value)) {
      this.languageService.setLanguage(value);
    }
  }
}
