import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { TranslocoPipe } from '@jsverse/transloco';

import { ConfirmDialogData } from './confirm-dialog-data';

@Component({
  selector: 'app-confirm-dialog',
  imports: [MatButtonModule, MatDialogModule, TranslocoPipe],
  template: `
    <h2 mat-dialog-title>{{ data.titleKey | transloco }}</h2>
    <mat-dialog-content>
      <p class="m-0">{{ data.messageKey | transloco: data.messageParams ?? {} }}</p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" [mat-dialog-close]="false">
        {{ cancelKey | transloco }}
      </button>
      <button
        mat-flat-button
        type="button"
        [mat-dialog-close]="true"
        [color]="data.confirmTone === 'warn' ? 'warn' : 'primary'"
      >
        {{ confirmKey | transloco }}
      </button>
    </mat-dialog-actions>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfirmDialogComponent {
  protected readonly data = inject<ConfirmDialogData>(MAT_DIALOG_DATA);
  protected readonly cancelKey = this.data.cancelKey ?? 'shared.actions.cancel';
  protected readonly confirmKey = this.data.confirmKey ?? 'shared.actions.confirm';
}
