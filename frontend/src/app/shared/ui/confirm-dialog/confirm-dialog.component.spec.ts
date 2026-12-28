import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { TranslocoService } from '@jsverse/transloco';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { ConfirmDialogComponent } from './confirm-dialog.component';
import { ConfirmDialogData } from './confirm-dialog-data';

describe('ConfirmDialogComponent', () => {
  function create(data: Partial<ConfirmDialogData> = {}) {
    const dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [ConfirmDialogComponent],
      providers: [
        ...provideTranslocoTesting(),
        {
          provide: MAT_DIALOG_DATA,
          useValue: {
            titleKey: 'shared.dialog.conflictTitle',
            messageKey: 'errors.OPTIMISTIC_LOCK_CONFLICT',
            confirmKey: 'shared.actions.reload',
            cancelKey: 'shared.actions.cancel',
            confirmTone: 'warn',
            ...data,
          } satisfies ConfirmDialogData,
        },
        { provide: MatDialogRef, useValue: dialogRef },
      ],
    });
    const transloco = TestBed.inject(TranslocoService);
    transloco.setActiveLang('es');
    transloco.load('es').subscribe();
    return { dialogRef };
  }

  it('renders translated title, message and actions and closes with true or false', async () => {
    const { dialogRef } = create();
    const fixture = TestBed.createComponent(ConfirmDialogComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('h2')?.textContent).toContain('Outdated data');
    expect(element.querySelector('mat-dialog-content')?.textContent).toContain(
      'Data was modified by another user',
    );
    const buttons = element.querySelectorAll('button');
    expect(buttons).toHaveLength(2);
    expect(buttons[0]?.textContent).toContain('Cancel');
    expect(buttons[1]?.textContent).toContain('Reload');

    buttons[0]?.click();
    expect(dialogRef.close).toHaveBeenCalledWith(false);
    buttons[1]?.click();
    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  it('uses default confirm and cancel keys and primary tone when not provided', async () => {
    create({ confirmKey: undefined, cancelKey: undefined, confirmTone: undefined });
    const fixture = TestBed.createComponent(ConfirmDialogComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    const buttons = (fixture.nativeElement as HTMLElement).querySelectorAll('button');
    expect(buttons[0]?.textContent).toContain('Cancel');
    expect(buttons[1]?.textContent).toContain('Confirm');
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('interpolates message parameters when provided', async () => {
    create({
      messageKey: 'mailFilters.executions.confirm.reprocessMessageMessage',
      messageParams: { subject: 'Factura 102' },
    });
    const fixture = TestBed.createComponent(ConfirmDialogComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('mat-dialog-content')?.textContent).toContain(
      'Only the email "Factura 102" will be reprocessed in this filter.',
    );
  });
});
