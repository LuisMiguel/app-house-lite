import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  type AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  type ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TranslocoPipe, TranslocoService } from '@jsverse/transloco';
import { finalize } from 'rxjs';

import { AccessService } from '../../core/access.service';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { normalizeMailAccounts, type MailAccount } from './mail-account';
import {
  mailAccountOptionLabel,
  mailSyncResultKey,
  normalizeMailMessages,
  normalizeMailSyncState,
  type MailMessage,
  type MailSyncState,
  type NormalizedMailSyncResult,
} from './mail-message';
import {
  MailMessageDetailDialogComponent,
  type MailMessageDetailDialogData,
} from './mail-message-detail-dialog.component';
import {
  applyMailMessagesFilters,
  changeMailMessagesPage,
  changeMailMessagesPageSize,
  clearMailMessagesFilters,
  DEFAULT_MAIL_MESSAGES_QUERY,
  hasMailMessagesFilters,
  isoToLocalMinute,
  localMinuteEndToIso,
  localMinuteStartToIso,
  MAIL_MESSAGES_PAGE_SIZE_OPTIONS,
  MAX_MAIL_MESSAGES_SENDER_LENGTH,
  MAX_MAIL_MESSAGES_SUBJECT_LENGTH,
  parseMailMessagesQuery,
  serializeMailMessagesQuery,
  switchMailMessagesAccount,
  toMailMessagesApiQuery,
  type MailMessagesFilters,
  type MailMessagesQuery,
} from './mail-messages-query';
import { MailboxApiService } from './mailbox-api.service';

const DISPLAYED_COLUMNS = ['sender', 'subject', 'receivedAt', 'attachments', 'actions'] as const;

const DATE_TIME_FORMAT: Intl.DateTimeFormatOptions = {
  dateStyle: 'medium',
  timeStyle: 'medium',
};

type MailMessagesFiltersForm = FormGroup<{
  sender: FormControl<string>;
  subject: FormControl<string>;
  from: FormControl<string>;
  to: FormControl<string>;
}>;

function rangeValidator(group: AbstractControl): ValidationErrors | null {
  const from: unknown = group.get('from')?.value;
  const to: unknown = group.get('to')?.value;
  if (typeof from !== 'string' || typeof to !== 'string' || from === '' || to === '') {
    return null;
  }
  const fromIso = localMinuteStartToIso(from);
  const toIso = localMinuteEndToIso(to);
  if (fromIso === null || toIso === null) {
    return null;
  }
  return Date.parse(fromIso) > Date.parse(toIso) ? { range: true } : null;
}

function resolveTotal(totalElements: number | undefined, fallback: number): number {
  return typeof totalElements === 'number' &&
    Number.isFinite(totalElements) &&
    totalElements >= 0
    ? totalElements
    : fallback;
}

