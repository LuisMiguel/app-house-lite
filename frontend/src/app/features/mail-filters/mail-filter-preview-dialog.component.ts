import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import {
  MAT_DIALOG_DATA,
  MatDialogConfig,
  MatDialogModule,
  MatDialogRef,
} from '@angular/material/dialog';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { TranslocoPipe } from '@jsverse/transloco';

import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import {
  DEFAULT_MAIL_FILTER_PAGE_SIZE,
  MAIL_FILTER_PAGE_SIZE_OPTIONS,
  normalizeMailFilterMatches,
  type MailFilterMatchMessage,
} from './mail-filter';
import { MailFiltersApiService } from './mail-filters-api.service';

export interface MailFilterPreviewDialogData {
  readonly filterId: number;
  readonly filterName: string;
}

export const MAIL_FILTER_PREVIEW_DIALOG_WIDTH = 'min(56rem, 95vw)';

export function mailFilterPreviewDialogConfig(
  data: MailFilterPreviewDialogData,
): MatDialogConfig<MailFilterPreviewDialogData> {
  return {
    data,
    width: MAIL_FILTER_PREVIEW_DIALOG_WIDTH,
    maxWidth: '95vw',
    autoFocus: 'dialog',
    restoreFocus: true,
  };
}

const DISPLAYED_COLUMNS = ['sender', 'subject', 'receivedAt', 'attachments'] as const;

const DATE_TIME_FORMAT: Intl.DateTimeFormatOptions = {
  dateStyle: 'medium',
  timeStyle: 'medium',
};

function resolveTotal(totalElements: number | undefined, fallback: number): number {
  return typeof totalElements === 'number' &&
    Number.isFinite(totalElements) &&
    totalElements >= 0
    ? totalElements
    : fallback;
}

