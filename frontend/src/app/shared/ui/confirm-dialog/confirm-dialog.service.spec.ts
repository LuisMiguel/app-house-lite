import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { firstValueFrom, of } from 'rxjs';

import { ConfirmDialogComponent } from './confirm-dialog.component';
import { ConfirmDialogService } from './confirm-dialog.service';

describe('ConfirmDialogService', () => {
  let service: ConfirmDialogService;
  let dialog: { open: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    dialog = { open: vi.fn() };
    TestBed.configureTestingModule({
      providers: [{ provide: MatDialog, useValue: dialog }],
    });
    service = TestBed.inject(ConfirmDialogService);
  });

  it('opens the confirm dialog with the given data and maps a confirmed result', async () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(true) });

    const result = await firstValueFrom(
      service.confirm({
        titleKey: 'shared.dialog.conflictTitle',
        messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
        confirmKey: 'shared.actions.reload',
        confirmTone: 'warn',
      }),
    );

    expect(result).toBe(true);
    expect(dialog.open).toHaveBeenCalledWith(ConfirmDialogComponent, {
      data: {
        titleKey: 'shared.dialog.conflictTitle',
        messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
        confirmKey: 'shared.actions.reload',
        confirmTone: 'warn',
      },
      autoFocus: 'dialog',
      restoreFocus: true,
      width: 'min(32rem, 90vw)',
    });
  });

  it('maps dismissed or cancelled dialogs to false', async () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(undefined) });

    const result = await firstValueFrom(
      service.confirm({ titleKey: 'title', messageKey: 'message' }),
    );

    expect(result).toBe(false);
  });

  it('maps an explicit false result to false', async () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(false) });

    const result = await firstValueFrom(
      service.confirm({ titleKey: 'title', messageKey: 'message' }),
    );

    expect(result).toBe(false);
  });
});
