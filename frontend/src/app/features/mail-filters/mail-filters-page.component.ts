import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule, type MatSlideToggleChange } from '@angular/material/slide-toggle';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { TranslocoPipe, TranslocoService } from '@jsverse/transloco';
import { catchError, finalize, of } from 'rxjs';

import { AccessService } from '../../core/access.service';
import { NotificationService } from '../../core/errors/notification.service';
import { ViewportService } from '../../core/layout/viewport.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import {
  DEFAULT_MAIL_FILTER_PAGE_SIZE,
  MAIL_FILTER_PAGE_SIZE_OPTIONS,
  type MailFilter,
  type MailFilterAccountOption,
  hasHistory,
  mailFilterExecutionsUrl,
  mailFilterProcessorKey,
  mailFilterStatusKey,
  mailFilterStatusTone,
  mailFilterVersionKey,
  normalizeMailFilterAccountOptions,
  normalizeMailFilters,
  normalizeMailFilterSummary,
  periodicityLabel,
} from './mail-filter';
import {
  MailFilterFormDialogComponent,
  type MailFilterFormDialogData,
  mailFilterFormDialogConfig,
} from './mail-filter-form-dialog.component';
import {
  MailFilterPreviewDialogComponent,
  mailFilterPreviewDialogConfig,
} from './mail-filter-preview-dialog.component';
import { MailFiltersApiService } from './mail-filters-api.service';

const DISPLAYED_COLUMNS = [
  'name',
  'account',
  'group',
  'processor',
  'periodicity',
  'status',
  'actions',
] as const;

type StatusFilter = 'all' | 'active' | 'inactive';

function toStatusFilter(value: unknown): StatusFilter {
  return value === 'active' || value === 'inactive' ? value : 'all';
}

function resolveTotal(totalElements: number | undefined, fallback: number): number {
  return typeof totalElements === 'number' &&
    Number.isFinite(totalElements) &&
    totalElements >= 0
    ? totalElements
    : fallback;
}

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

