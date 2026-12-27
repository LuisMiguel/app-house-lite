import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { TranslocoPipe } from '@jsverse/transloco';

import { ViewportService } from '../../../core/layout/viewport.service';
import { EmptyStateComponent } from '../states/empty-state.component';
import { ErrorStateComponent } from '../states/error-state.component';
import { LoadingStateComponent } from '../states/loading-state.component';

export interface DataTableColumn {
  readonly key: string;
  readonly headerKey: string;
  readonly formatter?: (value: unknown) => string;
}

const ACTION_COLUMN_KEY = '__action';

@Component({
  selector: 'app-data-table',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    MatButtonModule,
    MatPaginatorModule,
    MatTableModule,
    TranslocoPipe,
  ],
  template: `
    @if (loading()) {
      <app-loading-state />
    } @else if (errorKey(); as error) {
      <app-error-state [messageKey]="error" (retry)="retry.emit()" />
    } @else if (rows().length === 0) {
      <app-empty-state [messageKey]="emptyKey()" />
    } @else {
      @if (viewport.isDesktop()) {
        <div class="app-data-table__table-wrapper">
          <table
            mat-table
            [dataSource]="pagedRows()"
            class="app-data-table__table"
            [attr.aria-label]="labelKey() | transloco"
          >
            @for (column of columns(); track column.key) {
              <ng-container [matColumnDef]="column.key">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ column.headerKey | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">{{ cellValue(row, column) }}</td>
              </ng-container>
            }
            @if (hasAction()) {
              <ng-container [matColumnDef]="actionColumnKey">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'shared.table.actions' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">
                  <button mat-button type="button" (click)="onRowAction(row)">
                    {{ actionLabel() | transloco }}
                  </button>
                </td>
              </ng-container>
            }
            <tr mat-header-row *matHeaderRowDef="displayColumnKeys()"></tr>
            <tr mat-row *matRowDef="let row; columns: displayColumnKeys()"></tr>
          </table>
        </div>
      } @else {
        <ul class="app-data-table__cards">
          @for (row of pagedRows(); track $index) {
            <li class="app-data-table__card">
              <dl class="app-data-table__card-list">
                @for (column of columns(); track column.key) {
                  <div class="app-data-table__card-item">
                    <dt>{{ column.headerKey | transloco }}</dt>
                    <dd>{{ cellValue(row, column) }}</dd>
                  </div>
                }
              </dl>
              @if (hasAction()) {
                <button
                  mat-button
                  type="button"
                  class="app-data-table__card-action"
                  (click)="onRowAction(row)"
                >
                  {{ actionLabel() | transloco }}
                </button>
              }
            </li>
          }
        </ul>
      }
      <mat-paginator
        class="app-data-table__paginator"
        [length]="rows().length"
        [pageIndex]="currentPageIndex()"
        [pageSize]="currentPageSize()"
        [pageSizeOptions]="pageSizeOptionsList()"
        [attr.aria-label]="labelKey() | transloco"
        (page)="onPage($event)"
      />
    }
  `,
  styles: `
    .app-data-table__table-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-data-table__table {
      width: 100%;
    }

    .app-data-table__cards {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-data-table__card {
      padding: 0.75rem 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-data-table__card-list {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin: 0;
    }

    .app-data-table__card-item {
      min-width: 0;
    }

    .app-data-table__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-data-table__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-data-table__card-action {
      margin-top: 0.5rem;
    }

    .app-data-table__paginator {
      margin-top: 0.5rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DataTableComponent {
  readonly columns = input.required<readonly DataTableColumn[]>();
  readonly rows = input.required<readonly object[]>();
  readonly loading = input(false);
  readonly errorKey = input<string | null>(null);
  readonly emptyKey = input('shared.table.empty');
  readonly labelKey = input('shared.table.label');
  readonly actionLabelKey = input<string | null>(null);
  readonly pageSize = input(10);
  readonly pageSizeOptions = input<readonly number[]>([5, 10, 25]);
  readonly retry = output<void>();
  readonly rowAction = output<object>();

  protected readonly viewport = inject(ViewportService);
  protected readonly actionColumnKey = ACTION_COLUMN_KEY;

  private readonly pageIndexState = signal(0);
  private readonly selectedPageSize = signal<number | null>(null);

  protected readonly hasAction = computed(() => {
    const key = this.actionLabelKey();
    return key !== null && key.trim().length > 0;
  });
  protected readonly actionLabel = computed(() => this.actionLabelKey() ?? '');
  protected readonly pageSizeOptionsList = computed(() => [...this.pageSizeOptions()]);
  protected readonly currentPageSize = computed(() => {
    const selected = this.selectedPageSize();
    return selected ?? Math.max(1, this.pageSize());
  });
  protected readonly currentPageIndex = computed(() => {
    const totalPages = Math.max(
      1,
      Math.ceil(this.rows().length / this.currentPageSize()),
    );
    return Math.min(this.pageIndexState(), totalPages - 1);
  });
  protected readonly pagedRows = computed(() => {
    const size = this.currentPageSize();
    const start = this.currentPageIndex() * size;
    return this.rows().slice(start, start + size);
  });
  protected readonly columnKeys = computed(() =>
    this.columns().map((column) => column.key),
  );
  protected readonly displayColumnKeys = computed(() =>
    this.hasAction()
      ? [...this.columnKeys(), this.actionColumnKey]
      : this.columnKeys(),
  );

  protected cellValue(row: object, column: DataTableColumn): string {
    const value = (row as Record<string, unknown>)[column.key];
    if (column.formatter) {
      return column.formatter(value);
    }
    return value === null || value === undefined ? '' : String(value);
  }

  protected onRowAction(row: object): void {
    this.rowAction.emit(row);
  }

  protected onPage(event: PageEvent): void {
    this.pageIndexState.set(event.pageIndex);
    this.selectedPageSize.set(event.pageSize);
  }
}
