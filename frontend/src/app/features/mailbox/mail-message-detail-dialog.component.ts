import { HttpContext, HttpErrorResponse } from '@angular/common/http';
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
import { TranslocoPipe, TranslocoService } from '@jsverse/transloco';

import { readErrorBody } from '../../core/errors/error-body';
import { SILENCED_ERROR_CODES } from '../../core/errors/error-context';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { FileSaverService } from '../../core/navigation/file-saver.service';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import {
  attachmentStatusKey,
  attachmentStatusTone,
  formatAttachmentSize,
  normalizeMailMessageDetail,
  sanitizeAttachmentFilename,
  type MailMessageAttachment,
  type MailMessageDetail,
} from './mail-message';
import { MailboxApiService } from './mailbox-api.service';

export interface MailMessageDetailDialogData {
  readonly messageId: number;
}

const ATTACHMENT_DOWNLOAD_TIMEOUT = 'ATTACHMENT_DOWNLOAD_TIMEOUT';
const MAIL_ACCOUNT_NOT_AVAILABLE = 'MAIL_ACCOUNT_NOT_AVAILABLE';
const SILENCED_DOWNLOAD_CODES: readonly string[] = [
  ATTACHMENT_DOWNLOAD_TIMEOUT,
  MAIL_ACCOUNT_NOT_AVAILABLE,
];

const DATE_TIME_FORMAT: Intl.DateTimeFormatOptions = {
  dateStyle: 'medium',
  timeStyle: 'medium',
};

interface AttachmentDownloadState {
  readonly progressKey: string | null;
  readonly errorKey: string | null;
}

function extractErrorCode(error: unknown): Promise<string | null> {
  if (!(error instanceof HttpErrorResponse)) {
    return Promise.resolve(null);
  }
  return readErrorBody(error).then((body) => {
    const code = body?.code;
    return typeof code === 'string' && code.length > 0 ? code : null;
  });
}