@Component({
  selector: 'app-mail-filter-preview-dialog',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    MatButtonModule,
    MatDialogModule,
    MatPaginatorModule,
    MatTableModule,
    TranslocoPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>{{ 'mailFilters.preview.title' | transloco }}</h2>
    <mat-dialog-content class="app-mail-filter-preview" tabindex="0">
      <p class="app-mail-filter-preview__name">{{ data.filterName }}</p>

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="load()" />
      } @else if (matches().length === 0) {
        <app-empty-state messageKey="mailFilters.preview.empty" />
      } @else {
        @if (viewport.isDesktop()) {
          <div class="app-mail-filter-preview__table-wrapper">
            <table
              mat-table
              class="app-mail-filter-preview__table"
              [dataSource]="matches()"
              [attr.aria-label]="'mailFilters.preview.tableLabel' | transloco"
            >
              <ng-container matColumnDef="sender">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.preview.sender' | transloco }}
                </th>
                <td
                  mat-cell
                  *matCellDef="let message"
                  class="app-mail-filter-preview__cell--wrap"
                >
                  @if (message.sender) {
                    {{ message.sender }}
                  } @else {
                    {{ 'mailFilters.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="subject">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.preview.subject' | transloco }}
                </th>
                <td
                  mat-cell
                  *matCellDef="let message"
                  class="app-mail-filter-preview__cell--wrap"
                >
                  @if (message.subject) {
                    {{ message.subject }}
                  } @else {
                    {{ 'mailFilters.preview.noSubject' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="receivedAt">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.preview.receivedAt' | transloco }}
                </th>
                <td mat-cell *matCellDef="let message">
                  @if (message.receivedAt) {
                    {{ message.receivedAt | localizedDate: dateTimeFormat }}
                  } @else {
                    {{ 'mailFilters.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="attachments">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.preview.attachments' | transloco }}
                </th>
                <td mat-cell *matCellDef="let message">
                  {{
                    (message.hasAttachments
                      ? 'mailFilters.preview.withAttachments'
                      : 'mailFilters.preview.withoutAttachments'
                    ) | transloco
                  }}
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
              <tr mat-row *matRowDef="let row; columns: displayedColumns"></tr>
            </table>
          </div>
        } @else {
          <ul
            class="app-mail-filter-preview__cards"
            [attr.aria-label]="'mailFilters.preview.cardsLabel' | transloco"
          >
            @for (message of matches(); track message.id) {
              <li class="app-mail-filter-preview__card">
                <dl class="app-mail-filter-preview__card-list">
                  <div class="app-mail-filter-preview__card-item">
                    <dt>{{ 'mailFilters.preview.sender' | transloco }}</dt>
                    <dd>
                      @if (message.sender) {
                        {{ message.sender }}
                      } @else {
                        {{ 'mailFilters.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-mail-filter-preview__card-item">
                    <dt>{{ 'mailFilters.preview.subject' | transloco }}</dt>
                    <dd>
                      @if (message.subject) {
                        {{ message.subject }}
                      } @else {
                        {{ 'mailFilters.preview.noSubject' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-mail-filter-preview__card-item">
                    <dt>{{ 'mailFilters.preview.receivedAt' | transloco }}</dt>
                    <dd>
                      @if (message.receivedAt) {
                        {{ message.receivedAt | localizedDate: dateTimeFormat }}
                      } @else {
                        {{ 'mailFilters.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-mail-filter-preview__card-item">
                    <dt>{{ 'mailFilters.preview.attachments' | transloco }}</dt>
                    <dd>
                      {{
                        (message.hasAttachments
                          ? 'mailFilters.preview.withAttachments'
                          : 'mailFilters.preview.withoutAttachments'
                        ) | transloco
                      }}
                    </dd>
                  </div>
                </dl>
              </li>
            }
          </ul>
        }

        <mat-paginator
          class="app-mail-filter-preview__paginator"
          [length]="total()"
          [pageIndex]="page()"
          [pageSize]="size()"
          [pageSizeOptions]="pageSizeOptions"
          [attr.aria-label]="'mailFilters.preview.pagination.label' | transloco"
          (page)="onPage($event)"
        />
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="close()">
        {{ 'mailFilters.preview.close' | transloco }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-mail-filter-preview {
      min-width: 0;
      overflow-x: auto;
    }

    .app-mail-filter-preview__name {
      margin: 0 0 0.75rem;
      font-weight: 600;
      overflow-wrap: anywhere;
    }

    .app-mail-filter-preview__table-wrapper {
      min-width: 0;
      overflow-x: auto;
    }

    .app-mail-filter-preview__table {
      width: 100%;
    }

    .app-mail-filter-preview__cell--wrap {
      overflow-wrap: anywhere;
    }

    .app-mail-filter-preview__cards {
      display: grid;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-mail-filter-preview__card {
      min-width: 0;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-mail-filter-preview__card-list {
      display: grid;
      gap: 0.5rem;
      margin: 0;
    }

    .app-mail-filter-preview__card-item {
      min-width: 0;
    }

    .app-mail-filter-preview__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-mail-filter-preview__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-filter-preview__paginator {
      margin-top: 0.5rem;
      overflow-x: auto;
    }
  `,
})
export class MailFilterPreviewDialogComponent implements OnInit {
  private readonly dialogRef = inject<MatDialogRef<MailFilterPreviewDialogComponent>>(MatDialogRef);
  private readonly api = inject(MailFiltersApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly data = inject<MailFilterPreviewDialogData>(MAT_DIALOG_DATA);
  protected readonly viewport = inject(ViewportService);
  protected readonly displayedColumns = DISPLAYED_COLUMNS;
  protected readonly pageSizeOptions = MAIL_FILTER_PAGE_SIZE_OPTIONS;
  protected readonly dateTimeFormat = DATE_TIME_FORMAT;

  protected readonly page = signal(0);
  protected readonly size = signal(DEFAULT_MAIL_FILTER_PAGE_SIZE);
  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly matches = signal<readonly MailFilterMatchMessage[]>([]);
  protected readonly total = signal(0);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    this.api
      .matches(this.data.filterId, this.page(), this.size())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          const items = normalizeMailFilterMatches(response.content);
          this.matches.set(items);
          this.total.set(resolveTotal(response.totalElements, this.page() * this.size() + items.length));
          this.loading.set(false);
        },
        error: (error: unknown) => {
          if (shouldCloseDialogOnError(error)) {
            this.loading.set(false);
            this.errorKey.set(null);
            this.dialogRef.close();
            return;
          }
          this.loading.set(false);
          this.errorKey.set('mailFilters.preview.loadError');
        },
      });
  }

  protected onPage(event: PageEvent): void {
    if (event.pageSize !== this.size()) {
      this.size.set(event.pageSize);
      this.page.set(0);
      this.load();
      return;
    }
    if (event.pageIndex !== this.page()) {
      this.page.set(event.pageIndex);
      this.load();
    }
  }

  protected close(): void {
    this.dialogRef.close();
  }
}
