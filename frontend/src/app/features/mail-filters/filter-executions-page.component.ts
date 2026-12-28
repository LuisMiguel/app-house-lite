import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule, type MatSlideToggleChange } from '@angular/material/slide-toggle';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { Router, RouterLink } from '@angular/router';
import { TranslocoPipe, TranslocoService } from '@jsverse/transloco';
import { Observable, catchError, finalize, forkJoin, map, of } from 'rxjs';

import { AccessService } from '../../core/access.service';
import type { MailFilterExecutionPageResponse } from '../../core/api/generated/models/mail-filter-execution-page-response';
import type { MailFilterRunPageResponse } from '../../core/api/generated/models/mail-filter-run-page-response';
import type { MailFilterRunResponse } from '../../core/api/generated/models/mail-filter-run-response';
import type { MailFilterSummaryResponse } from '../../core/api/generated/models/mail-filter-summary-response';
import { NotificationService } from '../../core/errors/notification.service';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import {
  MAIL_FILTER_EXECUTION_STATUSES,
  MAIL_FILTER_EXECUTIONS_AUTO_REFRESH_MS,
  MAIL_FILTER_PAGE_SIZE_OPTIONS,
  hasActiveExecution,
  isReprocessableError,
  mailFilterExecutionCounters,
  mailFilterExecutionStatusKey,
  mailFilterExecutionStatusTone,
  mailFilterRunResultKey,
  mailFilterRunTriggerKey,
  normalizeExecutionPage,
  normalizeRunPage,
  parseFilterRouteId,
  type MailFilterExecution,
  type MailFilterExecutionStatus,
  type MailFilterRun,
} from './mail-filter-executions';
import {
  DEFAULT_MAIL_FILTER_PAGE_SIZE,
  extractMailFilterErrorCode,
  normalizeMailFilter,
  normalizeMailFilterSummary,
  periodicityLabel,
  type MailFilter,
  type MailFilterSummary,
} from './mail-filter';
import { MailFiltersApiService } from './mail-filters-api.service';

const EXECUTION_COLUMNS = [
  'subject',
  'sender',
  'receivedAt',
  'status',
  'attempts',
  'lastError',
  'nextAttemptAt',
  'actions',
] as const;

const EXECUTION_COLUMNS_READ_ONLY = [
  'subject',
  'sender',
  'receivedAt',
  'status',
  'attempts',
  'lastError',
  'nextAttemptAt',
] as const;

const RUN_COLUMNS = [
  'startedAt',
  'finishedAt',
  'trigger',
  'processedCount',
  'errorCount',
  'result',
] as const;

const DATE_TIME_FORMAT: Intl.DateTimeFormatOptions = {
  dateStyle: 'medium',
  timeStyle: 'short',
};

const FILTER_RUN_IN_PROGRESS_CODE = 'FILTER_RUN_IN_PROGRESS';

function toStatusFilter(value: unknown): MailFilterExecutionStatus | null {
  return MAIL_FILTER_EXECUTION_STATUSES.find((status) => status === value) ?? null;
}

function isRunInProgressError(error: unknown): boolean {
  return (
    error instanceof HttpErrorResponse &&
    error.status === 409 &&
    extractMailFilterErrorCode(error) === FILTER_RUN_IN_PROGRESS_CODE
  );
}

