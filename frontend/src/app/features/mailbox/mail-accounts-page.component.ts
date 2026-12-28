import { HttpContext, HttpErrorResponse } from '@angular/common/http';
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
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';
import { catchError, finalize, of } from 'rxjs';

import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import { AccessService } from '../../core/access.service';
import { SILENCED_ERROR_CODES } from '../../core/errors/error-context';
import { NotificationService } from '../../core/errors/notification.service';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import { ExternalNavigator } from '../../core/navigation/external-navigator.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { findNode, normalizeGroupTree } from '../groups/group-tree';
import { GroupsApiService } from '../groups/groups-api.service';
import {
  canAuthorizeMailAccount,
  mailAccountEditVersionKey,
  mailLastErrorHintKey,
  mailLastErrorKey,
  mailStatusKey,
  mailStatusTone,
  normalizeMailAccount,
  normalizeMailAccounts,
  parseMailCallback,
  type MailAccount,
} from './mail-account';
import {
  MailAccountDetailDialogComponent,
  type MailAccountDetailDialogData,
} from './mail-account-detail-dialog.component';
import {
  MailAccountFormDialogComponent,
  type MailAccountFormDialogData,
} from './mail-account-form-dialog.component';
import { MailboxApiService } from './mailbox-api.service';

const DISPLAYED_COLUMNS = [
  'name',
  'email',
  'group',
  'status',
  'connectedAt',
  'lastError',
  'actions',
] as const;
const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;
const DEFAULT_PAGE_SIZE = 20;
const MAIL_ACCOUNT_HAS_DATA_CODE = 'MAIL_ACCOUNT_HAS_DATA';

interface MailCallbackNotice {
  readonly tone: 'success' | 'error';
  readonly key: string;
  readonly hintKey: string | null;
}

function extractErrorCode(error: HttpErrorResponse): string | null {
  const payload: unknown = error.error;
  if (typeof payload === 'string') {
    try {
      const parsed: unknown = JSON.parse(payload);
      return extractErrorCodeFromObject(parsed);
    } catch {
      return null;
    }
  }
  return extractErrorCodeFromObject(payload);
}

function extractErrorCodeFromObject(payload: unknown): string | null {
  if (typeof payload !== 'object' || payload === null) {
    return null;
  }
  const code = (payload as { code?: unknown }).code;
  return typeof code === 'string' && code.length > 0 ? code : null;
}

