import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';

import type { AuditLogResponse } from '../../core/api/generated/models/audit-log-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { AuditDetailDialogComponent } from './audit-detail-dialog.component';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

const OCCURRED_AT = '2026-01-15T10:30:00.000Z';

function entry(overrides: Partial<AuditLogResponse> = {}): AuditLogResponse {
  return {
    id: 10,
    actorId: 7,
    action: 'USER_ROLE_CHANGED',
    entityType: 'USER',
    entityId: 42,
    occurredAt: OCCURRED_AT,
    previousValue: {
      role: 'READER',
      removed: 'old',
      unchanged: 'same',
    },
    newValue: {
      role: 'ADMIN',
      added: 'new',
      unchanged: 'same',
    },
    ...overrides,
  };
}

describe('AuditDetailDialogComponent', () => {
  let viewport: ViewportStub;
  let dialogRef: { close: ReturnType<typeof vi.fn> };

  function configure(data: AuditLogResponse = entry()): void {
    viewport = new ViewportStub();
    dialogRef = { close: vi.fn() };
    TestBed.configureTestingModule({
      imports: [AuditDetailDialogComponent],
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: ViewportService, useValue: viewport },
        ...provideTranslocoTesting(),
      ],
    });
  }

  async function create(): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(AuditDetailDialogComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(() => {
    localStorage.clear();
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('shows backend metadata and a highlighted desktop diff table', async () => {
    configure();
    const element = await create();

    expect(element.querySelector('h2')?.textContent).toContain('Audit details');
    const metaText = element.querySelector('dl')?.textContent ?? '';
    expect(metaText).toContain('Date and time');
    const expectedDate = new Intl.DateTimeFormat('es-ES', {
      dateStyle: 'medium',
      timeStyle: 'medium',
    }).format(new Date(OCCURRED_AT));
    expect(metaText).toContain(expectedDate);
    expect(metaText).toContain('Actor');
    expect(metaText).toContain('7');
    expect(metaText).toContain('Change module role');
    expect(metaText).toContain('Entity');
    expect(metaText).toContain('User');
    expect(metaText).toContain('42');

    const table = element.querySelector('table');
    expect(table?.getAttribute('aria-label')).toBe('Audit entry changes');
    const headers = Array.from(table?.querySelectorAll('thead th') ?? []).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual(['Field', 'Previous', 'New']);

    const rows = Array.from(table?.querySelectorAll('tbody tr') ?? []);
    expect(rows.map((row) => row.querySelector('th')?.textContent?.trim().split(/\s+/)[0])).toEqual([
      'added',
      'removed',
      'role',
      'unchanged',
    ]);
    expect(rows[0]?.classList.contains('app-audit-detail-dialog__row--changed')).toBe(true);
    expect(rows[0]?.textContent).toContain('Added');
    expect(rows[1]?.classList.contains('app-audit-detail-dialog__row--changed')).toBe(true);
    expect(rows[1]?.textContent).toContain('Removed');
    expect(rows[2]?.classList.contains('app-audit-detail-dialog__row--changed')).toBe(true);
    expect(rows[2]?.textContent).toContain('Modified');
    expect(rows[2]?.textContent).toContain('"READER"');
    expect(rows[2]?.textContent).toContain('"ADMIN"');
    expect(rows[3]?.classList.contains('app-audit-detail-dialog__row--changed')).toBe(false);
    expect(rows[3]?.textContent).not.toContain('Unchanged');
    const addedCells = rows[0]?.querySelectorAll('td') ?? [];
    expect(addedCells[0]?.textContent?.trim()).toBe('—');
    expect(addedCells[1]?.querySelector('pre')?.textContent).toBe('"new"');

    const button = element.querySelector('button');
    expect(button?.textContent).toContain('Close');
    button?.click();
    expect(dialogRef.close).toHaveBeenCalled();
  });

  it('renders stacked blocks with changed labels and accessible values on mobile', async () => {
    configure();
    viewport.setDesktop(false);
    const element = await create();

    expect(element.querySelector('table')).toBeNull();
    const blocks = Array.from(element.querySelectorAll('li.app-audit-detail-dialog__block'));
    expect(blocks).toHaveLength(4);
    const changed = blocks.filter((block) =>
      block.classList.contains('app-audit-detail-dialog__block--changed'),
    );
    expect(changed).toHaveLength(3);
    expect(
      blocks.map(
        (block) =>
          block.querySelector('.app-audit-detail-dialog__field')?.textContent?.trim(),
      ),
    ).toEqual(['added', 'removed', 'role', 'unchanged']);
    expect(blocks[2]?.textContent).toContain('Previous');
    expect(blocks[2]?.textContent).toContain('New');
    expect(blocks[2]?.textContent).toContain('Modified');
  });

  it('shows the empty values message when there is no diff', async () => {
    configure(
      entry({
        previousValue: undefined,
        newValue: undefined,
        actorId: undefined,
        entityId: undefined,
        action: undefined,
        entityType: undefined,
      }),
    );
    const element = await create();

    expect(element.textContent).toContain('This entry has no previous or new values.');
    expect(element.querySelector('table')).toBeNull();
    expect(element.querySelectorAll('.app-audit-detail-dialog__empty')).toHaveLength(1);
    expect(element.querySelector('dl')?.textContent?.match(/—/g)?.length).toBe(4);
  });

  it('keeps unknown action and entity codes visible without inventing labels', async () => {
    configure(
      entry({
        action: 'FUTURE_ACTION',
        entityType: 'FUTURE_ENTITY',
        previousValue: undefined,
        newValue: undefined,
      }),
    );
    const element = await create();

    const unknown = Array.from(
      element.querySelectorAll('.app-audit-detail-dialog__unknown-action'),
    ).map((span) => span.textContent?.trim());
    expect(unknown).toEqual(['FUTURE_ACTION', 'FUTURE_ENTITY']);
    expect(element.textContent).toContain('This entry has no previous or new values.');
  });

  it('formats null JSON values distinctly from missing fields', async () => {
    configure(
      entry({
        previousValue: {},
        newValue: { enabled: null },
      }),
    );
    const element = await create();

    const row = element.querySelector('tbody tr');
    expect(row?.textContent).toContain('enabled');
    expect(row?.textContent).toContain('—');
    expect(row?.textContent).toContain('null');
    expect(row?.classList.contains('app-audit-detail-dialog__row--changed')).toBe(true);
  });
});
