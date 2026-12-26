import { Location } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';

import { ErrorPageComponent } from './error-page.component';
import { resolveErrorCode } from './error-code';

@Component({
  selector: 'app-forbidden',
  imports: [ErrorPageComponent],
  template: `
    <app-error-page
      code="403"
      titleKey="layout.errorPages.forbiddenTitle"
      [messageKey]="messageKey"
    />
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ForbiddenComponent {
  private readonly location = inject(Location);
  protected readonly messageKey = `errors.${resolveErrorCode(this.location, 'FORBIDDEN')}`;
}