@Component({
  selector: 'app-mail-message-detail-dialog',
  imports: [
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    MatButtonModule,
    MatDialogModule,
    TranslocoPipe,
  ],
  template: `
    <h2 mat-dialog-title>{{ 'mailMessages.detail.title' | transloco }}</h2>
    <mat-dialog-content class="app-mail-message-detail" tabindex="0">
      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="load()" />
      } @else if (detail(); as message) {
        <dl class="app-mail-message-detail__meta">
          <div class="app-mail-message-detail__meta-item">
            <dt>{{ 'mailMessages.detail.sender' | transloco }}</dt>
            <dd>
              @if (message.sender) {
                {{ message.sender }}
              } @else {
                {{ 'mailMessages.values.empty' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-message-detail__meta-item">
            <dt>{{ 'mailMessages.detail.recipients' | transloco }}</dt>
            <dd>
              @if (message.recipients.length > 0) {
                <ul class="app-mail-message-detail__recipients">
                  @for (recipient of message.recipients; track $index) {
                    <li>{{ recipient }}</li>
                  }
                </ul>
              } @else {
                {{ 'mailMessages.detail.noRecipients' | transloco }}
              }
            </dd>
          </div>
          <div class="app-mail-message-detail__meta-item">
            <dt>{{ 'mailMessages.detail.subject' | transloco }}</dt>
            <dd>{{ subjectText(message) }}</dd>
          </div>
          <div class="app-mail-message-detail__meta-item">
            <dt>{{ 'mailMessages.detail.receivedAt' | transloco }}</dt>
            <dd>
              @if (message.receivedAt) {
                {{ message.receivedAt | localizedDate: dateTimeFormat }}
              } @else {
                {{ 'mailMessages.values.empty' | transloco }}
              }
            </dd>
          </div>
          @if (message.readAt) {
            <div class="app-mail-message-detail__meta-item">
              <dt>{{ 'mailMessages.detail.readAt' | transloco }}</dt>
              <dd>{{ message.readAt | localizedDate: dateTimeFormat }}</dd>
            </div>
          }
          <div class="app-mail-message-detail__meta-item">
            <dt>{{ 'mailMessages.list.attachments' | transloco }}</dt>
            <dd>
              {{
                (hasAttachments(message)
                  ? 'mailMessages.list.withAttachments'
                  : 'mailMessages.list.withoutAttachments'
                ) | transloco
              }}
            </dd>
          </div>
        </dl>

        <section
          class="app-mail-message-detail__attachments"
          [attr.aria-label]="'mailMessages.detail.attachments' | transloco"
        >
          <h3 class="app-mail-message-detail__title">
            {{ 'mailMessages.detail.attachments' | transloco }}
          </h3>

          @if (message.attachments.length === 0) {
            <p class="app-mail-message-detail__no-attachments">
              {{ 'mailMessages.detail.noAttachments' | transloco }}
            </p>
          } @else {
            <ul class="app-mail-message-detail__list">
              @for (attachment of message.attachments; track attachment.id) {
                <li
                  class="app-mail-message-detail__attachment"
                  [attr.aria-busy]="isDownloading(attachment.id) ? 'true' : null"
                >
                  <dl class="app-mail-message-detail__attachment-meta">
                    <div class="app-mail-message-detail__meta-item">
                      <dt>{{ 'mailMessages.detail.filename' | transloco }}</dt>
                      <dd>{{ attachmentName(attachment) }}</dd>
                    </div>
                    <div class="app-mail-message-detail__meta-item">
                      <dt>{{ 'mailMessages.detail.mimeType' | transloco }}</dt>
                      <dd>{{ attachmentMime(attachment) }}</dd>
                    </div>
                    <div class="app-mail-message-detail__meta-item">
                      <dt>{{ 'mailMessages.detail.size' | transloco }}</dt>
                      <dd>
                        @if (attachmentSize(attachment); as size) {
                          {{ size }}
                        } @else {
                          {{ 'mailMessages.values.empty' | transloco }}
                        }
                      </dd>
                    </div>
                    <div class="app-mail-message-detail__meta-item">
                      <dt>{{ 'mailMessages.detail.status' | transloco }}</dt>
                      <dd>
                        <span class="app-mail-status" [class]="statusClass(attachment.status)">
                          {{ statusKey(attachment.status) | transloco }}
                        </span>
                      </dd>
                    </div>
                  </dl>

                  <div class="app-mail-message-detail__attachment-actions">
                    <button
                      mat-stroked-button
                      type="button"
                      [disabled]="isDownloading(attachment.id)"
                      [attr.aria-label]="
                        'mailMessages.detail.downloadAria'
                          | transloco: { name: attachmentName(attachment) }
                      "
                      (click)="download(attachment)"
                    >
                      {{ 'mailMessages.detail.download' | transloco }}
                    </button>
                  </div>

                  @if (downloadState(attachment.id); as state) {
                    @if (state.progressKey; as progressKey) {
                      <p
                        class="app-mail-message-detail__progress"
                        role="status"
                        aria-live="polite"
                        aria-busy="true"
                      >
                        {{ progressKey | transloco }}
                      </p>
                    }
                    @if (state.errorKey; as downloadError) {
                      <p class="app-mail-message-detail__error" role="alert">
                        {{ downloadError | transloco }}
                      </p>
                      <button
                        mat-button
                        type="button"
                        [attr.aria-label]="
                          'mailMessages.detail.retryAria'
                            | transloco: { name: attachmentName(attachment) }
                        "
                        (click)="download(attachment)"
                      >
                        {{ 'mailMessages.detail.retry' | transloco }}
                      </button>
                    }
                  }
                </li>
              }
            </ul>
          }
        </section>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="close()">
        {{ 'mailMessages.detail.close' | transloco }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .app-mail-message-detail {
      min-width: 0;
    }

    .app-mail-message-detail__meta {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem 1.5rem;
      margin: 0 0 1rem;
    }

    .app-mail-message-detail__meta-item {
      min-width: 0;
    }

    .app-mail-message-detail__meta-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-mail-message-detail__meta-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-message-detail__recipients {
      margin: 0;
      padding-left: 1.25rem;
    }

    .app-mail-message-detail__recipients li {
      overflow-wrap: anywhere;
    }

    .app-mail-message-detail__title {
      margin: 0 0 0.5rem;
      font-size: 1rem;
      font-weight: 600;
    }

    .app-mail-message-detail__no-attachments {
      margin: 0;
    }

    .app-mail-message-detail__list {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-mail-message-detail__attachment {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
    }

    .app-mail-message-detail__attachment-meta {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem 1.5rem;
      margin: 0;
    }

    .app-mail-message-detail__attachment-actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
    }

    .app-mail-message-detail__progress,
    .app-mail-message-detail__error {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-message-detail__progress {
      font-size: 0.875rem;
    }

    .app-mail-message-detail__error {
      color: var(--mat-sys-error);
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
export class MailMessageDetailDialogComponent implements OnInit {
  protected readonly data = inject<MailMessageDetailDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<MailMessageDetailDialogComponent>>(MatDialogRef);
  private readonly mailboxApi = inject(MailboxApiService);
  private readonly fileSaver = inject(FileSaverService);
  private readonly transloco = inject(TranslocoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly dateTimeFormat = DATE_TIME_FORMAT;
  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly detail = signal<MailMessageDetail | null>(null);
  protected readonly downloads = signal<ReadonlyMap<number, AttachmentDownloadState>>(new Map());

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loadDetail(true);
  }

  protected close(): void {
    this.dialogRef.close();
  }

  protected downloadState(id: number): AttachmentDownloadState | null {
    return this.downloads().get(id) ?? null;
  }

  protected isDownloading(id: number): boolean {
    const state = this.downloadState(id);
    return state !== null && state.progressKey !== null;
  }

  protected download(attachment: MailMessageAttachment): void {
    if (this.isDownloading(attachment.id)) {
      return;
    }
    const progressKey =
      attachment.status === 'NOT_DOWNLOADED' || attachment.status === 'PURGED'
        ? 'mailMessages.detail.progressRetrieving'
        : 'mailMessages.detail.progressDownloading';
    this.setDownloadState(attachment.id, { progressKey, errorKey: null });
    const context = new HttpContext().set(SILENCED_ERROR_CODES, SILENCED_DOWNLOAD_CODES);
    this.mailboxApi
      .downloadAttachment(attachment.id, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (blob) => {
          this.setDownloadState(attachment.id, null);
          const fallback = this.transloco.translate('mailMessages.detail.unnamed');
          this.fileSaver.save(blob, sanitizeAttachmentFilename(attachment.filename, fallback));
          this.loadDetail(false);
        },
        error: (error: unknown) => {
          void extractErrorCode(error).then((code) => {
            this.handleDownloadError(attachment.id, code);
          });
        },
      });
  }

  protected subjectText(message: MailMessageDetail): string {
    return message.subject ?? this.transloco.translate('mailMessages.noSubject');
  }

  protected attachmentName(attachment: MailMessageAttachment): string {
    return attachment.filename ?? this.transloco.translate('mailMessages.detail.unnamed');
  }

  protected attachmentMime(attachment: MailMessageAttachment): string {
    return attachment.mimeType ?? this.transloco.translate('mailMessages.detail.unknownMimeType');
  }

  protected attachmentSize(attachment: MailMessageAttachment): string | null {
    const formatted = formatAttachmentSize(attachment.sizeBytes);
    if (formatted === null) {
      return null;
    }
    return `${formatted.value} ${this.transloco.translate(formatted.unitKey)}`;
  }

  protected hasAttachments(message: MailMessageDetail): boolean {
    return message.hasAttachments || message.attachments.length > 0;
  }

  protected statusKey(status: unknown): string {
    return attachmentStatusKey(status);
  }

  protected statusClass(status: unknown): string {
    return `app-mail-status app-mail-status--${attachmentStatusTone(status)}`;
  }

  private loadDetail(showLoading: boolean): void {
    if (showLoading) {
      this.loading.set(true);
      this.detail.set(null);
    }
    this.errorKey.set(null);
    this.mailboxApi
      .getMessage(this.data.messageId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (raw) => {
          const normalized = normalizeMailMessageDetail(raw);
          if (normalized === null) {
            if (showLoading) {
              this.errorKey.set('mailMessages.detail.loadError');
            }
          } else {
            this.detail.set(normalized);
          }
          this.loading.set(false);
        },
        error: (error: unknown) => {
          if (shouldCloseDialogOnError(error)) {
            this.dialogRef.close();
            return;
          }
          if (showLoading) {
            this.detail.set(null);
            this.errorKey.set('mailMessages.detail.loadError');
          }
          this.loading.set(false);
        },
      });
  }

  private handleDownloadError(attachmentId: number, code: string | null): void {
    let errorKey: string | null = null;
    if (code === ATTACHMENT_DOWNLOAD_TIMEOUT) {
      errorKey = 'mailMessages.detail.downloadTimeout';
    } else if (code === MAIL_ACCOUNT_NOT_AVAILABLE) {
      errorKey = 'mailMessages.detail.accountUnavailable';
    }
    if (errorKey === null) {
      this.setDownloadState(attachmentId, null);
      return;
    }
    this.setDownloadState(attachmentId, { progressKey: null, errorKey });
  }

  private setDownloadState(id: number, state: AttachmentDownloadState | null): void {
    this.downloads.update((current) => {
      const next = new Map(current);
      if (state === null) {
        next.delete(id);
      } else {
        next.set(id, state);
      }
      return next;
    });
  }
}