@Component({
  selector: 'app-mail-filters-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    MatButtonModule,
    MatFormFieldModule,
    MatPaginatorModule,
    MatSelectModule,
    MatSlideToggleModule,
    MatTableModule,
    PageHeaderComponent,
    RouterLink,
    TranslocoPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="app-mail-filters-page">
      <app-page-header titleKey="mailFilters.title" subtitleKey="mailFilters.subtitle">
        @if (canWrite()) {
          <button mat-flat-button type="button" (click)="createFilter()">
            {{ 'mailFilters.actions.create' | transloco }}
          </button>
        }
      </app-page-header>

      @if (!canWrite()) {
        <p class="app-mail-filters-page__readonly" role="status">
          {{ 'mailFilters.readOnly' | transloco }}
        </p>
      }

      <div
        class="app-mail-filters-page__filters"
        role="group"
        [attr.aria-label]="'mailFilters.filters.label' | transloco"
      >
        <mat-form-field appearance="outline" class="app-mail-filters-page__filter">
          <mat-label>{{ 'mailFilters.filters.account' | transloco }}</mat-label>
          <mat-select
            [value]="accountFilterId()"
            [attr.aria-label]="'mailFilters.filters.accountAria' | transloco"
            (selectionChange)="onAccountFilterChange($event.value)"
          >
            <mat-option [value]="null">{{ 'mailFilters.filters.allAccounts' | transloco }}</mat-option>
            @for (account of accounts(); track account.id) {
              <mat-option [value]="account.id">{{ accountOptionLabel(account) }}</mat-option>
            }
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline" class="app-mail-filters-page__filter">
          <mat-label>{{ 'mailFilters.filters.status' | transloco }}</mat-label>
          <mat-select
            [value]="statusFilter()"
            [attr.aria-label]="'mailFilters.filters.statusAria' | transloco"
            (selectionChange)="onStatusFilterChange($event.value)"
          >
            <mat-option value="all">{{ 'mailFilters.filters.allStatuses' | transloco }}</mat-option>
            <mat-option value="active">{{ 'mailFilters.filters.active' | transloco }}</mat-option>
            <mat-option value="inactive">{{ 'mailFilters.filters.inactive' | transloco }}</mat-option>
          </mat-select>
        </mat-form-field>
      </div>

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="loadFilters()" />
      } @else if (rows().length === 0) {
        <app-empty-state
          [messageKey]="hasActiveFilters() ? 'mailFilters.table.emptyFiltered' : 'mailFilters.table.empty'"
        />
      } @else {
        @if (viewport.isDesktop()) {
          <div class="app-mail-filters-page__table-wrapper">
            <table
              mat-table
              class="app-mail-filters-page__table"
              [dataSource]="rows()"
              [attr.aria-label]="'mailFilters.table.label' | transloco"
            >
              <ng-container matColumnDef="name">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.table.name' | transloco }}
                </th>
                <td mat-cell *matCellDef="let filter" class="app-mail-filters-page__cell--wrap">
                  {{ filterName(filter) }}
                </td>
              </ng-container>
              <ng-container matColumnDef="account">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.table.account' | transloco }}
                </th>
                <td mat-cell *matCellDef="let filter" class="app-mail-filters-page__cell--wrap">
                  {{ accountLabel(filter) }}
                </td>
              </ng-container>
              <ng-container matColumnDef="group">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.table.group' | transloco }}
                </th>
                <td mat-cell *matCellDef="let filter" class="app-mail-filters-page__cell--wrap">
                  {{ groupLabel(filter) }}
                </td>
              </ng-container>
              <ng-container matColumnDef="processor">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.table.processor' | transloco }}
                </th>
                <td mat-cell *matCellDef="let filter" class="app-mail-filters-page__cell--wrap">
                  {{ processorLabel(filter) }}
                </td>
              </ng-container>
              <ng-container matColumnDef="periodicity">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.table.periodicity' | transloco }}
                </th>
                <td mat-cell *matCellDef="let filter" class="app-mail-filters-page__cell--wrap">
                  {{ periodicityText(filter) }}
                </td>
              </ng-container>
              <ng-container matColumnDef="status">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.table.status' | transloco }}
                </th>
                <td mat-cell *matCellDef="let filter">
                  <div class="app-mail-filters-page__status">
                    <span class="app-mail-filter-status" [class]="statusClass(filter.active)">
                      {{ statusKey(filter.active) | transloco }}
                    </span>
                    @if (canWrite()) {
                      <mat-slide-toggle
                        [checked]="filter.active"
                        [disabled]="togglingId() === filter.id"
                        [aria-label]="
                          'mailFilters.actions.toggleAria'
                            | transloco: { name: filterLabel(filter) }
                        "
                        (change)="onToggle(filter, $event)"
                      />
                    }
                  </div>
                </td>
              </ng-container>
              <ng-container matColumnDef="actions">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailFilters.table.actions' | transloco }}
                </th>
                <td mat-cell *matCellDef="let filter">
                  <div class="app-mail-filters-page__actions">
                    <button
                      mat-button
                      type="button"
                      (click)="openPreview(filter)"
                      [attr.aria-label]="
                        'mailFilters.actions.previewAria' | transloco: { name: filterLabel(filter) }
                      "
                    >
                      {{ 'mailFilters.actions.preview' | transloco }}
                    </button>
                    <a
                      mat-button
                      [routerLink]="executionsUrl(filter.id)"
                      [attr.aria-label]="
                        'mailFilters.actions.executionsAria'
                          | transloco: { name: filterLabel(filter) }
                      "
                    >
                      {{ 'mailFilters.actions.executions' | transloco }}
                    </a>
                    @if (canWrite()) {
                      <button
                        mat-button
                        type="button"
                        (click)="editFilter(filter)"
                        [attr.aria-label]="
                          'mailFilters.actions.editAria' | transloco: { name: filterLabel(filter) }
                        "
                      >
                        {{ 'mailFilters.actions.edit' | transloco }}
                      </button>
                      <button
                        mat-button
                        type="button"
                        (click)="deleteFilter(filter)"
                        [attr.aria-label]="
                          'mailFilters.actions.deleteAria'
                            | transloco: { name: filterLabel(filter) }
                        "
                      >
                        {{ 'mailFilters.actions.delete' | transloco }}
                      </button>
                    }
                  </div>
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
              <tr mat-row *matRowDef="let filter; columns: displayedColumns"></tr>
            </table>
          </div>
        } @else {
          <ul
            class="app-mail-filters-page__cards"
            [attr.aria-label]="'mailFilters.cards.label' | transloco"
          >
            @for (filter of rows(); track filter.id) {
              <li class="app-mail-filters-page__card">
                <dl class="app-mail-filters-page__card-list">
                  <div class="app-mail-filters-page__card-item">
                    <dt>{{ 'mailFilters.table.name' | transloco }}</dt>
                    <dd>{{ filterName(filter) }}</dd>
                  </div>
                  <div class="app-mail-filters-page__card-item">
                    <dt>{{ 'mailFilters.table.account' | transloco }}</dt>
                    <dd>{{ accountLabel(filter) }}</dd>
                  </div>
                  <div class="app-mail-filters-page__card-item">
                    <dt>{{ 'mailFilters.table.group' | transloco }}</dt>
                    <dd>{{ groupLabel(filter) }}</dd>
                  </div>
                  <div class="app-mail-filters-page__card-item">
                    <dt>{{ 'mailFilters.table.processor' | transloco }}</dt>
                    <dd>{{ processorLabel(filter) }}</dd>
                  </div>
                  <div class="app-mail-filters-page__card-item">
                    <dt>{{ 'mailFilters.table.periodicity' | transloco }}</dt>
                    <dd>{{ periodicityText(filter) }}</dd>
                  </div>
                  <div class="app-mail-filters-page__card-item">
                    <dt>{{ 'mailFilters.table.status' | transloco }}</dt>
                    <dd>
                      <div class="app-mail-filters-page__status">
                        <span class="app-mail-filter-status" [class]="statusClass(filter.active)">
                          {{ statusKey(filter.active) | transloco }}
                        </span>
                        @if (canWrite()) {
                          <mat-slide-toggle
                            [checked]="filter.active"
                            [disabled]="togglingId() === filter.id"
                            [aria-label]="
                              'mailFilters.actions.toggleAria'
                                | transloco: { name: filterLabel(filter) }
                            "
                            (change)="onToggle(filter, $event)"
                          />
                        }
                      </div>
                    </dd>
                  </div>
                </dl>
                <div class="app-mail-filters-page__actions">
                  <button
                    mat-button
                    type="button"
                    (click)="openPreview(filter)"
                    [attr.aria-label]="
                      'mailFilters.actions.previewAria' | transloco: { name: filterLabel(filter) }
                    "
                  >
                    {{ 'mailFilters.actions.preview' | transloco }}
                  </button>
                  <a
                    mat-button
                    [routerLink]="executionsUrl(filter.id)"
                    [attr.aria-label]="
                      'mailFilters.actions.executionsAria'
                        | transloco: { name: filterLabel(filter) }
                    "
                  >
                    {{ 'mailFilters.actions.executions' | transloco }}
                  </a>
                  @if (canWrite()) {
                    <button
                      mat-button
                      type="button"
                      (click)="editFilter(filter)"
                      [attr.aria-label]="
                        'mailFilters.actions.editAria' | transloco: { name: filterLabel(filter) }
                      "
                    >
                      {{ 'mailFilters.actions.edit' | transloco }}
                    </button>
                    <button
                      mat-button
                      type="button"
                      (click)="deleteFilter(filter)"
                      [attr.aria-label]="
                        'mailFilters.actions.deleteAria'
                          | transloco: { name: filterLabel(filter) }
                      "
                    >
                      {{ 'mailFilters.actions.delete' | transloco }}
                    </button>
                  }
                </div>
              </li>
            }
          </ul>
        }

        <mat-paginator
          class="app-mail-filters-page__paginator"
          [length]="totalElements()"
          [pageIndex]="pageIndex()"
          [pageSize]="pageSize()"
          [pageSizeOptions]="pageSizeOptions"
          [attr.aria-label]="'mailFilters.pagination.label' | transloco"
          (page)="onPage($event)"
        />
      }
    </section>
  `,
  styles: `
    .app-mail-filters-page {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .app-mail-filters-page__readonly {
      margin: 0 0 1rem;
      padding: 0.5rem 0.75rem;
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-high);
      overflow-wrap: anywhere;
    }

    .app-mail-filters-page__filters {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      margin-bottom: 0.75rem;
      min-width: 0;
    }

    .app-mail-filters-page__filter {
      flex: 1 1 12rem;
      min-width: 0;
    }

    .app-mail-filters-page__table-wrapper {
      min-width: 0;
      overflow-x: auto;
    }

    .app-mail-filters-page__table {
      width: 100%;
    }

    .app-mail-filters-page__cell--wrap {
      overflow-wrap: anywhere;
    }

    .app-mail-filters-page__status {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 0.25rem;
      min-width: 0;
    }

    .app-mail-filter-status {
      display: inline-flex;
      align-items: center;
      align-self: flex-start;
      padding: 0.125rem 0.5rem;
      border-radius: 999px;
      font-size: 0.75rem;
      font-weight: 600;
      line-height: 1.25rem;
      white-space: nowrap;
    }

    .app-mail-filter-status--success {
      background-color: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }

    .app-mail-filter-status--muted {
      background-color: var(--mat-sys-surface-container-highest);
      color: var(--mat-sys-on-surface);
      border: 1px solid var(--mat-sys-outline);
    }

    .app-mail-filters-page__actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.25rem;
      min-width: 0;
    }

    .app-mail-filters-page__cards {
      display: grid;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-mail-filters-page__card {
      min-width: 0;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-mail-filters-page__card-list {
      display: grid;
      gap: 0.5rem;
      margin: 0;
    }

    .app-mail-filters-page__card-item {
      min-width: 0;
    }

    .app-mail-filters-page__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-mail-filters-page__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-filters-page__paginator {
      margin-top: 0.75rem;
      overflow-x: auto;
    }
  `,
})
export class MailFiltersPageComponent implements OnInit {
  private readonly api = inject(MailFiltersApiService);
  private readonly dialog = inject(MatDialog);
  private readonly access = inject(AccessService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly notifications = inject(NotificationService);
  private readonly confirmDialog = inject(ConfirmDialogService);
  private readonly editVersion = inject(EditVersionService);
  private readonly transloco = inject(TranslocoService);

  protected readonly viewport = inject(ViewportService);
  protected readonly displayedColumns = DISPLAYED_COLUMNS;
  protected readonly pageSizeOptions = MAIL_FILTER_PAGE_SIZE_OPTIONS;
  protected readonly statusKey = mailFilterStatusKey;

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly rows = signal<readonly MailFilter[]>([]);
  protected readonly accounts = signal<readonly MailFilterAccountOption[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = signal(DEFAULT_MAIL_FILTER_PAGE_SIZE);
  protected readonly accountFilterId = signal<number | null>(null);
  protected readonly statusFilter = signal<StatusFilter>('all');
  protected readonly togglingId = signal<number | null>(null);
  protected readonly deletingId = signal<number | null>(null);

  protected readonly canWrite = computed(() => this.access.canWrite('mail-filters'));
  protected readonly hasActiveFilters = computed(
    () => this.accountFilterId() !== null || this.statusFilter() !== 'all',
  );

  ngOnInit(): void {
    this.loadAccounts();
    this.loadFilters();
  }

  protected loadAccounts(): void {
    this.api
      .accountOptions()
      .pipe(
        catchError(() => of(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((options) => {
        this.accounts.set(normalizeMailFilterAccountOptions(options ?? []));
      });
  }

  protected loadFilters(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    this.api
      .list({
        page: this.pageIndex(),
        size: this.pageSize(),
        accountId: this.accountFilterId(),
        active: this.statusFilter() === 'all' ? null : this.statusFilter() === 'active',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          const filters = normalizeMailFilters(page.content);
          this.rows.set(filters);
          this.totalElements.set(resolveTotal(page.totalElements, filters.length));
          this.loading.set(false);
        },
        error: () => {
          this.rows.set([]);
          this.totalElements.set(0);
          this.errorKey.set('mailFilters.errors.load');
          this.loading.set(false);
        },
      });
  }

  protected onAccountFilterChange(value: number | null): void {
    this.accountFilterId.set(typeof value === 'number' && Number.isInteger(value) ? value : null);
    this.pageIndex.set(0);
    this.loadFilters();
  }

  protected onStatusFilterChange(value: unknown): void {
    this.statusFilter.set(toStatusFilter(value));
    this.pageIndex.set(0);
    this.loadFilters();
  }

  protected onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.loadFilters();
  }

  protected createFilter(): void {
    if (!this.canWrite()) {
      return;
    }
    const ref = this.dialog.open<MailFilterFormDialogComponent, MailFilterFormDialogData>(
      MailFilterFormDialogComponent,
      mailFilterFormDialogConfig({ mode: 'create' }),
    );
    ref
      ?.afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((saved) => {
        if (saved) {
          this.notifications.showSuccessKey('mailFilters.notifications.created');
          this.loadFilters();
        }
      });
  }

  protected editFilter(filter: MailFilter): void {
    if (!this.canWrite()) {
      return;
    }
    const ref = this.dialog.open<MailFilterFormDialogComponent, MailFilterFormDialogData>(
      MailFilterFormDialogComponent,
      mailFilterFormDialogConfig({ mode: 'edit', filter }),
    );
    ref
      ?.afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((saved) => {
        if (saved) {
          this.notifications.showSuccessKey('mailFilters.notifications.updated');
          this.loadFilters();
        }
      });
  }

  protected openPreview(filter: MailFilter): void {
    this.dialog.open<MailFilterPreviewDialogComponent, { filterId: number; filterName: string }>(
      MailFilterPreviewDialogComponent,
      mailFilterPreviewDialogConfig({
        filterId: filter.id,
        filterName: this.filterLabel(filter),
      }),
    );
  }

  protected onToggle(filter: MailFilter, event: MatSlideToggleChange): void {
    if (!this.canWrite() || this.togglingId() !== null) {
      event.source.checked = filter.active;
      return;
    }
    event.source.checked = filter.active;
    this.togglingId.set(filter.id);
    const request$ = event.checked
      ? this.api.activate(filter.id)
      : this.api.deactivate(filter.id);
    request$
      .pipe(
        finalize(() => this.togglingId.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (saved) => {
          if (isValidVersion(saved.version)) {
            this.editVersion.set(mailFilterVersionKey(filter.id), saved.version);
          }
          this.notifications.showSuccessKey(
            event.checked
              ? 'mailFilters.notifications.activated'
              : 'mailFilters.notifications.deactivated',
          );
          this.loadFilters();
        },
        error: () => {
          event.source.checked = filter.active;
        },
      });
  }

  protected deleteFilter(filter: MailFilter): void {
    if (!this.canWrite() || this.deletingId() !== null) {
      return;
    }
    this.deletingId.set(filter.id);
    this.api
      .summary(filter.id)
      .pipe(
        finalize(() => this.deletingId.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (response) => {
          const summary = normalizeMailFilterSummary(response);
          const messageKey = hasHistory(summary)
            ? 'mailFilters.delete.confirmWithHistory'
            : 'mailFilters.delete.confirmNoHistory';
          this.confirmDelete(filter, messageKey);
        },
        error: (error: unknown) => {
          if (shouldCloseDialogOnError(error)) {
            return;
          }
          this.confirmDelete(filter, 'mailFilters.delete.confirmUnknown');
        },
      });
  }

  protected accountOptionLabel(account: MailFilterAccountOption): string {
    return account.name.length > 0
      ? account.name
      : this.transloco.translate('mailFilters.values.accountFallback', { id: account.id });
  }

  protected filterName(filter: MailFilter): string {
    return filter.name.length > 0
      ? filter.name
      : this.transloco.translate('mailFilters.values.empty');
  }

  protected filterLabel(filter: MailFilter): string {
    return filter.name.length > 0 ? filter.name : String(filter.id);
  }

  protected accountLabel(filter: MailFilter): string {
    const option = this.accountOption(filter.accountId);
    if (option !== null && option.name.length > 0) {
      return option.name;
    }
    if (filter.accountId !== null) {
      return this.transloco.translate('mailFilters.values.accountFallback', {
        id: filter.accountId,
      });
    }
    return this.transloco.translate('mailFilters.values.empty');
  }

  protected groupLabel(filter: MailFilter): string {
    const option = this.accountOption(filter.accountId);
    if (option !== null && option.groupName !== null && option.groupName.length > 0) {
      return option.groupName;
    }
    const groupId = option?.groupId ?? filter.groupId;
    if (groupId !== null) {
      return this.transloco.translate('mailFilters.values.groupFallback', { id: groupId });
    }
    return this.transloco.translate('mailFilters.values.empty');
  }

  protected processorLabel(filter: MailFilter): string {
    if (filter.processorCode.length === 0) {
      return this.transloco.translate('mailFilters.values.empty');
    }
    const key = mailFilterProcessorKey(filter.processorCode);
    return key === null ? filter.processorCode : this.transloco.translate(key);
  }

  protected periodicityText(filter: MailFilter): string {
    const label = periodicityLabel(filter.periodicityMinutes);
    return this.transloco.translate(label.key, { ...label.params });
  }

  protected statusClass(active: boolean): string {
    return `app-mail-filter-status app-mail-filter-status--${mailFilterStatusTone(active)}`;
  }

  protected executionsUrl(id: number): string {
    return mailFilterExecutionsUrl(id);
  }

  private accountOption(accountId: number | null): MailFilterAccountOption | null {
    if (accountId === null) {
      return null;
    }
    return this.accounts().find((account) => account.id === accountId) ?? null;
  }

  private confirmDelete(filter: MailFilter, messageKey: string): void {
    this.confirmDialog
      .confirm({
        titleKey: 'mailFilters.delete.confirmTitle',
        messageKey,
        confirmKey: 'mailFilters.delete.confirm',
        cancelKey: 'mailFilters.delete.cancel',
        confirmTone: 'warn',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (confirmed) {
          this.performDelete(filter);
        }
      });
  }

  private performDelete(filter: MailFilter): void {
    this.api
      .remove(filter.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.editVersion.clear(mailFilterVersionKey(filter.id));
          this.notifications.showSuccessKey('mailFilters.notifications.deleted');
          this.refreshAfterDelete();
        },
        error: () => {
          // Centralized error interceptor handles the failure.
        },
      });
  }

  private refreshAfterDelete(): void {
    if (this.rows().length <= 1 && this.pageIndex() > 0) {
      this.pageIndex.set(this.pageIndex() - 1);
    }
    this.loadFilters();
  }
}
