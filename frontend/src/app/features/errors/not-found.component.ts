import { Location } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';

import { ErrorPageComponent } from './error-page.component';
import { resolveErrorCode } from './error-code';

@Component({
  selector: 'app-not-found',
  imports: [ErrorPageComponent],
  template: `
    <app-error-page
      code="404"
      titleKey="layout.errorPages.notFoundTitle"
      [messageKey]="messageKey"
    />
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotFoundComponent {
  private readonly location = inject(Location);
  protected readonly messageKey = `errors.${resolveErrorCode(this.location, 'RESOURCE_NOT_FOUND')}`;
}
