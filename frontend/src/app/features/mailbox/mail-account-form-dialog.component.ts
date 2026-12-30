import { HttpContext } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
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
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { TranslocoPipe } from '@jsverse/transloco';

import type { CreateMailAccountRequest } from '../../core/api/generated/models/create-mail-account-request';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import { FIELD_ERRORS_CONTROL, OPTIMISTIC_LOCK_RELOAD } from '../../core/errors/error-context';
import { ServerFieldErrorsService } from '../../core/errors/server-field-errors.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { FieldErrorComponent } from '../../shared/forms/field-error/field-error.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import { UserGroupSelectComponent } from '../users/user-group-select.component';
import {
  editStatusOptions,
  mailAccountEditVersionKey,
  mailStatusKey,
  type MailAccount,
  type MailAccountStatus,
} from './mail-account';
import { MailboxApiService } from './mailbox-api.service';

const NAME_MAX_LENGTH = 120;
const EMAIL_MAX_LENGTH = 320;
const DESCRIPTION_MAX_LENGTH = 500;

export type MailAccountFormDialogData =
  | { readonly mode: 'create'; readonly groups: readonly GroupTreeNodeResponse[] }
  | { readonly mode: 'edit'; readonly account: MailAccount };

function nonBlankValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'string' && value.trim().length > 0 ? null : { required: true };
}

function isEmailWhitespace(char: string): boolean {
  return (
    char === ' ' ||
    char === '\t' ||
    char === '\n' ||
    char === '\u000B' ||
    char === '\f' ||
    char === '\r'
  );
}

function hasSurroundedDot(value: string, start: number, end: number): boolean {
  if (end - start < 3) {
    return false;
  }
  for (let index = start + 1; index < end - 1; index += 1) {
    if (value.charAt(index) === '.') {
      return true;
    }
  }
  return false;
}

function isValidEmailFormat(value: string): boolean {
  const trimmed = value.trim();
  const length = trimmed.length;
  if (length === 0) {
    return false;
  }
  let atIndex = -1;
  for (let index = 0; index < length; index += 1) {
    const char = trimmed.charAt(index);
    if (isEmailWhitespace(char)) {
      return false;
    }
    if (char === '@') {
      if (atIndex !== -1) {
        return false;
      }
      atIndex = index;
    }
  }
  if (atIndex <= 0 || atIndex === length - 1) {
    return false;
  }
  return hasSurroundedDot(trimmed, atIndex + 1, length);
}

function emailFormatValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = control.value;
  if (typeof value !== 'string' || value.trim().length === 0) {
    return null;
  }
  return isValidEmailFormat(value) ? null : { pattern: true };
}

function groupValidator(control: AbstractControl<number | null>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'number' && Number.isInteger(value) && value >= 1
    ? null
    : { required: true };
}

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

function initialEditStatus(account: MailAccount): MailAccountStatus {
  const options = editStatusOptions(account);
  if ((options as readonly string[]).includes(account.status)) {
    return account.status as MailAccountStatus;
  }
  return options[0] ?? 'DISABLED';
}

