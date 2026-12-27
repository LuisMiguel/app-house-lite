import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslocoPipe, TranslocoService } from '@jsverse/transloco';
import type { Observable } from 'rxjs';

import type { AccessLogResponse } from '../../core/api/generated/models/access-log-response';
import type { AuditLogResponse } from '../../core/api/generated/models/audit-log-response';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { AuditDetailDialogComponent } from './audit-detail-dialog.component';
import { accessTypeKey, auditActionKey, entityTypeKey } from './audit-catalog';
import { LogsApiService } from './logs-api.service';
import { LogsFiltersComponent } from './logs-filters.component';
import {
  applyFilters,
  clearFilters,
  DEFAULT_LOGS_QUERY,
  PAGE_SIZE_OPTIONS,
  parseLogsQuery,
  serializeLogsQuery,
  switchTab,
  type LogsFilters,
  type LogsQuery,
  type LogsTab,
} from './logs-query';

const ACCESS_COLUMNS = ['occurredAt', 'email', 'type', 'ip', 'userAgent'] as const;
const AUDIT_COLUMNS = [
  'occurredAt',
  'actor',
  'action',
  'entityType',
  'entityId',
  'actions',
] as const;

const DATE_TIME_FORMAT: Intl.DateTimeFormatOptions = {
  dateStyle: 'medium',
  timeStyle: 'medium',
};

interface PageLike<T> {
  readonly content?: readonly (T | null | undefined)[];
  readonly totalElements?: number;
}

function resolveTotal(totalElements: number | undefined, fallback: number): number {
  return typeof totalElements === 'number' &&
    Number.isFinite(totalElements) &&
    totalElements >= 0
    ? totalElements
    : fallback;
}