function isNonNegativeInteger(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

@Component({
  selector: 'app-mail-accounts-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    MatButtonModule,
    MatPaginatorModule,
    MatTableModule,
    PageHeaderComponent,
    RouterLink,
    TranslocoPipe,
  ],
  template: `
    <section class="app-mail-accounts-page">
      <app-page-header titleKey="mailbox.title" subtitleKey="mailbox.subtitle" />

      @if (canWrite()) {
        <div class="app-mail-accounts-page__toolbar">
          <button mat-flat-button type="button" (click)="createAccount()">
            {{ 'mailbox.actions.create' | transloco }}
          </button>
        </div>
      }

      <p class="app-mail-accounts-page__notice" role="note">
        {{ 'mailbox.expiryNotice' | transloco }}
      </p>

      @if (callbackNotice(); as notice) {
        <div
          class="app-mail-accounts-page__callback"
          [class.app-mail-accounts-page__callback--error]="notice.tone === 'error'"
          [attr.role]="notice.tone === 'success' ? 'status' : 'alert'"
        >
          <span>{{ notice.key | transloco }}</span>
          @if (notice.hintKey; as hint) {
            <span class="app-mail-accounts-page__hint">{{ hint | transloco }}</span>
          }
        </div>
      }

      @if (!canWrite()) {
        <p class="app-mail-accounts-page__readonly" role="status">
          {{ 'mailbox.readOnly' | transloco }}
        </p>
      }

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="loadAccounts()" />
      } @else if (rows().length === 0) {
        <app-empty-state messageKey="mailbox.table.empty" />
      } @else {
        @if (viewport.isDesktop()) {
          <div class="app-mail-accounts-page__table-wrapper">
            <table
              mat-table
              class="app-mail-accounts-page__table"
              [dataSource]="rows()"
              [attr.aria-label]="'mailbox.table.label' | transloco"
            >
              <ng-container matColumnDef="name">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailbox.table.name' | transloco }}
                </th>
                <td mat-cell *matCellDef="let account">
                  @if (account.name) {
                    {{ account.name }}
                  } @else {
                    {{ 'mailbox.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="email">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailbox.table.email' | transloco }}
                </th>
                <td mat-cell *matCellDef="let account">{{ account.email ?? '' }}</td>
              </ng-container>
              <ng-container matColumnDef="group">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailbox.table.group' | transloco }}
                </th>
                <td mat-cell *matCellDef="let account">
                  @if (groupName(account); as name) {
                    {{ name }}
                  } @else {
                    {{ groupFallbackKey(account) | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="status">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailbox.table.status' | transloco }}
                </th>
                <td mat-cell *matCellDef="let account">
                  <span class="app-mail-status" [class]="statusClass(account)">
                    {{ statusKey(account.status) | transloco }}
                  </span>
                </td>
              </ng-container>
              <ng-container matColumnDef="connectedAt">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailbox.table.connectedAt' | transloco }}
                </th>
                <td mat-cell *matCellDef="let account">
                  @if (account.connectedAt) {
                    {{ account.connectedAt | localizedDate }}
                  } @else {
                    {{ 'mailbox.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="lastError">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailbox.table.lastError' | transloco }}
                </th>
                <td mat-cell *matCellDef="let account">
                  @if (lastErrorKey(account); as key) {
                    <span class="app-mail-accounts-page__error">{{ key | transloco }}</span>
                    @if (lastErrorHintKey(account); as hint) {
                      <span class="app-mail-accounts-page__hint">{{ hint | transloco }}</span>
                    }
                    @if (lastErrorDate(account); as date) {
                      <span class="app-mail-accounts-page__hint">
                        {{ date | localizedDate }}
                      </span>
                    }
                  } @else {
                    {{ 'mailbox.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="actions">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'mailbox.table.actions' | transloco }}
                </th>
                <td mat-cell *matCellDef="let account">
                  <div class="app-mail-accounts-page__actions">
                    <button
                      mat-button
                      type="button"
                      (click)="openDetail(account)"
                      [attr.aria-label]="
                        'mailbox.actions.detailAria' | transloco: { name: accountLabel(account) }
                      "
                    >
                      {{ 'mailbox.actions.detail' | transloco }}
                    </button>
                    <a
                      mat-button
                      [routerLink]="['/mantenimiento/correo/mensajes']"
                      [queryParams]="{ account: account.id }"
                      [attr.aria-label]="
                        'mailbox.actions.messagesAria'
                          | transloco: { name: accountLabel(account) }
                      "
                    >
                      {{ 'mailbox.actions.messages' | transloco }}
                    </a>
                    @if (canWrite()) {
                      @if (canAuthorize(account)) {
                        <button
                          mat-button
                          type="button"
                          (click)="connect(account)"
                          [disabled]="authorizingId() === account.id"
                          [attr.aria-label]="
                            authorizeAriaKey(account) | transloco: { name: accountLabel(account) }
                          "
                        >
                          {{ authorizeLabelKey(account) | transloco }}
                        </button>
                      }
                      <button
                        mat-button
                        type="button"
                        (click)="editAccount(account)"
                        [attr.aria-label]="
                          'mailbox.actions.editAria' | transloco: { name: accountLabel(account) }
                        "
                      >
                        {{ 'mailbox.actions.edit' | transloco }}
                      </button>
                      <button
                        mat-button
                        type="button"
                        (click)="deleteAccount(account)"
                        [attr.aria-label]="
                          'mailbox.actions.deleteAria' | transloco: { name: accountLabel(account) }
                        "
                      >
                        {{ 'mailbox.actions.delete' | transloco }}
                      </button>
                    }
                  </div>
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
              <tr mat-row *matRowDef="let account; columns: displayedColumns"></tr>
            </table>
          </div>
        } @else {
          <ul
            class="app-mail-accounts-page__cards"
            [attr.aria-label]="'mailbox.cards.label' | transloco"
          >
            @for (account of rows(); track account.id) {
              <li class="app-mail-accounts-page__card">
                <dl class="app-mail-accounts-page__card-list">
                  <div class="app-mail-accounts-page__card-item">
                    <dt>{{ 'mailbox.table.name' | transloco }}</dt>
                    <dd>
                      @if (account.name) {
                        {{ account.name }}
                      } @else {
                        {{ 'mailbox.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-mail-accounts-page__card-item">
                    <dt>{{ 'mailbox.table.email' | transloco }}</dt>
                    <dd>{{ account.email ?? '' }}</dd>
                  </div>
                  <div class="app-mail-accounts-page__card-item">
                    <dt>{{ 'mailbox.table.group' | transloco }}</dt>
                    <dd>
                      @if (groupName(account); as name) {
                        {{ name }}
                      } @else {
                        {{ groupFallbackKey(account) | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-mail-accounts-page__card-item">
                    <dt>{{ 'mailbox.table.status' | transloco }}</dt>
                    <dd>
                      <span class="app-mail-status" [class]="statusClass(account)">
                        {{ statusKey(account.status) | transloco }}
                      </span>
                    </dd>
                  </div>
                  <div class="app-mail-accounts-page__card-item">
                    <dt>{{ 'mailbox.table.connectedAt' | transloco }}</dt>
                    <dd>
                      @if (account.connectedAt) {
                        {{ account.connectedAt | localizedDate }}
                      } @else {
                        {{ 'mailbox.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-mail-accounts-page__card-item">
                    <dt>{{ 'mailbox.table.lastError' | transloco }}</dt>
                    <dd>
                      @if (lastErrorKey(account); as key) {
                        <span class="app-mail-accounts-page__error">{{ key | transloco }}</span>
                        @if (lastErrorHintKey(account); as hint) {
                          <span class="app-mail-accounts-page__hint">{{ hint | transloco }}</span>
                        }
                        @if (lastErrorDate(account); as date) {
                          <span class="app-mail-accounts-page__hint">
                            {{ date | localizedDate }}
                          </span>
                        }
                      } @else {
                        {{ 'mailbox.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                </dl>
                <div class="app-mail-accounts-page__actions">
                  <button
                    mat-button
                    type="button"
                    (click)="openDetail(account)"
                    [attr.aria-label]="
                      'mailbox.actions.detailAria' | transloco: { name: accountLabel(account) }
                    "
                  >
                    {{ 'mailbox.actions.detail' | transloco }}
                  </button>
                  <a
                    mat-button
                    [routerLink]="['/mantenimiento/correo/mensajes']"
                    [queryParams]="{ account: account.id }"
                    [attr.aria-label]="
                      'mailbox.actions.messagesAria'
                        | transloco: { name: accountLabel(account) }
                    "
                  >
                    {{ 'mailbox.actions.messages' | transloco }}
                  </a>
                  @if (canWrite()) {
                    @if (canAuthorize(account)) {
                      <button
                        mat-button
                        type="button"
                        (click)="connect(account)"
                        [disabled]="authorizingId() === account.id"
                        [attr.aria-label]="
                          authorizeAriaKey(account) | transloco: { name: accountLabel(account) }
                        "
                      >
                        {{ authorizeLabelKey(account) | transloco }}
                      </button>
                    }
                    <button
                      mat-button
                      type="button"
                      (click)="editAccount(account)"
                      [attr.aria-label]="
                        'mailbox.actions.editAria' | transloco: { name: accountLabel(account) }
                      "
                    >
                      {{ 'mailbox.actions.edit' | transloco }}
                    </button>
                    <button
                      mat-button
                      type="button"
                      (click)="deleteAccount(account)"
                      [attr.aria-label]="
                        'mailbox.actions.deleteAria' | transloco: { name: accountLabel(account) }
                      "
                    >
                      {{ 'mailbox.actions.delete' | transloco }}
                    </button>
                  }
                </div>
              </li>
            }
          </ul>
        }

        <mat-paginator
          class="app-mail-accounts-page__paginator"
          [length]="totalElements()"
          [pageIndex]="pageIndex()"
          [pageSize]="pageSize()"
          [pageSizeOptions]="pageSizeOptions"
          [attr.aria-label]="'mailbox.pagination.label' | transloco"
          (page)="onPage($event)"
        />
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-mail-accounts-page {
      min-width: 0;
    }

    .app-mail-accounts-page__notice,
    .app-mail-accounts-page__readonly {
      margin: 0 0 0.75rem;
      padding: 0.75rem 1rem;
      border-radius: 0.5rem;
      overflow-wrap: anywhere;
    }

    .app-mail-accounts-page__notice {
      border: 1px solid var(--mat-sys-outline-variant);
      background-color: var(--mat-sys-surface-container-high);
      color: var(--mat-sys-on-surface);
    }

    .app-mail-accounts-page__readonly {
      border: 1px solid var(--mat-sys-outline-variant);
      background-color: var(--mat-sys-surface-container-low);
      color: var(--mat-sys-on-surface-variant);
    }

    .app-mail-accounts-page__toolbar {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: 0.5rem;
      margin-bottom: 0.75rem;
    }

    .app-mail-accounts-page__callback {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      margin: 0 0 0.75rem;
      padding: 0.75rem 1rem;
      border-radius: 0.5rem;
      overflow-wrap: anywhere;
      border: 1px solid var(--mat-sys-primary);
      background-color: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }

    .app-mail-accounts-page__callback--error {
      border-color: var(--mat-sys-error);
      background-color: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }

    .app-mail-accounts-page__table-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-mail-accounts-page__table {
      width: 100%;
    }

    .app-mail-accounts-page__actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.25rem;
      align-items: center;
    }

    .app-mail-accounts-page__error,
    .app-mail-accounts-page__hint {
      display: block;
      overflow-wrap: anywhere;
    }

    .app-mail-accounts-page__hint {
      font-size: 0.75rem;
      opacity: 0.8;
    }

    .app-mail-accounts-page__cards {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-mail-accounts-page__card {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
      padding: 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-mail-accounts-page__card-list {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin: 0;
    }

    .app-mail-accounts-page__card-item {
      min-width: 0;
    }

    .app-mail-accounts-page__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-mail-accounts-page__card-item dd {
      display: flex;
      flex-direction: column;
      gap: 0.125rem;
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-status {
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

    .app-mail-status--neutral {
      background-color: var(--mat-sys-surface-variant);
      color: var(--mat-sys-on-surface-variant);
    }

    .app-mail-status--success {
      background-color: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }

    .app-mail-status--error {
      background-color: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }

    .app-mail-status--muted {
      background-color: var(--mat-sys-surface-container-highest);
      color: var(--mat-sys-on-surface);
      border: 1px solid var(--mat-sys-outline);
    }

    .app-mail-accounts-page__paginator {
      margin-top: 0.75rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MailAccountsPageComponent implements OnInit {
  private readonly mailboxApi = inject(MailboxApiService);
  private readonly groupsApi = inject(GroupsApiService);
  private readonly dialog = inject(MatDialog);
  private readonly access = inject(AccessService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly externalNavigator = inject(ExternalNavigator);
  private readonly notifications = inject(NotificationService);
  private readonly confirmDialog = inject(ConfirmDialogService);
  private readonly editVersion = inject(EditVersionService);

  protected readonly viewport = inject(ViewportService);
  protected readonly displayedColumns = DISPLAYED_COLUMNS;
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly statusKey = mailStatusKey;

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly rows = signal<readonly MailAccount[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = signal(DEFAULT_PAGE_SIZE);
  protected readonly canWrite = computed(() => this.access.canWrite('mailbox'));
  protected readonly authorizingId = signal<number | null>(null);
  protected readonly callbackNotice = signal<MailCallbackNotice | null>(null);

  private readonly groups = signal<readonly GroupTreeNodeResponse[]>([]);
  private readonly groupTree = computed(() => normalizeGroupTree(this.groups()));

  ngOnInit(): void {
    this.loadGroups();
    this.handleCallback();
    this.loadAccounts();
  }

  protected loadAccounts(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    this.mailboxApi
      .list(this.pageIndex(), this.pageSize())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          const accounts = normalizeMailAccounts(page.content);
          this.rows.set(accounts);
          const total = page.totalElements;
          this.totalElements.set(
            typeof total === 'number' && Number.isFinite(total) && total >= 0
              ? total
              : accounts.length,
          );
          this.loading.set(false);
        },
        error: () => {
          this.rows.set([]);
          this.totalElements.set(0);
          this.errorKey.set('mailbox.states.loadError');
          this.loading.set(false);
        },
      });
  }

  protected onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.loadAccounts();
  }

  protected openDetail(account: MailAccount): void {
    this.dialog.open<MailAccountDetailDialogComponent, MailAccountDetailDialogData>(
      MailAccountDetailDialogComponent,
      {
        data: {
          accountId: account.id,
          groupName: this.groupName(account),
          groupFallbackKey: this.groupFallbackKey(account),
        },
        width: 'min(40rem, 95vw)',
        autoFocus: 'dialog',
        restoreFocus: true,
      },
    );
  }

  protected createAccount(): void {
    const ref = this.dialog.open<
      MailAccountFormDialogComponent,
      MailAccountFormDialogData
    >(MailAccountFormDialogComponent, {
      data: { mode: 'create', groups: this.groups() },
      width: 'min(36rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
    ref
      ?.afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((saved) => {
        if (saved) {
          this.refreshAfterMutation();
        }
      });
  }

  protected editAccount(account: MailAccount): void {
    const ref = this.dialog.open<
      MailAccountFormDialogComponent,
      MailAccountFormDialogData
    >(MailAccountFormDialogComponent, {
      data: { mode: 'edit', account },
      width: 'min(36rem, 95vw)',
      autoFocus: 'dialog',
      restoreFocus: true,
    });
    ref
      ?.afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((saved) => {
        if (saved) {
          this.refreshAfterMutation();
        }
      });
  }

  protected deleteAccount(account: MailAccount): void {
    this.confirmDialog
      .confirm({
        titleKey: 'mailbox.delete.confirmTitle',
        messageKey: 'mailbox.delete.confirmMessage',
        confirmKey: 'mailbox.delete.confirm',
        cancelKey: 'shared.actions.cancel',
        confirmTone: 'warn',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (confirmed) {
          this.performDelete(account);
        }
      });
  }

  protected connect(account: MailAccount): void {
    if (this.authorizingId() !== null) {
      return;
    }
    this.authorizingId.set(account.id);
    this.mailboxApi
      .authorize(account.id)
      .pipe(
        finalize(() => this.authorizingId.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (response) => {
          const navigated = this.externalNavigator.navigate(response.authorizationUrl);
          if (!navigated) {
            this.notifications.showErrorKey('mailbox.errors.invalidAuthorizationUrl');
          }
        },
        error: () => {
          // Centralized error interceptor shows the error and does not navigate.
        },
      });
  }

  protected canAuthorize(account: MailAccount): boolean {
    return canAuthorizeMailAccount(account.status);
  }

  protected authorizeLabelKey(account: MailAccount): string {
    return account.status === 'PENDING_AUTH'
      ? 'mailbox.actions.connect'
      : 'mailbox.actions.reconnect';
  }

  protected authorizeAriaKey(account: MailAccount): string {
    return account.status === 'PENDING_AUTH'
      ? 'mailbox.actions.connectAria'
      : 'mailbox.actions.reconnectAria';
  }

  protected statusClass(account: MailAccount): string {
    return `app-mail-status app-mail-status--${mailStatusTone(account.status)}`;
  }

  protected groupName(account: MailAccount): string | null {
    if (account.groupId === null) {
      return null;
    }
    return findNode(this.groupTree(), account.groupId)?.name ?? null;
  }

  protected groupFallbackKey(account: MailAccount): string {
    return account.groupId === null ? 'mailbox.group.none' : 'mailbox.group.unavailable';
  }

  protected lastErrorKey(account: MailAccount): string | null {
    if (account.lastErrorMessage !== null) {
      return mailLastErrorKey(account.lastErrorMessage);
    }
    return account.status === 'ERROR' ? mailLastErrorKey(null) : null;
  }

  protected lastErrorHintKey(account: MailAccount): string | null {
    return mailLastErrorHintKey(account.lastErrorMessage);
  }

  protected lastErrorDate(account: MailAccount): string | null {
    return account.status === 'ERROR' ? account.lastErrorAt : null;
  }

  protected accountLabel(account: MailAccount): string {
    return account.name.length > 0 ? account.name : String(account.id);
  }

  private handleCallback(): void {
    const callback = parseMailCallback(this.route.snapshot.queryParamMap);
    if (callback.result === null) {
      return;
    }
    if (callback.result === 'CONNECTED') {
      this.callbackNotice.set({
        tone: 'success',
        key: 'mailbox.callback.connected',
        hintKey: null,
      });
    } else if (callback.result === 'DENIED') {
      this.callbackNotice.set({
        tone: 'error',
        key: 'mailbox.callback.denied',
        hintKey: null,
      });
    } else {
      this.callbackNotice.set({
        tone: 'error',
        key: 'mailbox.callback.error',
        hintKey: null,
      });
      if (callback.accountId !== null) {
        this.loadCallbackCause(callback.accountId);
      }
    }
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {},
      replaceUrl: true,
    });
  }

  private loadCallbackCause(accountId: number): void {
    this.mailboxApi
      .get(accountId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (raw) => {
          const account = normalizeMailAccount(raw);
          const reason = account?.lastErrorMessage ?? null;
          if (reason === null) {
            return;
          }
          this.callbackNotice.set({
            tone: 'error',
            key: mailLastErrorKey(reason),
            hintKey: mailLastErrorHintKey(reason),
          });
        },
        error: () => {
          // Keep the generic callback message; the interceptor handles the error.
        },
      });
  }

  private performDelete(account: MailAccount): void {
    const context = new HttpContext().set(SILENCED_ERROR_CODES, [MAIL_ACCOUNT_HAS_DATA_CODE]);
    this.mailboxApi
      .remove(account.id, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.editVersion.clear(mailAccountEditVersionKey(account.id));
          this.refreshAfterDelete();
        },
        error: (error: unknown) => this.handleDeleteError(error, account),
      });
  }

  private handleDeleteError(error: unknown, account: MailAccount): void {
    if (
      !(error instanceof HttpErrorResponse) ||
      error.status !== 409 ||
      extractErrorCode(error) !== MAIL_ACCOUNT_HAS_DATA_CODE
    ) {
      return;
    }
    if (account.status === 'DISABLED') {
      this.notifications.showErrorKey('mailbox.delete.hasDataAlreadyDisabled');
      return;
    }
    this.confirmDialog
      .confirm({
        titleKey: 'mailbox.delete.hasDataTitle',
        messageKey: 'mailbox.delete.hasDataMessage',
        confirmKey: 'mailbox.delete.disable',
        cancelKey: 'shared.actions.cancel',
        confirmTone: 'warn',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (confirmed) {
          this.disableAccount(account);
        }
      });
  }

  private disableAccount(account: MailAccount): void {
    const key = mailAccountEditVersionKey(account.id);
    const version = this.editVersion.get(key) ?? account.version;
    if (isNonNegativeInteger(version)) {
      this.sendDisable(account, account.name, version);
      return;
    }
    this.mailboxApi
      .get(account.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (raw) => {
          const current = normalizeMailAccount(raw);
          if (current === null || !isNonNegativeInteger(current.version)) {
            this.notifications.showErrorKey('mailbox.states.loadError');
            return;
          }
          this.sendDisable(account, current.name, current.version);
        },
        error: () => {
          // Centralized error interceptor handles the failure.
        },
      });
  }

  private sendDisable(account: MailAccount, name: string, version: number): void {
    this.mailboxApi
      .update(account.id, { name, status: 'DISABLED', version })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => {
          if (isNonNegativeInteger(saved.version)) {
            this.editVersion.set(mailAccountEditVersionKey(account.id), saved.version);
          }
          this.refreshAfterMutation();
        },
        error: () => {
          // Centralized error interceptor handles the failure.
        },
      });
  }

  private refreshAfterMutation(): void {
    this.loadGroups();
    this.loadAccounts();
  }

  private refreshAfterDelete(): void {
    if (this.rows().length <= 1 && this.pageIndex() > 0) {
      this.pageIndex.set(this.pageIndex() - 1);
    }
    this.refreshAfterMutation();
  }

  private loadGroups(): void {
    this.groupsApi
      .tree()
      .pipe(
        catchError(() => of([])),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((groups) => {
        this.groups.set(groups ?? []);
      });
  }
}
