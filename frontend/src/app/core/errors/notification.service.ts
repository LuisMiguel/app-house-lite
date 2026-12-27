import { inject, Injectable } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { TranslocoService } from '@jsverse/transloco';

const DEFAULT_DURATION_MS = 8000;
const UNKNOWN_ERROR_KEY = 'errors.UNKNOWN_CODE';
const CLOSE_ACTION_KEY = 'shared.actions.close';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly snackBar = inject(MatSnackBar);
  private readonly transloco = inject(TranslocoService);

  showErrorCode(code: string | null | undefined): void {
    const key = code ? `errors.${code}` : UNKNOWN_ERROR_KEY;
    this.showErrorKey(key);
  }

  showErrorKey(key: string): void {
    this.snackBar.open(this.translateOrFallback(key), this.translate(CLOSE_ACTION_KEY), {
      duration: DEFAULT_DURATION_MS,
      panelClass: 'app-snackbar-error',
    });
  }

  showSuccessKey(key: string): void {
    this.snackBar.open(this.translateOrFallback(key), this.translate(CLOSE_ACTION_KEY), {
      duration: 5000,
      panelClass: 'app-snackbar-success',
    });
  }

  private translateOrFallback(key: string): string {
    const translated = this.translate(key);
    return translated === key ? this.translate(UNKNOWN_ERROR_KEY) : translated;
  }

  private translate(key: string): string {
    return this.transloco.translate(key);
  }
}