@Component({
  selector: 'app-logs-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    LogsFiltersComponent,
    MatButtonModule,
    MatPaginatorModule,
    MatTableModule,
    MatTabsModule,
    PageHeaderComponent,
    TranslocoPipe,
  ],
  template: `
    <section class="app-logs-page">
      <app-page-header titleKey="logs.title" subtitleKey="logs.subtitle" />

      <app-logs-filters
        [query]="query()"
        (applyFilters)="onApplyFilters($event)"
        (clearFilters)="onClearFilters()"
      />

      <mat-tab-group
        class="app-logs-page__tabs"
        [selectedIndex]="selectedIndex()"
        (selectedIndexChange)="onTabChange($event)"
        [attr.aria-label]="'logs.tabs.label' | transloco"
      >
        <mat-tab [label]="'logs.tabs.access' | transloco">
          <ng-template matTabContent>
            @if (loading()) {
              <app-loading-state />
            } @else if (errorKey(); as error) {
              <app-error-state [messageKey]="error" (retry)="retry()" />
            } @else if (accessRows().length === 0) {
              <app-empty-state messageKey="logs.access.empty" />
            } @else {
              @if (viewport.isDesktop()) {
                <div class="app-logs-page__table-wrapper">
                  <table
                    mat-table
                    class="app-logs-page__table"
                    [dataSource]="accessRows()"
                    [attr.aria-label]="'logs.access.tableLabel' | transloco"
                  >
                    <ng-container matColumnDef="occurredAt">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.occurredAt' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        @if (row.occurredAt) {
                          {{ row.occurredAt | localizedDate: dateTimeFormat }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="email">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.email' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row" class="app-logs-page__cell--wrap">
                        @if (row.email) {
                          {{ row.email }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="type">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.type' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        @if (typeKey(row.type); as key) {
                          {{ key | transloco }}
                        } @else if (row.type) {
                          {{ row.type }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="ip">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.ip' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row" class="app-logs-page__cell--wrap">
                        @if (row.ip) {
                          {{ row.ip }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="userAgent">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.userAgent' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row" class="app-logs-page__cell--wrap">
                        @if (row.userAgent) {
                          {{ row.userAgent }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <tr mat-header-row *matHeaderRowDef="accessColumns"></tr>
                    <tr mat-row *matRowDef="let row; columns: accessColumns"></tr>
                  </table>
                </div>
              } @else {
                <ul
                  class="app-logs-page__cards"
                  [attr.aria-label]="'logs.access.cardsLabel' | transloco"
                >
                  @for (row of accessRows(); track row.id ?? $index) {
                    <li class="app-logs-page__card">
                      <dl class="app-logs-page__card-list">
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.occurredAt' | transloco }}</dt>
                          <dd>
                            @if (row.occurredAt) {
                              {{ row.occurredAt | localizedDate: dateTimeFormat }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.email' | transloco }}</dt>
                          <dd>
                            @if (row.email) {
                              {{ row.email }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.type' | transloco }}</dt>
                          <dd>
                            @if (typeKey(row.type); as key) {
                              {{ key | transloco }}
                            } @else if (row.type) {
                              {{ row.type }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.ip' | transloco }}</dt>
                          <dd>
                            @if (row.ip) {
                              {{ row.ip }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.userAgent' | transloco }}</dt>
                          <dd>
                            @if (row.userAgent) {
                              {{ row.userAgent }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                      </dl>
                    </li>
                  }
                </ul>
              }

              <mat-paginator
                class="app-logs-page__paginator"
                [length]="totalElements()"
                [pageIndex]="query().page"
                [pageSize]="query().size"
                [pageSizeOptions]="pageSizeOptions"
                [attr.aria-label]="'logs.pagination.label' | transloco"
                (page)="onPage($event)"
              />
            }
          </ng-template>
        </mat-tab>

        <mat-tab [label]="'logs.tabs.audit' | transloco">
          <ng-template matTabContent>
            @if (loading()) {
              <app-loading-state />
            } @else if (errorKey(); as error) {
              <app-error-state [messageKey]="error" (retry)="retry()" />
            } @else if (auditRows().length === 0) {
              <app-empty-state messageKey="logs.audit.empty" />
            } @else {
              @if (viewport.isDesktop()) {
                <div class="app-logs-page__table-wrapper">
                  <table
                    mat-table
                    class="app-logs-page__table"
                    [dataSource]="auditRows()"
                    [attr.aria-label]="'logs.audit.tableLabel' | transloco"
                  >
                    <ng-container matColumnDef="occurredAt">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.occurredAt' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        @if (row.occurredAt) {
                          {{ row.occurredAt | localizedDate: dateTimeFormat }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="actor">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.actor' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        @if (row.actorId !== undefined && row.actorId !== null) {
                          {{ row.actorId }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="action">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.action' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        @if (actionKey(row.action); as key) {
                          {{ key | transloco }}
                        } @else if (row.action) {
                          <span
                            class="app-logs-page__unknown-action"
                            [attr.aria-label]="
                              ('logs.audit.unknownActionLabel' | transloco) + ': ' + row.action
                            "
                          >
                            {{ row.action }}
                          </span>
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="entityType">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.entityType' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        @if (entityKey(row.entityType); as key) {
                          {{ key | transloco }}
                        } @else if (row.entityType) {
                          {{ row.entityType }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="entityId">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.entityId' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        @if (row.entityId !== undefined && row.entityId !== null) {
                          {{ row.entityId }}
                        } @else {
                          {{ 'logs.values.empty' | transloco }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="actions">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'logs.columns.actions' | transloco }}
                      </th>
                      <td mat-cell *matCellDef="let row">
                        <button
                          mat-button
                          type="button"
                          [attr.aria-label]="
                            'logs.audit.viewDetailAria'
                              | transloco: { action: actionText(row.action) }
                          "
                          (click)="openAuditDetail(row)"
                        >
                          {{ 'logs.audit.viewDetail' | transloco }}
                        </button>
                      </td>
                    </ng-container>
                    <tr mat-header-row *matHeaderRowDef="auditColumns"></tr>
                    <tr mat-row *matRowDef="let row; columns: auditColumns"></tr>
                  </table>
                </div>
              } @else {
                <ul
                  class="app-logs-page__cards"
                  [attr.aria-label]="'logs.audit.cardsLabel' | transloco"
                >
                  @for (row of auditRows(); track row.id ?? $index) {
                    <li class="app-logs-page__card">
                      <dl class="app-logs-page__card-list">
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.occurredAt' | transloco }}</dt>
                          <dd>
                            @if (row.occurredAt) {
                              {{ row.occurredAt | localizedDate: dateTimeFormat }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.actor' | transloco }}</dt>
                          <dd>
                            @if (row.actorId !== undefined && row.actorId !== null) {
                              {{ row.actorId }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.action' | transloco }}</dt>
                          <dd>
                            @if (actionKey(row.action); as key) {
                              {{ key | transloco }}
                            } @else if (row.action) {
                              <span
                                class="app-logs-page__unknown-action"
                                [attr.aria-label]="
                                  ('logs.audit.unknownActionLabel' | transloco) + ': ' + row.action
                                "
                              >
                                {{ row.action }}
                              </span>
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.entityType' | transloco }}</dt>
                          <dd>
                            @if (entityKey(row.entityType); as key) {
                              {{ key | transloco }}
                            } @else if (row.entityType) {
                              {{ row.entityType }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                        <div class="app-logs-page__card-item">
                          <dt>{{ 'logs.columns.entityId' | transloco }}</dt>
                          <dd>
                            @if (row.entityId !== undefined && row.entityId !== null) {
                              {{ row.entityId }}
                            } @else {
                              {{ 'logs.values.empty' | transloco }}
                            }
                          </dd>
                        </div>
                      </dl>
                      <button
                        mat-button
                        type="button"
                        [attr.aria-label]="
                          'logs.audit.viewDetailAria'
                            | transloco: { action: actionText(row.action) }
                        "
                        (click)="openAuditDetail(row)"
                      >
                        {{ 'logs.audit.viewDetail' | transloco }}
                      </button>
                    </li>
                  }
                </ul>
              }

              <mat-paginator
                class="app-logs-page__paginator"
                [length]="totalElements()"
                [pageIndex]="query().page"
                [pageSize]="query().size"
                [pageSizeOptions]="pageSizeOptions"
                [attr.aria-label]="'logs.pagination.label' | transloco"
                (page)="onPage($event)"
              />
            }
          </ng-template>
        </mat-tab>
      </mat-tab-group>
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-logs-page {
      min-width: 0;
    }

    .app-logs-page__table-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-logs-page__table {
      width: 100%;
    }

    .app-logs-page__cell--wrap {
      overflow-wrap: anywhere;
    }

    .app-logs-page__unknown-action {
      display: inline-block;
      max-width: 100%;
      padding: 0.125rem 0.375rem;
      border: 1px solid var(--mat-sys-outline);
      border-radius: 0.25rem;
      background-color: var(--mat-sys-surface-container);
      font-family: monospace;
      overflow-wrap: anywhere;
    }

    .app-logs-page__cards {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-logs-page__card {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
      padding: 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-logs-page__card-list {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin: 0;
    }

    .app-logs-page__card-item {
      min-width: 0;
    }

    .app-logs-page__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-logs-page__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-logs-page__paginator {
      margin-top: 0.75rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LogsPageComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly logsApi = inject(LogsApiService);
  private readonly dialog = inject(MatDialog);
  private readonly transloco = inject(TranslocoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly viewport = inject(ViewportService);
  protected readonly accessColumns = ACCESS_COLUMNS;
  protected readonly auditColumns = AUDIT_COLUMNS;
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly dateTimeFormat = DATE_TIME_FORMAT;
  protected readonly typeKey = accessTypeKey;
  protected readonly actionKey = auditActionKey;
  protected readonly entityKey = entityTypeKey;

  protected readonly query = signal<LogsQuery>(DEFAULT_LOGS_QUERY);
  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly accessRows = signal<readonly AccessLogResponse[]>([]);
  protected readonly auditRows = signal<readonly AuditLogResponse[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly selectedIndex = computed(() => (this.query().tab === 'audit' ? 1 : 0));

  private requestGeneration = 0;

  ngOnInit(): void {
    this.route.queryParamMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const query = parseLogsQuery(params);
        this.query.set(query);
        this.load(query);
      });
  }

  protected onApplyFilters(filters: LogsFilters): void {
    this.updateQuery(applyFilters(this.query(), filters));
  }

  protected onClearFilters(): void {
    this.updateQuery(clearFilters(this.query()));
  }

  protected onTabChange(index: number): void {
    const tab: LogsTab = index === 1 ? 'audit' : 'access';
    if (tab === this.query().tab) {
      return;
    }
    this.updateQuery(switchTab(this.query(), tab));
  }

  protected onPage(event: PageEvent): void {
    const query = this.query();
    if (event.pageSize !== query.size) {
      this.updateQuery({ ...query, page: 0, size: event.pageSize });
      return;
    }
    if (event.pageIndex !== query.page) {
      this.updateQuery({ ...query, page: event.pageIndex });
    }
  }

  protected retry(): void {
    this.load(this.query());
  }

  protected openAuditDetail(entry: AuditLogResponse): void {
    this.dialog.open<AuditDetailDialogComponent, AuditLogResponse>(AuditDetailDialogComponent, {
      data: entry,
      width: 'min(48rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
  }

  protected actionText(action: string | undefined): string {
    if (typeof action !== 'string' || action.length === 0) {
      return this.transloco.translate('logs.values.empty');
    }
    const key = auditActionKey(action);
    return key === null ? action : this.transloco.translate(key);
  }

  private updateQuery(next: LogsQuery): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: serializeLogsQuery(next),
    });
  }

  private load(query: LogsQuery): void {
    const generation = ++this.requestGeneration;
    this.loading.set(true);
    this.errorKey.set(null);
    this.accessRows.set([]);
    this.auditRows.set([]);
    this.totalElements.set(0);

    if (query.tab === 'access') {
      this.loadTab<AccessLogResponse>(
        generation,
        'access',
        this.logsApi.access({
          userId: query.userId,
          type: query.type,
          from: query.from,
          to: query.to,
          page: query.page,
          size: query.size,
        }),
        (rows, total) => {
          this.accessRows.set(rows);
          this.totalElements.set(total);
        },
      );
    } else {
      this.loadTab<AuditLogResponse>(
        generation,
        'audit',
        this.logsApi.audit({
          userId: query.userId,
          action: query.action,
          from: query.from,
          to: query.to,
          page: query.page,
          size: query.size,
        }),
        (rows, total) => {
          this.auditRows.set(rows);
          this.totalElements.set(total);
        },
      );
    }
  }

  private loadTab<T>(
    generation: number,
    tab: LogsTab,
    request$: Observable<PageLike<T>>,
    applyRows: (rows: readonly T[], total: number) => void,
  ): void {
    request$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (page) => {
        if (generation !== this.requestGeneration) {
          return;
        }
        const rows = (page.content ?? []).filter(
          (entry): entry is T => entry !== null && entry !== undefined,
        );
        applyRows(rows, resolveTotal(page.totalElements, rows.length));
        this.loading.set(false);
      },
      error: () => {
        if (generation !== this.requestGeneration) {
          return;
        }
        this.accessRows.set([]);
        this.auditRows.set([]);
        this.totalElements.set(0);
        this.errorKey.set(
          tab === 'access' ? 'logs.access.loadError' : 'logs.audit.loadError',
        );
        this.loading.set(false);
      },
    });
  }
}