@Component({
  selector: 'app-filter-executions-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LocalizedDatePipe,
    LoadingStateComponent,
    MatButtonModule,
    MatFormFieldModule,
    MatPaginatorModule,
    MatSelectModule,
    MatSlideToggleModule,
    MatTableModule,
    MatTabsModule,
    PageHeaderComponent,
    RouterLink,
    TranslocoPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="app-filter-executions-page">
      <app-page-header
        titleKey="mailFilters.executions.title"
        subtitleKey="mailFilters.executions.subtitle"
      >
        <a
          mat-button
          routerLink="/mantenimiento/filtros"
          [attr.aria-label]="'mailFilters.executions.backAria' | transloco"
        >
          {{ 'mailFilters.executions.back' | transloco }}
        </a>

        <div
          class="app-filter-executions-page__toolbar"
          role="group"
          [attr.aria-label]="'mailFilters.executions.actions.label' | transloco"
        >
          <button
            mat-stroked-button
            type="button"
            [disabled]="refreshing()"
            [attr.aria-label]="'mailFilters.executions.refresh.manualAria' | transloco"
            (click)="manualRefresh()"
          >
            {{ 'mailFilters.executions.refresh.manual' | transloco }}
          </button>

          <mat-slide-toggle
            [checked]="autoRefresh()"
            [attr.aria-label]="'mailFilters.executions.refresh.autoAria' | transloco"
            (change)="onAutoRefreshChange($event)"
          >
            {{ 'mailFilters.executions.refresh.auto' | transloco }}
          </mat-slide-toggle>

          @if (refreshing()) {
            <span class="app-filter-executions-page__refreshing" role="status">
              {{ 'mailFilters.executions.refresh.inProgress' | transloco }}
            </span>
          }

          @if (canWrite()) {
            <button
              mat-flat-button
              type="button"
              [disabled]="writeDisabled()"
              [attr.aria-label]="'mailFilters.executions.actions.runAria' | transloco"
              (click)="requestRun()"
            >
              {{ 'mailFilters.executions.actions.run' | transloco }}
            </button>
            <button
              mat-stroked-button
              type="button"
              [disabled]="writeDisabled()"
              [attr.aria-label]="'mailFilters.executions.actions.reprocessErrorsAria' | transloco"
              (click)="requestReprocessErrors()"
            >
              {{ 'mailFilters.executions.actions.reprocessErrors' | transloco }}
            </button>
            <button
              mat-stroked-button
              type="button"
              [disabled]="writeDisabled()"
              [attr.aria-label]="'mailFilters.executions.actions.reprocessAllAria' | transloco"
              (click)="requestReprocessAll()"
            >
              {{ 'mailFilters.executions.actions.reprocessAll' | transloco }}
            </button>
          }
        </div>
      </app-page-header>

      @if (!canWrite()) {
        <p class="app-filter-executions-page__readonly" role="status">
          {{ 'mailFilters.executions.readOnly' | transloco }}
        </p>
      }

      @if (canWrite() && isRunning()) {
        <p class="app-filter-executions-page__running-note" role="status">
          {{ 'mailFilters.executions.notes.running' | transloco }}
        </p>
      }

      @if (headerLoading()) {
        <app-loading-state />
      } @else if (headerErrorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="retryHeader()" />
      } @else if (summary(); as summary) {
        <section
          class="app-filter-executions-page__summary"
          [attr.aria-label]="'mailFilters.executions.summary.label' | transloco"
        >
          <dl class="app-filter-executions-page__summary-list">
            <div class="app-filter-executions-page__summary-item">
              <dt>{{ 'mailFilters.executions.summary.filter' | transloco }}</dt>
              <dd>{{ filterName() }}</dd>
            </div>
            <div class="app-filter-executions-page__summary-item">
              <dt>{{ 'mailFilters.executions.summary.periodicity' | transloco }}</dt>
              <dd>{{ periodicityText() }}</dd>
            </div>
            <div class="app-filter-executions-page__summary-item">
              <dt>{{ 'mailFilters.executions.summary.lastRun' | transloco }}</dt>
              <dd>
                @if (summary.lastRunAt; as lastRunAt) {
                  {{ lastRunAt | localizedDate: dateTimeFormat }}
                } @else {
                  {{ 'mailFilters.executions.summary.never' | transloco }}
                }
              </dd>
            </div>
          </dl>

          <p class="app-filter-executions-page__running" role="status">
            {{
              (isRunning()
                ? 'mailFilters.executions.summary.running'
                : 'mailFilters.executions.summary.notRunning'
              ) | transloco
            }}
          </p>

          <dl
            class="app-filter-executions-page__counters"
            [attr.aria-label]="'mailFilters.executions.summary.counters.label' | transloco"
          >
            @for (counter of counters(); track counter.status) {
              <div class="app-filter-executions-page__counter">
                <dt>{{ counter.labelKey | transloco }}</dt>
                <dd>{{ counter.value }}</dd>
              </div>
            }
          </dl>
        </section>
      }

      <mat-tab-group
        class="app-filter-executions-page__tabs"
        [selectedIndex]="activeTabIndex()"
        [attr.aria-label]="'mailFilters.executions.tabs.label' | transloco"
        (selectedIndexChange)="onTabChange($event)"
      >
        <mat-tab [label]="'mailFilters.executions.tabs.executions' | transloco">
          <div
            class="app-filter-executions-page__filters"
            role="group"
            [attr.aria-label]="'mailFilters.executions.filters.statusAria' | transloco"
          >
            <mat-form-field appearance="outline" class="app-filter-executions-page__filter">
              <mat-label>{{ 'mailFilters.executions.filters.status' | transloco }}</mat-label>
              <mat-select
                [value]="statusFilter()"
                [attr.aria-label]="'mailFilters.executions.filters.statusAria' | transloco"
                (selectionChange)="onStatusFilterChange($event.value)"
              >
                <mat-option [value]="null">
                  {{ 'mailFilters.executions.filters.allStatuses' | transloco }}
                </mat-option>
                @for (status of statusOptions; track status) {
                  <mat-option [value]="status">{{ statusKey(status) | transloco }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
          </div>

          @if (executionsLoading()) {
            <app-loading-state />
          } @else if (executionsErrorKey(); as error) {
            <app-error-state [messageKey]="error" (retry)="retryExecutions()" />
          } @else if (executions().length === 0) {
            <app-empty-state [messageKey]="executionsEmptyKey()" />
          } @else {
            @if (viewport.isDesktop()) {
              <div class="app-filter-executions-page__table-wrapper">
                <table
                  mat-table
                  class="app-filter-executions-page__table"
                  [dataSource]="executions()"
                  [attr.aria-label]="'mailFilters.executions.list.label' | transloco"
                >
                  <ng-container matColumnDef="subject">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.subject' | transloco }}
                    </th>
                    <td
                      mat-cell
                      *matCellDef="let execution"
                      class="app-filter-executions-page__cell-wrap"
                    >
                      {{ subjectText(execution) }}
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="sender">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.sender' | transloco }}
                    </th>
                    <td
                      mat-cell
                      *matCellDef="let execution"
                      class="app-filter-executions-page__cell-wrap"
                    >
                      {{ senderText(execution) }}
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="receivedAt">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.receivedAt' | transloco }}
                    </th>
                    <td
                      mat-cell
                      *matCellDef="let execution"
                      class="app-filter-executions-page__cell-wrap"
                    >
                      @if (execution.receivedAt; as receivedAt) {
                        {{ receivedAt | localizedDate: dateTimeFormat }}
                      } @else {
                        {{ emptyValue() }}
                      }
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="status">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.status' | transloco }}
                    </th>
                    <td mat-cell *matCellDef="let execution">
                      <span
                        class="app-filter-execution-status"
                        [class]="statusClass(execution.status)"
                      >
                        {{ statusKey(execution.status) | transloco }}
                      </span>
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="attempts">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.attempts' | transloco }}
                    </th>
                    <td mat-cell *matCellDef="let execution">{{ execution.attempts }}</td>
                  </ng-container>
                  <ng-container matColumnDef="lastError">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.lastError' | transloco }}
                    </th>
                    <td
                      mat-cell
                      *matCellDef="let execution"
                      class="app-filter-executions-page__cell-wrap app-filter-executions-page__error"
                    >
                      {{ errorText(execution) }}
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="nextAttemptAt">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.nextAttemptAt' | transloco }}
                    </th>
                    <td
                      mat-cell
                      *matCellDef="let execution"
                      class="app-filter-executions-page__cell-wrap"
                    >
                      @if (execution.nextAttemptAt; as nextAttemptAt) {
                        {{ nextAttemptAt | localizedDate: dateTimeFormat }}
                      } @else {
                        {{ emptyValue() }}
                      }
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="actions">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.list.actions' | transloco }}
                    </th>
                    <td mat-cell *matCellDef="let execution">
                      @if (showReprocessAction(execution)) {
                        <button
                          mat-button
                          type="button"
                          [disabled]="writeDisabled()"
                          [attr.aria-label]="reprocessMessageAria(execution)"
                          (click)="requestReprocessMessage(execution)"
                        >
                          {{ 'mailFilters.executions.actions.reprocessMessage' | transloco }}
                        </button>
                      }
                    </td>
                  </ng-container>
                  <tr mat-header-row *matHeaderRowDef="executionColumns()"></tr>
                  <tr mat-row *matRowDef="let execution; columns: executionColumns()"></tr>
                </table>
              </div>
            } @else {
              <ul
                class="app-filter-executions-page__cards"
                [attr.aria-label]="'mailFilters.executions.list.cardsLabel' | transloco"
              >
                @for (execution of executions(); track execution.messageId) {
                  <li class="app-filter-executions-page__card">
                    <dl class="app-filter-executions-page__card-list">
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.list.subject' | transloco }}</dt>
                        <dd>{{ subjectText(execution) }}</dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.list.sender' | transloco }}</dt>
                        <dd>{{ senderText(execution) }}</dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.list.receivedAt' | transloco }}</dt>
                        <dd>
                          @if (execution.receivedAt; as receivedAt) {
                            {{ receivedAt | localizedDate: dateTimeFormat }}
                          } @else {
                            {{ emptyValue() }}
                          }
                        </dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.list.status' | transloco }}</dt>
                        <dd>
                          <span
                            class="app-filter-execution-status"
                            [class]="statusClass(execution.status)"
                          >
                            {{ statusKey(execution.status) | transloco }}
                          </span>
                        </dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.list.attempts' | transloco }}</dt>
                        <dd>{{ execution.attempts }}</dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.list.lastError' | transloco }}</dt>
                        <dd class="app-filter-executions-page__error">
                          {{ errorText(execution) }}
                        </dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.list.nextAttemptAt' | transloco }}</dt>
                        <dd>
                          @if (execution.nextAttemptAt; as nextAttemptAt) {
                            {{ nextAttemptAt | localizedDate: dateTimeFormat }}
                          } @else {
                            {{ emptyValue() }}
                          }
                        </dd>
                      </div>
                    </dl>
                    @if (showReprocessAction(execution)) {
                      <button
                        mat-button
                        type="button"
                        [disabled]="writeDisabled()"
                        [attr.aria-label]="reprocessMessageAria(execution)"
                        (click)="requestReprocessMessage(execution)"
                      >
                        {{ 'mailFilters.executions.actions.reprocessMessage' | transloco }}
                      </button>
                    }
                  </li>
                }
              </ul>
            }

            <mat-paginator
              class="app-filter-executions-page__paginator"
              [length]="executionsTotal()"
              [pageIndex]="executionsPage()"
              [pageSize]="executionsSize()"
              [pageSizeOptions]="pageSizeOptions"
              [attr.aria-label]="'mailFilters.executions.pagination.executionsLabel' | transloco"
              (page)="onExecutionsPage($event)"
            />
          }
        </mat-tab>

        <mat-tab [label]="'mailFilters.executions.tabs.runs' | transloco">
          @if (runsLoading()) {
            <app-loading-state />
          } @else if (runsErrorKey(); as error) {
            <app-error-state [messageKey]="error" (retry)="retryRuns()" />
          } @else if (runs().length === 0) {
            <app-empty-state messageKey="mailFilters.executions.runs.empty" />
          } @else {
            @if (viewport.isDesktop()) {
              <div class="app-filter-executions-page__table-wrapper">
                <table
                  mat-table
                  class="app-filter-executions-page__table"
                  [dataSource]="runs()"
                  [attr.aria-label]="'mailFilters.executions.runs.label' | transloco"
                >
                  <ng-container matColumnDef="startedAt">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.runs.startedAt' | transloco }}
                    </th>
                    <td
                      mat-cell
                      *matCellDef="let run"
                      class="app-filter-executions-page__cell-wrap"
                    >
                      @if (run.startedAt; as startedAt) {
                        {{ startedAt | localizedDate: dateTimeFormat }}
                      } @else {
                        {{ emptyValue() }}
                      }
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="finishedAt">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.runs.finishedAt' | transloco }}
                    </th>
                    <td
                      mat-cell
                      *matCellDef="let run"
                      class="app-filter-executions-page__cell-wrap"
                    >
                      @if (run.finishedAt; as finishedAt) {
                        {{ finishedAt | localizedDate: dateTimeFormat }}
                      } @else {
                        {{ emptyValue() }}
                      }
                    </td>
                  </ng-container>
                  <ng-container matColumnDef="trigger">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.runs.trigger' | transloco }}
                    </th>
                    <td mat-cell *matCellDef="let run">{{ triggerText(run) }}</td>
                  </ng-container>
                  <ng-container matColumnDef="processedCount">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.runs.processedCount' | transloco }}
                    </th>
                    <td mat-cell *matCellDef="let run">{{ run.processedCount }}</td>
                  </ng-container>
                  <ng-container matColumnDef="errorCount">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.runs.errorCount' | transloco }}
                    </th>
                    <td mat-cell *matCellDef="let run">{{ run.errorCount }}</td>
                  </ng-container>
                  <ng-container matColumnDef="result">
                    <th mat-header-cell *matHeaderCellDef scope="col">
                      {{ 'mailFilters.executions.runs.result' | transloco }}
                    </th>
                    <td mat-cell *matCellDef="let run">{{ resultText(run) }}</td>
                  </ng-container>
                  <tr mat-header-row *matHeaderRowDef="runColumns"></tr>
                  <tr mat-row *matRowDef="let run; columns: runColumns"></tr>
                </table>
              </div>
            } @else {
              <ul
                class="app-filter-executions-page__cards"
                [attr.aria-label]="'mailFilters.executions.runs.cardsLabel' | transloco"
              >
                @for (run of runs(); track run.id) {
                  <li class="app-filter-executions-page__card">
                    <dl class="app-filter-executions-page__card-list">
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.runs.startedAt' | transloco }}</dt>
                        <dd>
                          @if (run.startedAt; as startedAt) {
                            {{ startedAt | localizedDate: dateTimeFormat }}
                          } @else {
                            {{ emptyValue() }}
                          }
                        </dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.runs.finishedAt' | transloco }}</dt>
                        <dd>
                          @if (run.finishedAt; as finishedAt) {
                            {{ finishedAt | localizedDate: dateTimeFormat }}
                          } @else {
                            {{ emptyValue() }}
                          }
                        </dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.runs.trigger' | transloco }}</dt>
                        <dd>{{ triggerText(run) }}</dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.runs.processedCount' | transloco }}</dt>
                        <dd>{{ run.processedCount }}</dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.runs.errorCount' | transloco }}</dt>
                        <dd>{{ run.errorCount }}</dd>
                      </div>
                      <div class="app-filter-executions-page__card-item">
                        <dt>{{ 'mailFilters.executions.runs.result' | transloco }}</dt>
                        <dd>{{ resultText(run) }}</dd>
                      </div>
                    </dl>
                  </li>
                }
              </ul>
            }

            <mat-paginator
              class="app-filter-executions-page__paginator"
              [length]="runsTotal()"
              [pageIndex]="runsPage()"
              [pageSize]="runsSize()"
              [pageSizeOptions]="pageSizeOptions"
              [attr.aria-label]="'mailFilters.executions.pagination.runsLabel' | transloco"
              (page)="onRunsPage($event)"
            />
          }
        </mat-tab>
      </mat-tab-group>
    </section>
  `,
  styles: `
    .app-filter-executions-page {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .app-filter-executions-page__toolbar {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem;
      min-width: 0;
    }

    .app-filter-executions-page__refreshing {
      font-size: 0.875rem;
      opacity: 0.8;
    }

    .app-filter-executions-page__readonly,
    .app-filter-executions-page__running-note {
      margin: 0 0 0.75rem;
      padding: 0.5rem 0.75rem;
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-high);
      overflow-wrap: anywhere;
    }

    .app-filter-executions-page__summary {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin-bottom: 1rem;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
      min-width: 0;
    }

    .app-filter-executions-page__summary-list,
    .app-filter-executions-page__counters {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr));
      gap: 0.75rem;
      margin: 0;
      min-width: 0;
    }

    .app-filter-executions-page__summary-item,
    .app-filter-executions-page__counter {
      min-width: 0;
    }

    .app-filter-executions-page__summary-item dt,
    .app-filter-executions-page__counter dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-filter-executions-page__summary-item dd,
    .app-filter-executions-page__counter dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-filter-executions-page__counter dd {
      font-size: 1.25rem;
      font-weight: 600;
    }

    .app-filter-executions-page__running {
      margin: 0;
    }

    .app-filter-executions-page__tabs {
      min-width: 0;
    }

    .app-filter-executions-page__filters {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      margin: 0.75rem 0;
      min-width: 0;
    }

    .app-filter-executions-page__filter {
      flex: 1 1 12rem;
      min-width: 0;
    }

    .app-filter-executions-page__table-wrapper {
      min-width: 0;
      overflow-x: auto;
    }

    .app-filter-executions-page__table {
      width: 100%;
    }

    .app-filter-executions-page__cell-wrap {
      overflow-wrap: anywhere;
    }

    .app-filter-executions-page__error {
      overflow-wrap: anywhere;
      white-space: pre-wrap;
    }

    .app-filter-execution-status {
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

    .app-filter-execution-status--success {
      background-color: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }

    .app-filter-execution-status--warning {
      background-color: var(--mat-sys-tertiary-container);
      color: var(--mat-sys-on-tertiary-container);
      border: 1px solid var(--mat-sys-tertiary);
    }

    .app-filter-execution-status--error {
      background-color: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
      border: 1px solid var(--mat-sys-error);
    }

    .app-filter-executions-page__cards {
      display: grid;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-filter-executions-page__card {
      min-width: 0;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-filter-executions-page__card-list {
      display: grid;
      gap: 0.5rem;
      margin: 0;
    }

    .app-filter-executions-page__card-item {
      min-width: 0;
    }

    .app-filter-executions-page__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-filter-executions-page__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-filter-executions-page__paginator {
      margin-top: 0.75rem;
      overflow-x: auto;
    }
  `,
})
export class FilterExecutionsPageComponent implements OnInit {
  readonly id = input.required<string>();

  private readonly api = inject(MailFiltersApiService);
  private readonly access = inject(AccessService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly notifications = inject(NotificationService);
  private readonly confirmDialog = inject(ConfirmDialogService);
  private readonly transloco = inject(TranslocoService);

  protected readonly viewport = inject(ViewportService);
  protected readonly pageSizeOptions = MAIL_FILTER_PAGE_SIZE_OPTIONS;
  protected readonly statusOptions = MAIL_FILTER_EXECUTION_STATUSES;
  protected readonly runColumns = RUN_COLUMNS;
  protected readonly statusKey = mailFilterExecutionStatusKey;
  protected readonly dateTimeFormat = DATE_TIME_FORMAT;

  protected readonly headerLoading = signal(true);
  protected readonly headerErrorKey = signal<string | null>(null);
  protected readonly filter = signal<MailFilter | null>(null);
  protected readonly summary = signal<MailFilterSummary | null>(null);

  protected readonly executionsLoading = signal(true);
  protected readonly executionsErrorKey = signal<string | null>(null);
  protected readonly executions = signal<readonly MailFilterExecution[]>([]);
  protected readonly executionsTotal = signal(0);
  protected readonly executionsPage = signal(0);
  protected readonly executionsSize = signal(DEFAULT_MAIL_FILTER_PAGE_SIZE);
  protected readonly statusFilter = signal<MailFilterExecutionStatus | null>(null);

  protected readonly runsLoading = signal(false);
  protected readonly runsErrorKey = signal<string | null>(null);
  protected readonly runs = signal<readonly MailFilterRun[]>([]);
  protected readonly runsTotal = signal(0);
  protected readonly runsPage = signal(0);
  protected readonly runsSize = signal(DEFAULT_MAIL_FILTER_PAGE_SIZE);
  protected readonly runsLoaded = signal(false);

  protected readonly activeTabIndex = signal(0);
  protected readonly actionInFlight = signal(false);
  protected readonly refreshing = signal(false);
  protected readonly autoRefresh = signal(true);

  private readonly routeId = computed(() => parseFilterRouteId(this.id()));
  private autoRefreshHandle: ReturnType<typeof setTimeout> | null = null;
  private destroyed = false;

  protected readonly canWrite = computed(() => this.access.canWrite('mail-filters'));
  protected readonly isRunning = computed(() => hasActiveExecution(this.summary()));
  protected readonly counters = computed(() => mailFilterExecutionCounters(this.summary()));
  protected readonly writeDisabled = computed(
    () => this.actionInFlight() || this.isRunning() || this.summary() === null,
  );
  protected readonly executionColumns = computed<readonly string[]>(() =>
    this.canWrite() ? EXECUTION_COLUMNS : EXECUTION_COLUMNS_READ_ONLY,
  );

  constructor() {
    this.destroyRef.onDestroy(() => {
      this.destroyed = true;
      this.clearAutoRefreshTimer();
    });
  }

  ngOnInit(): void {
    if (this.routeId() === null) {
      void this.router.navigate(['/not-found']);
      return;
    }
    this.loadHeader();
    this.loadExecutions();
  }

  protected filterName(): string {
    const filter = this.filter();
    if (filter !== null && filter.name.length > 0) {
      return filter.name;
    }
    return this.transloco.translate('mailFilters.executions.values.filterFallback', {
      id: this.routeId() ?? 0,
    });
  }

  protected periodicityText(): string {
    const filter = this.filter();
    const label = periodicityLabel(filter?.periodicityMinutes ?? null);
    return this.transloco.translate(label.key, { ...label.params });
  }

  protected emptyValue(): string {
    return this.transloco.translate('mailFilters.values.empty');
  }

  protected subjectText(execution: MailFilterExecution): string {
    return (
      execution.subject ??
      this.transloco.translate('mailFilters.executions.values.noSubject')
    );
  }

  protected senderText(execution: MailFilterExecution): string {
    return (
      execution.sender ??
      this.transloco.translate('mailFilters.executions.values.noSender')
    );
  }

  protected errorText(execution: MailFilterExecution): string {
    return execution.lastError ?? this.emptyValue();
  }

  protected statusClass(status: MailFilterExecutionStatus): string {
    return `app-filter-execution-status app-filter-execution-status--${mailFilterExecutionStatusTone(status)}`;
  }

  protected triggerText(run: MailFilterRun): string {
    return run.trigger === null
      ? this.emptyValue()
      : this.transloco.translate(mailFilterRunTriggerKey(run.trigger));
  }

  protected resultText(run: MailFilterRun): string {
    return run.result === null
      ? this.emptyValue()
      : this.transloco.translate(mailFilterRunResultKey(run.result));
  }

  protected executionsEmptyKey(): string {
    return this.statusFilter() === null
      ? 'mailFilters.executions.list.empty'
      : 'mailFilters.executions.list.emptyFiltered';
  }

  protected showReprocessAction(execution: MailFilterExecution): boolean {
    return this.canWrite() && isReprocessableError(execution.status);
  }

  protected reprocessMessageAria(execution: MailFilterExecution): string {
    if (execution.subject === null) {
      return this.transloco.translate(
        'mailFilters.executions.actions.reprocessMessageAriaNoSubject',
      );
    }
    return this.transloco.translate('mailFilters.executions.actions.reprocessMessageAria', {
      subject: execution.subject,
    });
  }

  protected retryHeader(): void {
    this.loadHeader();
  }

  protected retryExecutions(): void {
    this.loadExecutions();
  }

  protected retryRuns(): void {
    this.loadRuns();
  }

  protected onStatusFilterChange(value: unknown): void {
    this.statusFilter.set(toStatusFilter(value));
    this.executionsPage.set(0);
    this.loadExecutions();
  }

  protected onExecutionsPage(event: PageEvent): void {
    this.executionsPage.set(event.pageIndex);
    this.executionsSize.set(event.pageSize);
    this.loadExecutions();
  }

  protected onRunsPage(event: PageEvent): void {
    this.runsPage.set(event.pageIndex);
    this.runsSize.set(event.pageSize);
    this.loadRuns();
  }

  protected onTabChange(index: number): void {
    this.activeTabIndex.set(index);
    if (index === 1 && !this.runsLoaded() && !this.runsLoading()) {
      this.loadRuns();
    }
  }

  protected onAutoRefreshChange(event: MatSlideToggleChange): void {
    this.autoRefresh.set(event.checked);
    if (event.checked) {
      this.updateAutoRefreshTimer(true);
    } else {
      this.clearAutoRefreshTimer();
    }
  }

  protected manualRefresh(): void {
    this.clearAutoRefreshTimer();
    this.refreshData();
  }

  protected requestRun(): void {
    const id = this.routeId();
    if (id === null || !this.canWrite() || this.writeDisabled()) {
      return;
    }
    this.confirmDialog
      .confirm({
        titleKey: 'mailFilters.executions.confirm.runTitle',
        messageKey: 'mailFilters.executions.confirm.runMessage',
        confirmKey: 'mailFilters.executions.confirm.runConfirm',
        cancelKey: 'mailFilters.executions.confirm.cancel',
        confirmTone: 'warn',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (!confirmed) {
          return;
        }
        this.performAction(
          (filterId) => this.api.run(filterId),
          'mailFilters.executions.notifications.runSuccess',
        );
      });
  }

  protected requestReprocessErrors(): void {
    const id = this.routeId();
    if (id === null || !this.canWrite() || this.writeDisabled()) {
      return;
    }
    this.confirmDialog
      .confirm({
        titleKey: 'mailFilters.executions.confirm.reprocessErrorsTitle',
        messageKey: 'mailFilters.executions.confirm.reprocessErrorsMessage',
        confirmKey: 'mailFilters.executions.confirm.reprocessErrorsConfirm',
        cancelKey: 'mailFilters.executions.confirm.cancel',
        confirmTone: 'warn',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (!confirmed) {
          return;
        }
        this.performAction(
          (filterId) => this.api.reprocess(filterId, false),
          'mailFilters.executions.notifications.reprocessErrorsSuccess',
        );
      });
  }

  protected requestReprocessAll(): void {
    const id = this.routeId();
    if (id === null || !this.canWrite() || this.writeDisabled()) {
      return;
    }
    this.confirmDialog
      .confirm({
        titleKey: 'mailFilters.executions.confirm.reprocessAllTitle',
        messageKey: 'mailFilters.executions.confirm.reprocessAllMessage',
        confirmKey: 'mailFilters.executions.confirm.reprocessAllConfirm',
        cancelKey: 'mailFilters.executions.confirm.cancel',
        confirmTone: 'warn',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (!confirmed) {
          return;
        }
        this.performAction(
          (filterId) => this.api.reprocess(filterId, true),
          'mailFilters.executions.notifications.reprocessAllSuccess',
        );
      });
  }

  protected requestReprocessMessage(execution: MailFilterExecution): void {
    const id = this.routeId();
    if (
      id === null ||
      !this.canWrite() ||
      !isReprocessableError(execution.status) ||
      this.writeDisabled()
    ) {
      return;
    }
    const subject = execution.subject;
    this.confirmDialog
      .confirm({
        titleKey: 'mailFilters.executions.confirm.reprocessMessageTitle',
        messageKey:
          subject === null
            ? 'mailFilters.executions.confirm.reprocessMessageNoSubject'
            : 'mailFilters.executions.confirm.reprocessMessageMessage',
        ...(subject === null ? {} : { messageParams: { subject } }),
        confirmKey: 'mailFilters.executions.confirm.reprocessMessageConfirm',
        cancelKey: 'mailFilters.executions.confirm.cancel',
        confirmTone: 'warn',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (!confirmed) {
          return;
        }
        this.performAction(
          (filterId) => this.api.reprocessMessage(filterId, execution.messageId),
          'mailFilters.executions.notifications.reprocessMessageSuccess',
        );
      });
  }

  private loadHeader(): void {
    const id = this.routeId();
    if (id === null) {
      return;
    }
    this.headerLoading.set(true);
    this.headerErrorKey.set(null);
    const filter$ = this.api.get(id).pipe(
      map((response) => ({ ok: true as const, value: normalizeMailFilter(response) })),
      catchError((error: unknown) => of({ ok: false as const, error })),
    );
    const summary$ = this.api.summary(id).pipe(
      map((response) => ({ ok: true as const, value: response })),
      catchError((error: unknown) => of({ ok: false as const, error })),
    );
    forkJoin([filter$, summary$])
      .pipe(
        finalize(() => this.headerLoading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(([filterResult, summaryResult]) => {
        let filterFailed = false;
        let summaryFailed = false;
        let delegatedFailure = false;
        const failures: unknown[] = [];

        if (filterResult.ok) {
          if (filterResult.value === null) {
            this.filter.set(null);
            filterFailed = true;
            failures.push(new Error('Invalid filter response'));
          } else {
            this.filter.set(filterResult.value);
          }
        } else {
          filterFailed = true;
          failures.push(filterResult.error);
          if (shouldCloseDialogOnError(filterResult.error)) {
            delegatedFailure = true;
          }
        }

        if (summaryResult.ok) {
          this.applySummaryResponse(summaryResult.value);
        } else {
          summaryFailed = true;
          failures.push(summaryResult.error);
          if (shouldCloseDialogOnError(summaryResult.error)) {
            delegatedFailure = true;
          }
        }

        if (failures.length === 0) {
          this.headerErrorKey.set(null);
          return;
        }
        if (delegatedFailure) {
          this.headerErrorKey.set(null);
          return;
        }
        const hasLocalFailure = failures.some((failure) => !shouldCloseDialogOnError(failure));
        if (!hasLocalFailure) {
          this.headerErrorKey.set(null);
          return;
        }
        this.headerErrorKey.set(
          filterFailed
            ? 'mailFilters.executions.errors.filterLoad'
            : summaryFailed
              ? 'mailFilters.executions.errors.summaryLoad'
              : 'mailFilters.executions.errors.load',
        );
      });
  }

  private loadExecutions(silent = false): void {
    const id = this.routeId();
    if (id === null) {
      return;
    }
    if (!silent) {
      this.executionsLoading.set(true);
      this.executionsErrorKey.set(null);
    }
    this.api
      .executions(id, {
        page: this.executionsPage(),
        size: this.executionsSize(),
        status: this.statusFilter(),
      })
      .pipe(
        finalize(() => {
          if (!silent) {
            this.executionsLoading.set(false);
          }
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (response) => {
          this.applyExecutionsResponse(response);
          if (!silent) {
            this.executionsLoading.set(false);
            this.executionsErrorKey.set(null);
          }
        },
        error: (error: unknown) => {
          if (!silent && !shouldCloseDialogOnError(error)) {
            this.executions.set([]);
            this.executionsTotal.set(0);
            this.executionsErrorKey.set('mailFilters.executions.errors.listLoad');
          }
        },
      });
  }

  private loadRuns(silent = false): void {
    const id = this.routeId();
    if (id === null) {
      return;
    }
    if (!silent) {
      this.runsLoading.set(true);
      this.runsErrorKey.set(null);
    }
    this.api
      .runs(id, { page: this.runsPage(), size: this.runsSize() })
      .pipe(
        finalize(() => {
          if (!silent) {
            this.runsLoading.set(false);
          }
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (response) => {
          this.applyRunsResponse(response);
          this.runsLoaded.set(true);
          if (!silent) {
            this.runsLoading.set(false);
            this.runsErrorKey.set(null);
          }
        },
        error: (error: unknown) => {
          if (!silent && !shouldCloseDialogOnError(error)) {
            this.runs.set([]);
            this.runsTotal.set(0);
            this.runsErrorKey.set('mailFilters.executions.errors.runsLoad');
          }
          if (!silent) {
            this.runsLoading.set(false);
          }
        },
      });
  }

  private applyExecutionsResponse(response: MailFilterExecutionPageResponse): void {
    const page = normalizeExecutionPage(response);
    this.executions.set(page.content);
    this.executionsTotal.set(page.totalElements);
  }

  private applyRunsResponse(response: MailFilterRunPageResponse): void {
    const page = normalizeRunPage(response);
    this.runs.set(page.content);
    this.runsTotal.set(page.totalElements);
  }

  private applySummaryResponse(response: MailFilterSummaryResponse): void {
    const summary = normalizeMailFilterSummary(response);
    this.summary.set(summary);
    if (hasActiveExecution(summary)) {
      this.updateAutoRefreshTimer();
    } else {
      this.clearAutoRefreshTimer();
    }
  }

  private refreshData(): void {
    const id = this.routeId();
    if (id === null || this.refreshing()) {
      return;
    }
    this.refreshing.set(true);
    this.clearAutoRefreshTimer();
    const activeIndex = this.activeTabIndex();
    const summary$ = this.api.summary(id).pipe(catchError(() => of(null)));
    const tab$: Observable<MailFilterExecutionPageResponse | MailFilterRunPageResponse | null> =
      activeIndex === 0
        ? this.api
            .executions(id, {
              page: this.executionsPage(),
              size: this.executionsSize(),
              status: this.statusFilter(),
            })
            .pipe(catchError(() => of(null)))
        : this.runsLoaded()
          ? this.api
              .runs(id, { page: this.runsPage(), size: this.runsSize() })
              .pipe(catchError(() => of(null)))
          : of(null);

    forkJoin([summary$, tab$])
      .pipe(
        finalize(() => {
          this.refreshing.set(false);
          this.updateAutoRefreshTimer();
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(([summaryResponse, tabResponse]) => {
        if (summaryResponse !== null) {
          this.applySummaryResponse(summaryResponse);
        }
        if (tabResponse === null) {
          return;
        }
        if (activeIndex === 0) {
          this.applyExecutionsResponse(tabResponse as MailFilterExecutionPageResponse);
        } else {
          this.applyRunsResponse(tabResponse as MailFilterRunPageResponse);
        }
      });
  }

  private reloadSummary(): void {
    const id = this.routeId();
    if (id === null) {
      return;
    }
    this.api
      .summary(id)
      .pipe(
        catchError((error: unknown) => {
          if (!shouldCloseDialogOnError(error)) {
            this.headerErrorKey.set('mailFilters.executions.errors.summaryLoad');
          }
          return of(null);
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((response) => {
        if (response !== null) {
          this.applySummaryResponse(response);
        }
      });
  }

  private performAction(
    createRequest: (id: number) => Observable<MailFilterRunResponse>,
    successKey: string,
  ): void {
    const id = this.routeId();
    if (
      id === null ||
      !this.canWrite() ||
      this.actionInFlight() ||
      this.isRunning() ||
      this.summary() === null
    ) {
      return;
    }
    this.actionInFlight.set(true);
    createRequest(id)
      .pipe(
        finalize(() => this.actionInFlight.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.notifications.showSuccessKey(successKey);
          this.reloadSummary();
          if (this.activeTabIndex() === 0) {
            this.loadExecutions(true);
          } else if (this.runsLoaded()) {
            this.loadRuns(true);
          }
        },
        error: (error: unknown) => {
          if (isRunInProgressError(error)) {
            this.reloadSummary();
          }
        },
      });
  }

  private updateAutoRefreshTimer(reset = false): void {
    if (reset) {
      this.clearAutoRefreshTimer();
    }
    if (this.autoRefreshHandle !== null) {
      return;
    }
    if (this.destroyed || !this.autoRefresh() || !this.isRunning() || this.routeId() === null) {
      return;
    }
    this.autoRefreshHandle = setTimeout(() => {
      this.autoRefreshHandle = null;
      if (this.destroyed || !this.autoRefresh() || !this.isRunning()) {
        return;
      }
      this.refreshData();
    }, MAIL_FILTER_EXECUTIONS_AUTO_REFRESH_MS);
  }

  private clearAutoRefreshTimer(): void {
    if (this.autoRefreshHandle !== null) {
      clearTimeout(this.autoRefreshHandle);
      this.autoRefreshHandle = null;
    }
  }
}
