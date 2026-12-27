import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { TranslocoService } from '@jsverse/transloco';

import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { NotificationService } from './notification.service';

describe('NotificationService', () => {
  let service: NotificationService;
  let snackBar: { open: ReturnType<typeof vi.fn> };
  let transloco: TranslocoService;

  const translations: Record<string, string> = {
    'errors.VALIDATION_ERROR': 'Validation error',
    'errors.UNKNOWN_CODE': 'Unknown error',
    'shared.actions.close': 'Close',
  };

  beforeEach(() => {
    snackBar = { open: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        ...provideTranslocoTesting(),
        { provide: MatSnackBar, useValue: snackBar },
      ],
    });
    transloco = TestBed.inject(TranslocoService);
    transloco.setActiveLang('es');
    vi.spyOn(transloco, 'translate').mockImplementation(
      (key: Parameters<TranslocoService['translate']>[0]) =>
        typeof key === 'string' ? (translations[key] ?? key) : '',
    );
    service = TestBed.inject(NotificationService);
  });

  it('shows a translated message and close action for a known error code', () => {
    service.showErrorCode('VALIDATION_ERROR');

    expect(snackBar.open).toHaveBeenCalledWith('Validation error', 'Close', {
      duration: 8000,
      panelClass: 'app-snackbar-error',
    });
  });

  it('falls back to UNKNOWN_CODE for an unknown or missing code', () => {
    service.showErrorCode('NOT_IN_CATALOG');
    service.showErrorCode(null);

    expect(snackBar.open).toHaveBeenNthCalledWith(1, 'Unknown error', 'Close', {
      duration: 8000,
      panelClass: 'app-snackbar-error',
    });
    expect(snackBar.open).toHaveBeenNthCalledWith(2, 'Unknown error', 'Close', {
      duration: 8000,
      panelClass: 'app-snackbar-error',
    });
  });

  it('shows a translated message for a known translation key', () => {
    service.showErrorKey('errors.VALIDATION_ERROR');

    expect(snackBar.open).toHaveBeenCalledWith(
      'Validation error',
      'Close',
      expect.objectContaining({ duration: 8000 }),
    );
  });

  it('falls back to UNKNOWN_CODE when the requested key does not exist', () => {
    service.showErrorKey('errors.MISSING');

    expect(snackBar.open).toHaveBeenCalledWith(
      'Unknown error',
      'Close',
      expect.objectContaining({ panelClass: 'app-snackbar-error' }),
    );
  });

  it('shows a translated success message with the success panel class', () => {
    service.showSuccessKey('errors.VALIDATION_ERROR');

    expect(snackBar.open).toHaveBeenCalledWith('Validation error', 'Close', {
      duration: 5000,
      panelClass: 'app-snackbar-success',
    });
  });
});