@Component({
  selector: 'app-mail-messages-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatPaginatorModule,
    MatSelectModule,
    MatTableModule,
    PageHeaderComponent,
    ReactiveFormsModule,
    RouterLink,
    TranslocoPipe,
  ],
  template: `
    <section class="app-mail-messages-page">
      <app-page-header titleKey="mailMessages.title" subtitleKey="mailMessages.subtitle" />

      @if (!canWrite()) {
        <p class="app-mail-messages-page__readonly" role="status">
          {{ 'mailMessages.readOnly' | transloco }}
        </p>
      }

      @if (accountsLoading()) {
        <app-loading-state />
      } @else {
        @if (accountsErrorKey(); as error) {
          <app-error-state [messageKey]="error" (retry)="loadAccounts()" />
        } @else if (accounts().length === 0) {
          <div class="app-mail-messages-page__no-accounts">
            <app-empty-state messageKey="mailMessages.account.empty" />
            <a mat-stroked-button routerLink="/mantenimiento/correo">
              {{ 'mailMessages.account.emptyAction' | transloco }}
            </a>
          </div>
        } @else {
          <div class="app-mail-messages-page__account">
            <mat-form-field appearance="outline" subscriptSizing="dynamic">
              <mat-label>{{ 'mailMessages.account.label' | transloco }}</mat-label>
              <mat-select
                [value]="query().accountId"
                [aria-label]="'mailMessages.account.ariaLabel' | transloco"
                (valueChange)="onAccountChange($event)"
              >
                @for (account of accounts(); track account.id) {
                  <mat-option [value]="account.id">{{ accountOptionLabel(account) }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
          </div>
        }

        @if (showMessagesArea()) {
        <section
          class="app-mail-messages-page__sync"
          [attr.aria-label]="'mailMessages.sync.title' | transloco"
        >
          <h2 class="app-mail-messages-page__section-title">
            {{ 'mailMessages.sync.title' | transloco }}
          </h2>

          @if (syncStateLoading()) {
            <app-loading-state />
          } @else if (syncStateErrorKey(); as syncError) {
            <app-error-state [messageKey]="syncError" (retry)="retrySyncState()" />
          } @else if (syncState(); as state) {
            @if (state.inProgress) {
              <p class="app-mail-messages-page__sync-progress" role="status">
                {{ 'mailMessages.sync.inProgress' | transloco }}
              </p>
            }
            @if (hasSyncData()) {
              <dl class="app-mail-messages-page__sync-fields">
                <div class="app-mail-messages-page__sync-field">
                  <dt>{{ 'mailMessages.sync.lastSyncAt' | transloco }}</dt>
                  <dd>
                    @if (state.lastSyncAt) {
                      {{ state.lastSyncAt | localizedDate: dateTimeFormat }}
                    } @else {
                      {{ 'mailMessages.values.empty' | transloco }}
                    }
                  </dd>
                </div>
                <div class="app-mail-messages-page__sync-field">
                  <dt>{{ 'mailMessages.sync.resultLabel' | transloco }}</dt>
                  <dd>{{ syncResultText(state.result) }}</dd>
                </div>
                @if (state.newMessagesCount !== null) {
                  <div class="app-mail-messages-page__sync-field">
                    <dt>{{ 'mailMessages.sync.newMessages' | transloco }}</dt>
                    <dd>{{ state.newMessagesCount }}</dd>
                  </div>
                }
              </dl>
            } @else {
              <p class="app-mail-messages-page__sync-never">
                {{ 'mailMessages.sync.never' | transloco }}
              </p>
            }
          }

          @if (syncTriggered()) {
            <p class="app-mail-messages-page__sync-notice" role="status">
              {{ 'mailMessages.sync.triggered' | transloco }}
            </p>
          }

          @if (canWrite()) {
            <div class="app-mail-messages-page__sync-actions">
              <button
                mat-flat-button
                type="button"
                [disabled]="syncTriggering()"
                [attr.aria-label]="
                  'mailMessages.sync.triggerAria' | transloco: { name: selectedAccountName() }
                "
                (click)="triggerSync()"
              >
                {{ 'mailMessages.sync.trigger' | transloco }}
              </button>
            </div>
          }
        </section>

        <div class="app-mail-messages-page__filters">
          @if (!viewport.isDesktop()) {
            <button
              mat-stroked-button
              type="button"
              class="app-mail-messages-page__filters-toggle"
              [attr.aria-expanded]="mobileFiltersOpen()"
              aria-controls="mail-messages-filters-panel"
              [attr.aria-label]="'mailMessages.filters.toggle' | transloco"
              (click)="toggleFilters()"
            >
              {{
                (mobileFiltersOpen() ? 'mailMessages.filters.hide' : 'mailMessages.filters.show')
                  | transloco
              }}
            </button>
          }

          @if (viewport.isDesktop() || mobileFiltersOpen()) {
            <form
              id="mail-messages-filters-panel"
              class="app-mail-messages-page__filters-form"
              [formGroup]="form"
              [attr.aria-label]="'mailMessages.filters.ariaLabel' | transloco"
              (ngSubmit)="submitFilters()"
              novalidate
            >
              <div class="app-mail-messages-page__filter-field">
                <mat-form-field appearance="outline" subscriptSizing="dynamic">
                  <mat-label>{{ 'mailMessages.filters.sender' | transloco }}</mat-label>
                  <input matInput type="text" autocomplete="off" formControlName="sender" />
                </mat-form-field>
                @if (
                  form.controls.sender.hasError('maxlength') &&
                  (form.controls.sender.touched || submitted())
                ) {
                  <p class="app-mail-messages-page__filter-error" role="alert">
                    {{ 'mailMessages.filters.senderTooLong' | transloco }}
                  </p>
                }
              </div>

              <div class="app-mail-messages-page__filter-field">
                <mat-form-field appearance="outline" subscriptSizing="dynamic">
                  <mat-label>{{ 'mailMessages.filters.subject' | transloco }}</mat-label>
                  <input matInput type="text" autocomplete="off" formControlName="subject" />
                </mat-form-field>
                @if (
                  form.controls.subject.hasError('maxlength') &&
                  (form.controls.subject.touched || submitted())
                ) {
                  <p class="app-mail-messages-page__filter-error" role="alert">
                    {{ 'mailMessages.filters.subjectTooLong' | transloco }}
                  </p>
                }
              </div>

              <div class="app-mail-messages-page__filter-field">
                <mat-form-field appearance="outline" subscriptSizing="dynamic">
                  <mat-label>{{ 'mailMessages.filters.from' | transloco }}</mat-label>
                  <input matInput type="datetime-local" step="60" formControlName="from" />
                </mat-form-field>
              </div>

              <div class="app-mail-messages-page__filter-field">
                <mat-form-field appearance="outline" subscriptSizing="dynamic">
                  <mat-label>{{ 'mailMessages.filters.to' | transloco }}</mat-label>
                  <input matInput type="datetime-local" step="60" formControlName="to" />
                </mat-form-field>
              </div>

              @if (
                form.hasError('range') &&
                (form.controls.from.touched || form.controls.to.touched || submitted())
              ) {
                <p
                  class="app-mail-messages-page__filter-error app-mail-messages-page__filter-error--range"
                  role="alert"
                >
                  {{ 'mailMessages.filters.rangeError' | transloco }}
                </p>
              }

              <div class="app-mail-messages-page__filter-actions">
                <button mat-flat-button type="submit">
                  {{ 'mailMessages.filters.apply' | transloco }}
                </button>
                <button mat-stroked-button type="button" (click)="clearFilters()">
                  {{ 'mailMessages.filters.clear' | transloco }}
                </button>
              </div>
            </form>
          }
        </div>

        @if (messagesLoading()) {
          <app-loading-state labelKey="mailMessages.list.loading" />
        } @else if (messagesErrorKey(); as listError) {
          <app-error-state [messageKey]="listError" (retry)="retryMessages()" />
        } @else if (messages().length === 0) {
          <app-empty-state
            [messageKey]="
              hasFilters() ? 'mailMessages.list.emptyFiltered' : 'mailMessages.list.empty'
            "
          />
        } @else {
          @if (viewport.isDesktop()) {
            <div class="app-mail-messages-page__table-wrapper">
              <table
                mat-table
                class="app-mail-messages-page__table"
                [dataSource]="messages()"
                [attr.aria-label]="'mailMessages.list.label' | transloco"
              >
                <ng-container matColumnDef="sender">
                  <th mat-header-cell *matHeaderCellDef scope="col">
                    {{ 'mailMessages.list.sender' | transloco }}
                  </th>
                  <td mat-cell *matCellDef="let message" class="app-mail-messages-page__cell--wrap">
                    @if (message.sender) {
                      {{ message.sender }}
                    } @else {
                      {{ 'mailMessages.values.empty' | transloco }}
                    }
                  </td>
                </ng-container>
                <ng-container matColumnDef="subject">
                  <th mat-header-cell *matHeaderCellDef scope="col">
                    {{ 'mailMessages.list.subject' | transloco }}
                  </th>
                  <td mat-cell *matCellDef="let message" class="app-mail-messages-page__cell--wrap">
                    {{ subjectText(message) }}
                  </td>
                </ng-container>
                <ng-container matColumnDef="receivedAt">
                  <th mat-header-cell *matHeaderCellDef scope="col">
                    {{ 'mailMessages.list.receivedAt' | transloco }}
                  </th>
                  <td mat-cell *matCellDef="let message">
                    @if (message.receivedAt) {
                      {{ message.receivedAt | localizedDate: dateTimeFormat }}
                    } @else {
                      {{ 'mailMessages.values.empty' | transloco }}
                    }
                  </td>
                </ng-container>
                <ng-container matColumnDef="attachments">
                  <th mat-header-cell *matHeaderCellDef scope="col">
                    {{ 'mailMessages.list.attachments' | transloco }}
                  </th>
                  <td mat-cell *matCellDef="let message">
                    {{
                      (message.hasAttachments
                        ? 'mailMessages.list.withAttachments'
                        : 'mailMessages.list.withoutAttachments'
                      ) | transloco
                    }}
                  </td>
                </ng-container>
                <ng-container matColumnDef="actions">
                  <th mat-header-cell *matHeaderCellDef scope="col">
                    {{ 'mailMessages.list.actions' | transloco }}
                  </th>
                  <td mat-cell *matCellDef="let message">
                    <button
                      mat-button
                      type="button"
                      [attr.aria-label]="
                        'mailMessages.list.viewDetailAria'
                          | transloco: { subject: subjectText(message) }
                      "
                      (click)="openDetail(message)"
                    >
                      {{ 'mailMessages.list.viewDetail' | transloco }}
                    </button>
                  </td>
                </ng-container>
                <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
                <tr mat-row *matRowDef="let row; columns: displayedColumns"></tr>
              </table>
            </div>
          } @else {
            <ul
              class="app-mail-messages-page__cards"
              [attr.aria-label]="'mailMessages.list.cardsLabel' | transloco"
            >
              @for (message of messages(); track message.id) {
                <li class="app-mail-messages-page__card">
                  <dl class="app-mail-messages-page__card-list">
                    <div class="app-mail-messages-page__card-item">
                      <dt>{{ 'mailMessages.list.sender' | transloco }}</dt>
                      <dd>
                        @if (message.sender) {
                          {{ message.sender }}
                        } @else {
                          {{ 'mailMessages.values.empty' | transloco }}
                        }
                      </dd>
                    </div>
                    <div class="app-mail-messages-page__card-item">
                      <dt>{{ 'mailMessages.list.subject' | transloco }}</dt>
                      <dd>{{ subjectText(message) }}</dd>
                    </div>
                    <div class="app-mail-messages-page__card-item">
                      <dt>{{ 'mailMessages.list.receivedAt' | transloco }}</dt>
                      <dd>
                        @if (message.receivedAt) {
                          {{ message.receivedAt | localizedDate: dateTimeFormat }}
                        } @else {
                          {{ 'mailMessages.values.empty' | transloco }}
                        }
                      </dd>
                    </div>
                    <div class="app-mail-messages-page__card-item">
                      <dt>{{ 'mailMessages.list.attachments' | transloco }}</dt>
                      <dd>
                        {{
                          (message.hasAttachments
                            ? 'mailMessages.list.withAttachments'
                            : 'mailMessages.list.withoutAttachments'
                          ) | transloco
                        }}
                      </dd>
                    </div>
                  </dl>
                  <button
                    mat-button
                    type="button"
                    [attr.aria-label]="
                      'mailMessages.list.viewDetailAria'
                        | transloco: { subject: subjectText(message) }
                    "
                    (click)="openDetail(message)"
                  >
                    {{ 'mailMessages.list.viewDetail' | transloco }}
                  </button>
                </li>
              }
            </ul>
          }

          <mat-paginator
            class="app-mail-messages-page__paginator"
            [length]="totalElements()"
            [pageIndex]="query().page"
            [pageSize]="query().size"
            [pageSizeOptions]="pageSizeOptions"
            [attr.aria-label]="'mailMessages.list.paginationLabel' | transloco"
            (page)="onPage($event)"
          />
        }
        }
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-mail-messages-page {
      min-width: 0;
    }

    .app-mail-messages-page__readonly {
      margin: 0 0 0.75rem;
      padding: 0.75rem 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
      color: var(--mat-sys-on-surface-variant);
      overflow-wrap: anywhere;
    }

    .app-mail-messages-page__no-accounts {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 0.75rem;
    }

    .app-mail-messages-page__account {
      max-width: 28rem;
      margin-bottom: 1rem;
    }

    .app-mail-messages-page__account mat-form-field {
      width: 100%;
      max-width: 100%;
    }

    .app-mail-messages-page__sync,
    .app-mail-messages-page__filters {
      min-width: 0;
      margin-bottom: 1rem;
      padding: 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
    }

    .app-mail-messages-page__section-title {
      margin: 0 0 0.5rem;
      font-size: 1rem;
      font-weight: 600;
    }

    .app-mail-messages-page__sync-progress,
    .app-mail-messages-page__sync-never,
    .app-mail-messages-page__sync-notice {
      margin: 0 0 0.5rem;
      overflow-wrap: anywhere;
    }

    .app-mail-messages-page__sync-progress {
      display: inline-block;
      padding: 0.125rem 0.5rem;
      border-radius: 999px;
      background-color: var(--mat-sys-tertiary-container);
      color: var(--mat-sys-on-tertiary-container);
      font-weight: 600;
    }

    .app-mail-messages-page__sync-notice {
      display: inline-block;
      margin-top: 0.5rem;
      padding: 0.125rem 0.5rem;
      border-radius: 0.25rem;
      background-color: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }

    .app-mail-messages-page__sync-fields {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem 1.5rem;
      margin: 0 0 0.5rem;
    }

    .app-mail-messages-page__sync-field {
      min-width: 0;
    }

    .app-mail-messages-page__sync-field dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-mail-messages-page__sync-field dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-messages-page__sync-actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
      margin-top: 0.5rem;
    }

    .app-mail-messages-page__filters-toggle {
      margin-bottom: 0.75rem;
    }

    .app-mail-messages-page__filters-form {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      gap: 0.75rem;
    }

    .app-mail-messages-page__filter-field {
      display: flex;
      flex: 1 1 12rem;
      flex-direction: column;
      min-width: 0;
    }

    .app-mail-messages-page__filter-error {
      margin: 0.25rem 0 0;
      font-size: 0.75rem;
      line-height: 1rem;
      color: var(--mat-sys-error);
    }

    .app-mail-messages-page__filter-error--range {
      flex-basis: 100%;
    }

    .app-mail-messages-page__filter-actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem;
      align-self: flex-start;
    }

    .app-mail-messages-page__table-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-mail-messages-page__table {
      width: 100%;
    }

    .app-mail-messages-page__cell--wrap {
      overflow-wrap: anywhere;
    }

    .app-mail-messages-page__cards {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-mail-messages-page__card {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
      padding: 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
    }

    .app-mail-messages-page__card-list {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin: 0;
    }

    .app-mail-messages-page__card-item {
      min-width: 0;
    }

    .app-mail-messages-page__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-mail-messages-page__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-messages-page__paginator {
      margin-top: 0.75rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MailMessagesPageComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly mailboxApi = inject(MailboxApiService);
  private readonly dialog = inject(MatDialog);
  private readonly access = inject(AccessService);
  private readonly transloco = inject(TranslocoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly viewport = inject(ViewportService);
  protected readonly displayedColumns = DISPLAYED_COLUMNS;
  protected readonly pageSizeOptions = MAIL_MESSAGES_PAGE_SIZE_OPTIONS;
  protected readonly dateTimeFormat = DATE_TIME_FORMAT;
  protected readonly accountOptionLabel = mailAccountOptionLabel;

  protected readonly query = signal<MailMessagesQuery>(DEFAULT_MAIL_MESSAGES_QUERY);
  protected readonly accounts = signal<readonly MailAccount[]>([]);
  protected readonly accountsLoading = signal(true);
  protected readonly accountsErrorKey = signal<string | null>(null);
  protected readonly messages = signal<readonly MailMessage[]>([]);
  protected readonly messagesLoading = signal(true);
  protected readonly messagesErrorKey = signal<string | null>(null);
  protected readonly totalElements = signal(0);
  protected readonly syncState = signal<MailSyncState | null>(null);
  protected readonly syncStateLoading = signal(false);
  protected readonly syncStateErrorKey = signal<string | null>(null);
  protected readonly syncTriggering = signal(false);
  protected readonly syncTriggered = signal(false);
  protected readonly submitted = signal(false);
  protected readonly mobileFiltersOpen = signal(false);

  protected readonly canWrite = computed(() => this.access.canWrite('mailbox'));
  protected readonly selectedAccount = computed(() => {
    const accountId = this.query().accountId;
    if (accountId === null) {
      return null;
    }
    return this.accounts().find((account) => account.id === accountId) ?? null;
  });
  protected readonly hasFilters = computed(() => hasMailMessagesFilters(this.query()));
  protected readonly showMessagesArea = computed(
    () =>
      this.query().accountId !== null &&
      !this.accountsLoading() &&
      (this.accountsErrorKey() !== null || this.accounts().length > 0),
  );
  protected readonly hasSyncData = computed(() => {
    const state = this.syncState();
    if (state === null) {
      return false;
    }
    return (
      state.lastSyncAt !== null || state.result !== null || state.newMessagesCount !== null
    );
  });

  protected readonly form: MailMessagesFiltersForm = new FormGroup(
    {
      sender: new FormControl<string>('', {
        nonNullable: true,
        validators: [Validators.maxLength(MAX_MAIL_MESSAGES_SENDER_LENGTH)],
      }),
      subject: new FormControl<string>('', {
        nonNullable: true,
        validators: [Validators.maxLength(MAX_MAIL_MESSAGES_SUBJECT_LENGTH)],
      }),
      from: new FormControl<string>('', { nonNullable: true }),
      to: new FormControl<string>('', { nonNullable: true }),
    },
    { validators: rangeValidator },
  );

  private accountsLoaded = false;
  private syncAccountId: number | null = null;
  private requestGeneration = 0;
  private syncGeneration = 0;

  constructor() {
    effect(() => {
      const query = this.query();
      this.syncForm(query);
    });
  }

  ngOnInit(): void {
    this.route.queryParamMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        this.query.set(parseMailMessagesQuery(params));
        this.resolveAccountAndLoad(this.query());
      });
    this.loadAccounts();
  }

  protected loadAccounts(): void {
    this.accountsLoading.set(true);
    this.accountsErrorKey.set(null);
    this.mailboxApi
      .listAllAccounts()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (rawAccounts) => {
          this.accounts.set(normalizeMailAccounts(rawAccounts));
          this.accountsLoaded = true;
          this.accountsLoading.set(false);
          this.resolveAccountAndLoad(this.query());
        },
        error: () => {
          this.accounts.set([]);
          this.accountsLoaded = true;
          this.accountsLoading.set(false);
          this.accountsErrorKey.set('mailMessages.account.loadError');
          this.resolveAccountAndLoad(this.query());
        },
      });
  }

  protected onAccountChange(accountId: number): void {
    if (accountId === this.query().accountId) {
      return;
    }
    this.updateQuery(switchMailMessagesAccount(this.query(), accountId));
  }

  protected retrySyncState(): void {
    const accountId = this.query().accountId;
    if (accountId !== null) {
      this.loadSyncState(accountId);
    }
  }

  protected triggerSync(): void {
    const account = this.selectedAccount();
    if (account === null) {
      return;
    }
    this.syncTriggering.set(true);
    this.syncTriggered.set(false);
    this.mailboxApi
      .triggerSync(account.id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.syncTriggering.set(false)),
      )
      .subscribe({
        next: () => {
          this.syncTriggered.set(true);
          this.loadSyncState(account.id);
          this.loadMessages(this.query());
        },
        error: () => {
          this.loadSyncState(account.id);
        },
      });
  }

  protected toggleFilters(): void {
    this.mobileFiltersOpen.update((open) => !open);
  }

  protected submitFilters(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    const sender = value.sender.trim();
    const subject = value.subject.trim();
    const filters: MailMessagesFilters = {
      sender: sender.length === 0 ? null : sender,
      subject: subject.length === 0 ? null : subject,
      from: value.from === '' ? null : localMinuteStartToIso(value.from),
      to: value.to === '' ? null : localMinuteEndToIso(value.to),
    };
    this.submitted.set(false);
    this.updateQuery(applyMailMessagesFilters(this.query(), filters));
  }

  protected clearFilters(): void {
    this.form.reset({ sender: '', subject: '', from: '', to: '' });
    this.form.markAsPristine();
    this.form.markAsUntouched();
    this.submitted.set(false);
    this.updateQuery(clearMailMessagesFilters(this.query()));
  }

  protected onPage(event: PageEvent): void {
    const query = this.query();
    if (event.pageSize !== query.size) {
      this.updateQuery(changeMailMessagesPageSize(query, event.pageSize));
      return;
    }
    if (event.pageIndex !== query.page) {
      this.updateQuery(changeMailMessagesPage(query, event.pageIndex));
    }
  }

  protected retryMessages(): void {
    this.loadMessages(this.query());
  }

  protected openDetail(message: MailMessage): void {
    this.dialog.open<MailMessageDetailDialogComponent, MailMessageDetailDialogData>(
      MailMessageDetailDialogComponent,
      {
        data: { messageId: message.id },
        width: 'min(48rem, 95vw)',
        autoFocus: 'dialog',
        restoreFocus: true,
      },
    );
  }

  protected subjectText(message: MailMessage): string {
    return message.subject ?? this.transloco.translate('mailMessages.noSubject');
  }

  protected syncResultText(result: NormalizedMailSyncResult | null): string {
    return result === null
      ? this.transloco.translate('mailMessages.values.empty')
      : this.transloco.translate(mailSyncResultKey(result));
  }

  protected selectedAccountName(): string {
    const account = this.selectedAccount();
    return account === null ? '' : mailAccountOptionLabel(account);
  }

  private resolveAccountAndLoad(query: MailMessagesQuery): void {
    if (!this.accountsLoaded) {
      return;
    }
    if (this.accountsErrorKey() !== null) {
      if (query.accountId !== null) {
        this.loadMessages(query);
        this.loadSyncStateForAccount(query.accountId);
      }
      return;
    }
    const accounts = this.accounts();
    const firstAccount = accounts[0];
    if (firstAccount === undefined) {
      this.clearMessages();
      this.syncAccountId = null;
      this.syncState.set(null);
      return;
    }
    const accountId = query.accountId;
    if (accountId === null || !accounts.some((account) => account.id === accountId)) {
      const next = switchMailMessagesAccount(query, firstAccount.id);
      this.updateQuery(next, true);
      return;
    }
    this.loadMessages(query);
    this.loadSyncStateForAccount(accountId);
  }

  private loadSyncStateForAccount(accountId: number): void {
    if (this.syncAccountId === accountId) {
      return;
    }
    this.syncAccountId = accountId;
    this.loadSyncState(accountId);
  }

  private loadSyncState(accountId: number): void {
    const generation = ++this.syncGeneration;
    this.syncStateLoading.set(true);
    this.syncStateErrorKey.set(null);
    this.syncState.set(null);
    this.mailboxApi
      .getSyncState(accountId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (raw) => {
          if (generation !== this.syncGeneration) {
            return;
          }
          this.syncState.set(normalizeMailSyncState(raw));
          this.syncStateLoading.set(false);
        },
        error: () => {
          if (generation !== this.syncGeneration) {
            return;
          }
          this.syncState.set(null);
          this.syncStateErrorKey.set('mailMessages.sync.loadError');
          this.syncStateLoading.set(false);
        },
      });
  }

  private loadMessages(query: MailMessagesQuery): void {
    const accountId = query.accountId;
    if (accountId === null) {
      this.clearMessages();
      return;
    }
    const generation = ++this.requestGeneration;
    this.messagesLoading.set(true);
    this.messagesErrorKey.set(null);
    this.messages.set([]);
    this.totalElements.set(0);
    this.mailboxApi
      .listMessages(accountId, toMailMessagesApiQuery(query))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          if (generation !== this.requestGeneration) {
            return;
          }
          const rows = normalizeMailMessages(page.content);
          const total = resolveTotal(page.totalElements, rows.length);
          if (rows.length === 0 && total > 0 && query.page > 0) {
            this.messagesLoading.set(false);
            this.updateQuery(changeMailMessagesPage(query, query.page - 1));
            return;
          }
          this.messages.set(rows);
          this.totalElements.set(total);
          this.messagesLoading.set(false);
        },
        error: () => {
          if (generation !== this.requestGeneration) {
            return;
          }
          this.messages.set([]);
          this.totalElements.set(0);
          this.messagesErrorKey.set('mailMessages.list.loadError');
          this.messagesLoading.set(false);
        },
      });
  }

  private clearMessages(): void {
    this.requestGeneration += 1;
    this.messages.set([]);
    this.messagesLoading.set(false);
    this.messagesErrorKey.set(null);
    this.totalElements.set(0);
  }

  private updateQuery(next: MailMessagesQuery, replaceUrl = false): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: serializeMailMessagesQuery(next),
      replaceUrl,
    });
  }

  private syncForm(query: MailMessagesQuery): void {
    this.form.setValue(
      {
        sender: query.sender ?? '',
        subject: query.subject ?? '',
        from: isoToLocalMinute(query.from),
        to: isoToLocalMinute(query.to),
      },
      { emitEvent: false },
    );
    this.form.markAsPristine();
    this.form.markAsUntouched();
    this.submitted.set(false);
  }
}
