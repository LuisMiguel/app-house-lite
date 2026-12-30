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
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import {
  mailLastErrorHintKey,
  mailLastErrorKey,
  mailStatusKey,
  mailStatusTone,
  normalizeMailAccount,
  type MailAccount,
} from './mail-account';
import { MailboxApiService } from './mailbox-api.service';

export interface MailAccountDetailDialogData {
  readonly accountId: number;
  readonly groupName: string | null;
  readonly groupFallbackKey: string;
}

@Component({
  selector: 'app-mail-account-detail-dialog',
  imports: [
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    MatButtonModule,
    MatDialogModule,
    RouterLink,
    TranslocoPipe,
  ],
  template: `
    <h2 mat-dialog-title>{{ 'mailbox.detail.title' | transloco }}</h2>
    <mat-dialog-content class="app-mail-account-detail" tabindex="0">
      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="load()" />
      } @else if (account(); as current) {
        <dl class="app-mail-account-detail__list">
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.name' | transloco }}</dt>
            <dd>
              @if (current.name) {
                {{ current.name }}
              } @else {
                {{ 'mailbox.values.empty' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.email' | transloco }}</dt>
            <dd>
              @if (current.email) {
                {{ current.email }}
              } @else {
                {{ 'mailbox.values.empty' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.description' | transloco }}</dt>
            <dd>
              @if (current.description) {
                {{ current.description }}
              } @else {
                {{ 'mailbox.values.empty' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.group' | transloco }}</dt>
            <dd>
              @if (groupName(); as name) {
                {{ name }}
              } @else {
                {{ data.groupFallbackKey | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.status' | transloco }}</dt>
            <dd>
              <span class="app-mail-status" [class]="statusClass(current)">
                {{ statusKey(current.status) | transloco }}
              </span>
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.createdAt' | transloco }}</dt>
            <dd>
              @if (current.createdAt) {
                {{ current.createdAt | localizedDate }}
              } @else {
                {{ 'mailbox.values.empty' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.connectedAt' | transloco }}</dt>
            <dd>
              @if (current.connectedAt) {
                {{ current.connectedAt | localizedDate }}
              } @else {
                {{ 'mailbox.values.empty' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.lastError' | transloco }}</dt>
            <dd>
              @if (lastErrorKey(current); as key) {
                <span>{{ key | transloco }}</span>
                @if (lastErrorHintKey(current); as hint) {
                  <span class="app-mail-account-detail__hint">{{ hint | transloco }}</span>
                }
              } @else {
                {{ 'mailbox.values.empty' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-account-detail__item">
            <dt>{{ 'mailbox.detail.lastErrorAt' | transloco }}</dt>
            <dd>
              @if (current.lastErrorAt) {
                {{ current.lastErrorAt | localizedDate }}
              } @else {
                {{ 'mailbox.values.empty' | transloco }}
              }
            </dd>
          </div>
        </dl>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      @if (account(); as current) {
        <a
          mat-button
          [routerLink]="['/mantenimiento/correo/mensajes']"
          [queryParams]="{ account: current.id }"
          [attr.aria-label]="
            'mailbox.actions.messagesAria' | transloco: { name: accountLabel(current) }
          "
        >
          {{ 'mailbox.detail.messages' | transloco }}
        </a>
      }
      <button mat-button type="button" (click)="close()">
        {{ 'mailbox.detail.close' | transloco }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .app-mail-account-detail {
      min-width: 0;
    }

    .app-mail-account-detail__list {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
    }

    .app-mail-account-detail__item {
      min-width: 0;
    }

    .app-mail-account-detail__item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-mail-account-detail__item dd {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-account-detail__hint {
      font-size: 0.875rem;
      opacity: 0.8;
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
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MailAccountDetailDialogComponent implements OnInit {
  protected readonly data = inject<MailAccountDetailDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<MailAccountDetailDialogComponent>>(MatDialogRef);
  private readonly mailboxApi = inject(MailboxApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly account = signal<MailAccount | null>(null);
  protected readonly groupName = signal<string | null>(this.data.groupName);
  protected readonly statusKey = mailStatusKey;

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    this.account.set(null);
    this.mailboxApi
      .get(this.data.accountId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (raw) => {
          const normalized = normalizeMailAccount(raw);
          if (normalized === null) {
            this.errorKey.set('mailbox.states.detailLoadError');
          } else {
            this.account.set(normalized);
          }
          this.loading.set(false);
        },
        error: (error: unknown) => {
          if (shouldCloseDialogOnError(error)) {
            this.dialogRef.close();
            return;
          }
          this.errorKey.set('mailbox.states.detailLoadError');
          this.loading.set(false);
        },
      });
  }

  protected statusClass(account: MailAccount): string {
    return `app-mail-status app-mail-status--${mailStatusTone(account.status)}`;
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

  protected accountLabel(account: MailAccount): string {
    return account.name.length > 0 ? account.name : String(account.id);
  }

  protected close(): void {
    this.dialogRef.close();
  }
}