@Component({
  selector: 'app-mail-account-form-dialog',
  imports: [
    FieldErrorComponent,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    ReactiveFormsModule,
    TranslocoPipe,
    UserGroupSelectComponent,
  ],
  template: `
    <form class="app-mail-account-form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h2 mat-dialog-title>{{ titleKey | transloco }}</h2>
      <mat-dialog-content class="app-mail-account-form__content">
        <div class="app-mail-account-form__field">
          <mat-form-field appearance="outline">
            <mat-label>{{ 'mailbox.form.name' | transloco }}</mat-label>
            <input matInput type="text" formControlName="name" autocomplete="off" />
          </mat-form-field>
          <app-field-error [control]="form.controls.name" />
        </div>
        <div class="app-mail-account-form__field">
          <mat-form-field appearance="outline">
            <mat-label>{{ 'mailbox.form.email' | transloco }}</mat-label>
            <input
              matInput
              type="email"
              formControlName="email"
              autocomplete="email"
              [readonly]="!isCreate"
            />
            @if (!isCreate) {
              <mat-hint>{{ 'mailbox.form.emailReadonly' | transloco }}</mat-hint>
            }
          </mat-form-field>
          @if (isCreate) {
            <app-field-error [control]="form.controls.email" />
          }
        </div>
        <div class="app-mail-account-form__field">
          <mat-form-field appearance="outline">
            <mat-label>{{ 'mailbox.form.description' | transloco }}</mat-label>
            <textarea matInput formControlName="description" rows="3"></textarea>
          </mat-form-field>
          <app-field-error [control]="form.controls.description" />
        </div>
        @if (isCreate) {
          <div class="app-mail-account-form__field">
            <app-user-group-select
              [nodes]="createGroups"
              [selectedId]="selectedGroupId()"
              labelKey="mailbox.form.group"
              ariaLabelKey="mailbox.form.groupAria"
              (selectionChange)="onGroupChange($event)"
            />
            <app-field-error [control]="form.controls.groupId" />
          </div>
        } @else {
          <div class="app-mail-account-form__field">
            <mat-form-field appearance="outline">
              <mat-label>{{ 'mailbox.form.status' | transloco }}</mat-label>
              <mat-select
                formControlName="status"
                [attr.aria-label]="'mailbox.form.statusAria' | transloco"
              >
                @for (option of statusOptions; track option) {
                  <mat-option [value]="option">{{ statusKey(option) | transloco }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
            <app-field-error [control]="form.controls.status" />
          </div>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" (click)="cancel()">
          {{ 'shared.actions.cancel' | transloco }}
        </button>
        <button mat-flat-button type="submit" [disabled]="saving()">
          {{ submitLabelKey() | transloco }}
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .app-mail-account-form__content {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
    }

    .app-mail-account-form__field {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MailAccountFormDialogComponent {
  protected readonly data = inject<MailAccountFormDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<MailAccountFormDialogComponent, MailAccountResponse>>(
    MatDialogRef,
  );
  private readonly mailboxApi = inject(MailboxApiService);
  private readonly editVersion = inject(EditVersionService);
  private readonly serverFieldErrors = inject(ServerFieldErrorsService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly saving = signal(false);
  protected readonly selectedGroupId = signal<number | null>(null);
  protected readonly statusKey = mailStatusKey;
  protected readonly isCreate = this.data.mode === 'create';
  private readonly version = signal<number | null>(null);

  protected readonly titleKey =
    this.data.mode === 'edit' ? 'mailbox.form.editTitle' : 'mailbox.form.createTitle';

  protected readonly createGroups: readonly GroupTreeNodeResponse[] =
    this.data.mode === 'create' ? this.data.groups : [];

  protected readonly statusOptions: readonly MailAccountStatus[] =
    this.data.mode === 'edit' ? editStatusOptions(this.data.account) : [];

  protected readonly form = new FormGroup({
    name: new FormControl(this.data.mode === 'edit' ? this.data.account.name : '', {
      nonNullable: true,
      validators: [nonBlankValidator, Validators.maxLength(NAME_MAX_LENGTH)],
    }),
    email: new FormControl(this.data.mode === 'edit' ? (this.data.account.email ?? '') : '', {
      nonNullable: true,
      validators:
        this.data.mode === 'create'
          ? [nonBlankValidator, Validators.maxLength(EMAIL_MAX_LENGTH), emailFormatValidator]
          : [],
    }),
    description: new FormControl(
      this.data.mode === 'edit' ? (this.data.account.description ?? '') : '',
      {
        nonNullable: true,
        validators: [Validators.maxLength(DESCRIPTION_MAX_LENGTH)],
      },
    ),
    groupId: new FormControl<number | null>(null, {
      validators: this.data.mode === 'create' ? [groupValidator] : [],
    }),
    status: new FormControl<MailAccountStatus>(
      this.data.mode === 'edit' ? initialEditStatus(this.data.account) : 'PENDING_AUTH',
      { nonNullable: true },
    ),
  });

  protected readonly submitLabelKey = computed(() => {
    if (this.saving()) {
      return 'mailbox.form.saving';
    }
    return this.data.mode === 'edit' ? 'mailbox.form.save' : 'mailbox.form.create';
  });

  constructor() {
    if (this.data.mode === 'edit') {
      const key = mailAccountEditVersionKey(this.data.account.id);
      let current = this.editVersion.get(key);
      if (current === null && isValidVersion(this.data.account.version)) {
        this.editVersion.set(key, this.data.account.version);
        current = this.data.account.version;
      }
      this.version.set(current);
    }
  }

  protected onGroupChange(value: number | null): void {
    const control = this.form.controls.groupId;
    this.selectedGroupId.set(value);
    control.setValue(value);
    control.markAsTouched();
    this.serverFieldErrors.clear(control);
  }

  protected cancel(): void {
    this.dialogRef.close();
  }

  protected submit(): void {
    if (this.saving()) {
      return;
    }
    this.clearServerErrors();
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const values = this.form.getRawValue();
    const name = values.name.trim();
    const description = values.description.trim();
    this.saving.set(true);

    if (this.data.mode === 'create') {
      const groupId = values.groupId;
      if (groupId === null) {
        this.saving.set(false);
        return;
      }
      const body: CreateMailAccountRequest = {
        name,
        email: values.email.trim(),
        ...(description.length > 0 ? { description } : {}),
        groupId,
      };
      const context = new HttpContext().set(FIELD_ERRORS_CONTROL, this.form);
      this.mailboxApi
        .create(body, context)
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: (saved) => this.handleSuccess(saved),
          error: (error: unknown) => this.handleError(error),
        });
      return;
    }

    const account = this.data.account;
    const key = mailAccountEditVersionKey(account.id);
    const version = this.version() ?? this.editVersion.get(key);
    if (version === null || !isValidVersion(version)) {
      this.saving.set(false);
      this.reloadVersion(account.id);
      return;
    }
    const payload = this.editVersion.withVersion(key, {
      name,
      ...(description.length > 0 ? { description } : {}),
      status: values.status,
    });
    const context = new HttpContext()
      .set(FIELD_ERRORS_CONTROL, this.form)
      .set(OPTIMISTIC_LOCK_RELOAD, () => this.reloadVersion(account.id));
    this.mailboxApi
      .update(account.id, payload, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => this.handleSuccess(saved),
        error: (error: unknown) => this.handleError(error),
      });
  }

  private handleSuccess(saved: MailAccountResponse): void {
    this.saving.set(false);
    const id = this.data.mode === 'edit' ? this.data.account.id : saved.id;
    if (typeof id === 'number' && Number.isInteger(id) && id >= 1) {
      this.setVersion(id, saved.version);
    }
    this.dialogRef.close(saved);
  }

  private handleError(error: unknown): void {
    this.saving.set(false);
    if (shouldCloseDialogOnError(error)) {
      this.dialogRef.close();
    }
  }

  private reloadVersion(id: number): void {
    this.mailboxApi
      .get(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (account) => this.setVersion(id, account.version),
        error: (error: unknown) => this.handleError(error),
      });
  }

  private setVersion(id: number, version: unknown): void {
    if (!isValidVersion(version)) {
      return;
    }
    this.version.set(version);
    this.editVersion.set(mailAccountEditVersionKey(id), version);
  }

  private clearServerErrors(): void {
    this.serverFieldErrors.clear(this.form.controls.name);
    this.serverFieldErrors.clear(this.form.controls.email);
    this.serverFieldErrors.clear(this.form.controls.description);
    this.serverFieldErrors.clear(this.form.controls.groupId);
    this.serverFieldErrors.clear(this.form.controls.status);
  }
}
