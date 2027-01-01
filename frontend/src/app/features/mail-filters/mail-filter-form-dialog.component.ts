import { HttpContext } from '@angular/common/http';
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
import {
  type AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  type ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import {
  MAT_DIALOG_DATA,
  MatDialog,
  type MatDialogConfig,
  MatDialogModule,
  MatDialogRef,
} from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { TranslocoPipe, TranslocoService } from '@jsverse/transloco';
import { catchError, forkJoin, map, of } from 'rxjs';

import type { CreateMailFilterRequest } from '../../core/api/generated/models/create-mail-filter-request';
import type { MailFilterCriteriaDto } from '../../core/api/generated/models/mail-filter-criteria-dto';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { ProcessorResponse } from '../../core/api/generated/models/processor-response';
import type { UpdateMailFilterRequest } from '../../core/api/generated/models/update-mail-filter-request';
import {
  FIELD_ERRORS_CONTROL,
  OPTIMISTIC_LOCK_RELOAD,
  SILENCED_ERROR_CODES,
} from '../../core/errors/error-context';
import { ServerFieldErrorsService } from '../../core/errors/server-field-errors.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { FieldErrorComponent } from '../../shared/forms/field-error/field-error.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import { isoToLocalMinute } from '../logs/logs-query';
import {
  MAIL_FILTER_ATTACHMENT_FILENAME_MAX_LENGTH,
  MAIL_FILTER_ATTACHMENT_MIME_TYPE_MAX_LENGTH,
  MAIL_FILTER_ATTACHMENT_STATES,
  MAIL_FILTER_CRITERION_MODES,
  MAIL_FILTER_DESCRIPTION_MAX_LENGTH,
  MAIL_FILTER_NAME_MAX_LENGTH,
  MAIL_FILTER_PERIODICITY_UNITS,
  MAIL_FILTER_PROCESSOR_PASSWORD_MAX_LENGTH,
  MAIL_FILTER_SENDER_MAX_LENGTH,
  MAIL_FILTER_SENDER_MODES,
  MAIL_FILTER_SUBJECT_MAX_LENGTH,
  type MailFilter,
  type MailFilterAccountOption,
  type MailFilterAttachmentState,
  mailFilterAttachmentStateKey,
  attachmentStateFromHasAttachment,
  mailFilterCriterionModeKey,
  type MailFilterCriteria,
  type MailFilterCriteriaValidation,
  type MailFilterCriterionMode,
  type MailFilterLimits,
  type MailFilterPeriodicityIssue,
  type MailFilterPeriodicityUnit,
  type MailFilterSenderMode,
  mailFilterVersionKey,
  criteriaToDto,
  extractMailFilterErrorCode,
  hasAttachmentFromAttachmentState,
  mailFilterProcessorKey,
  normalizeMailFilter,
  normalizeMailFilterAccountOptions,
  normalizeMailFilterLimits,
  periodicityFromMinutes,
  periodicityToMinutes,
  periodicityUnitKey,
  validateMailFilterCriteria,
  validateMailFilterPeriodicity,
} from './mail-filter';
import {
  MailFilterPreviewDialogComponent,
  mailFilterPreviewDialogConfig,
} from './mail-filter-preview-dialog.component';
import { MailFiltersApiService } from './mail-filters-api.service';

export type MailFilterFormDialogData =
  | { readonly mode: 'create' }
  | { readonly mode: 'edit'; readonly filter: MailFilter };

export const MAIL_FILTER_FORM_DIALOG_WIDTH = 'min(56rem, 95vw)';

export function mailFilterFormDialogConfig(
  data: MailFilterFormDialogData,
): MatDialogConfig<MailFilterFormDialogData> {
  return {
    data,
    width: MAIL_FILTER_FORM_DIALOG_WIDTH,
    maxWidth: '95vw',
    autoFocus: 'dialog',
    restoreFocus: true,
  };
}

const ERROR_FIELD_BY_CODE: Readonly<Record<string, string>> = {
  INVALID_REGEX: 'subjectValue',
  INVALID_PERIODICITY: 'periodicityValue',
  PROCESSOR_NOT_FOUND: 'processorCode',
  MAIL_FILTER_NAME_DUPLICATED: 'name',
};

const SILENCED_FILTER_ERROR_CODES: readonly string[] = Object.keys(ERROR_FIELD_BY_CODE);

interface MailFilterFormControls {
  name: FormControl<string>;
  description: FormControl<string>;
  accountId: FormControl<number | null>;
  processorCode: FormControl<string>;
  processorPassword: FormControl<string>;
  clearProcessorPassword: FormControl<boolean>;
  periodicityValue: FormControl<number | null>;
  periodicityUnit: FormControl<MailFilterPeriodicityUnit>;
  senderMode: FormControl<MailFilterSenderMode>;
  senderValue: FormControl<string>;
  subjectMode: FormControl<MailFilterCriterionMode>;
  subjectValue: FormControl<string>;
  attachmentState: FormControl<MailFilterAttachmentState>;
  attachmentFilenameMode: FormControl<MailFilterSenderMode>;
  attachmentFilenameValue: FormControl<string>;
  attachmentMimeTypeMode: FormControl<MailFilterSenderMode>;
  attachmentMimeTypeValue: FormControl<string>;
  receivedFrom: FormControl<string>;
}

type MailFilterFormGroup = FormGroup<MailFilterFormControls>;
type MailFilterFormValue = ReturnType<MailFilterFormGroup['getRawValue']>;

interface MailFilterRequestBody {
  name: string;
  description?: string;
  accountId: number;
  criteria: MailFilterCriteriaDto;
  processorCode: string;
  periodicityMinutes: number;
  processorPassword?: string;
}

function nonBlankValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'string' && value.trim().length > 0 ? null : { required: true };
}

function accountValidator(control: AbstractControl<number | null>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'number' && Number.isInteger(value) && value >= 1
    ? null
    : { required: true };
}

function processorCatalogValidator(
  processors: () => readonly string[],
): (control: AbstractControl<string>) => ValidationErrors | null {
  return (control) => {
    const value = typeof control.value === 'string' ? control.value.trim() : '';
    if (value.length === 0) {
      return null;
    }
    return processors().includes(value)
      ? null
      : { server: { code: 'PROCESSOR_NOT_FOUND' } };
  };
}

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

function isSenderMode(value: unknown): value is MailFilterSenderMode {
  return value === 'EQUALS' || value === 'CONTAINS';
}

function isSubjectMode(value: unknown): value is MailFilterCriterionMode {
  return value === 'EQUALS' || value === 'CONTAINS' || value === 'REGEX';
}

function toSenderMode(mode: MailFilterCriterionMode | undefined): MailFilterSenderMode {
  return isSenderMode(mode) ? mode : 'EQUALS';
}

function toSubjectMode(mode: MailFilterCriterionMode | undefined): MailFilterCriterionMode {
  return isSubjectMode(mode) ? mode : 'EQUALS';
}

function normalizeProcessorCodes(
  raw: readonly (ProcessorResponse | null | undefined)[] | null | undefined,
): string[] {
  if (!raw) {
    return [];
  }
  const codes: string[] = [];
  const seen = new Set<string>();
  for (const item of raw) {
    const value = typeof item?.code === 'string' ? item.code.trim() : '';
    if (value.length > 0 && !seen.has(value)) {
      seen.add(value);
      codes.push(value);
    }
  }
  return codes;
}

function normalizePeriodicityValue(value: unknown): number | null {
  return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

function criterionValue(value: string, mode: MailFilterCriterionMode): MailFilterCriteria['sender'] {
  return value.trim().length === 0 ? null : { mode, value };
}

function criteriaFromValues(values: MailFilterFormValue): MailFilterCriteria {
  return {
    sender: criterionValue(values.senderValue, values.senderMode),
    subject: criterionValue(values.subjectValue, values.subjectMode),
    hasAttachment: hasAttachmentFromAttachmentState(values.attachmentState),
    attachmentFilename: criterionValue(values.attachmentFilenameValue, values.attachmentFilenameMode),
    attachmentMimeType: criterionValue(values.attachmentMimeTypeValue, values.attachmentMimeTypeMode),
    receivedFrom: values.receivedFrom.trim().length === 0 ? null : values.receivedFrom,
  };
}

@Component({
  selector: 'app-mail-filter-form-dialog',
  imports: [
    ErrorStateComponent,
    FieldErrorComponent,
    LoadingStateComponent,
    MatButtonModule,
    MatCheckboxModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    ReactiveFormsModule,
    TranslocoPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="app-mail-filter-form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h2 mat-dialog-title>{{ titleKey | transloco }}</h2>
      <mat-dialog-content class="app-mail-filter-form__content" tabindex="0">
        @if (loading()) {
          <app-loading-state />
        } @else if (catalogsError(); as error) {
          <app-error-state [messageKey]="error" (retry)="loadCatalogs()" />
        } @else {
          @if (!isEdit) {
            <p class="app-mail-filter-form__notice" role="note">
              {{ 'mailFilters.form.createNotice' | transloco }}
            </p>
          }

          <div class="app-mail-filter-form__fields">
            <div class="app-mail-filter-form__field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'mailFilters.form.name' | transloco }}</mat-label>
                <input
                  matInput
                  type="text"
                  formControlName="name"
                  autocomplete="off"
                  [maxlength]="nameMaxLength"
                />
              </mat-form-field>
              <app-field-error [control]="form.controls.name" />
            </div>

            <div class="app-mail-filter-form__field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'mailFilters.form.description' | transloco }}</mat-label>
                <textarea
                  matInput
                  formControlName="description"
                  rows="2"
                  [maxlength]="descriptionMaxLength"
                ></textarea>
              </mat-form-field>
              <app-field-error [control]="form.controls.description" />
            </div>

            <div class="app-mail-filter-form__field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'mailFilters.form.account' | transloco }}</mat-label>
                <mat-select
                  formControlName="accountId"
                  [attr.aria-label]="'mailFilters.form.accountAria' | transloco"
                >
                  @for (account of accounts(); track account.id) {
                    <mat-option [value]="account.id">
                      @if (account.name) {
                        {{ account.name }}
                      } @else {
                        {{ 'mailFilters.values.accountFallback' | transloco: { id: account.id } }}
                      }
                    </mat-option>
                  }
                </mat-select>
              </mat-form-field>
              <app-field-error [control]="form.controls.accountId" />
              @if (selectedAccount(); as account) {
                <p class="app-mail-filter-form__group" role="note">
                  <span class="app-mail-filter-form__group-label">
                    {{ 'mailFilters.form.group' | transloco }}:
                  </span>
                  <span>
                    @if (account.groupName) {
                      {{ account.groupName }}
                    } @else if (account.groupId !== null) {
                      {{
                        'mailFilters.values.groupFallback'
                          | transloco: { id: account.groupId }
                      }}
                    } @else {
                      {{ 'mailFilters.values.empty' | transloco }}
                    }
                  </span>
                </p>
              }
            </div>

            <div class="app-mail-filter-form__field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'mailFilters.form.processor' | transloco }}</mat-label>
                <mat-select
                  formControlName="processorCode"
                  [attr.aria-label]="'mailFilters.form.processorAria' | transloco"
                >
                  @for (processor of processors(); track processor) {
                    <mat-option [value]="processor">{{ processorLabel(processor) }}</mat-option>
                  }
                </mat-select>
              </mat-form-field>
              <app-field-error [control]="form.controls.processorCode" />
              @if (processorMissing()) {
                <p class="app-mail-filter-form__warning" role="alert">
                  {{ 'mailFilters.form.processorMissing' | transloco }}
                </p>
              }
            </div>

            <div class="app-mail-filter-form__field">
              @if (isEdit) {
                <p class="app-mail-filter-form__group" role="note">
                  <span class="app-mail-filter-form__group-label">
                    {{ 'mailFilters.form.passwordStatus' | transloco }}:
                  </span>
                  <span>
                    {{
                      (hasProcessorPassword()
                        ? 'mailFilters.form.passwordConfigured'
                        : 'mailFilters.form.passwordNotConfigured') | transloco
                    }}
                  </span>
                </p>
              }
              <mat-form-field appearance="outline">
                <mat-label>
                  {{
                    (isEdit ? 'mailFilters.form.passwordNew' : 'mailFilters.form.processorPassword')
                      | transloco
                  }}
                </mat-label>
                <input
                  matInput
                  type="password"
                  formControlName="processorPassword"
                  autocomplete="new-password"
                  [maxlength]="processorPasswordMaxLength"
                  [attr.aria-label]="
                    (isEdit
                      ? 'mailFilters.form.passwordNewAria'
                      : 'mailFilters.form.processorPasswordAria') | transloco
                  "
                />
              </mat-form-field>
              <p class="app-mail-filter-form__help">
                {{
                  (isEdit && hasProcessorPassword()
                    ? 'mailFilters.form.passwordKeepHelp'
                    : 'mailFilters.form.passwordHelp') | transloco
                }}
              </p>
              <app-field-error [control]="form.controls.processorPassword" />
              @if (isEdit && hasProcessorPassword()) {
                <mat-checkbox formControlName="clearProcessorPassword">
                  {{ 'mailFilters.form.clearProcessorPassword' | transloco }}
                </mat-checkbox>
              }
              @if (validationShown() && passwordConflict()) {
                <p class="app-mail-filter-form__error" role="alert">
                  {{ 'mailFilters.form.passwordConflict' | transloco }}
                </p>
              }
            </div>

            <div class="app-mail-filter-form__field">
              <div class="app-mail-filter-form__periodicity">
                <mat-form-field appearance="outline">
                  <mat-label>{{ 'mailFilters.form.periodicityValue' | transloco }}</mat-label>
                  <input
                    matInput
                    type="number"
                    min="1"
                    step="1"
                    formControlName="periodicityValue"
                    [attr.aria-label]="'mailFilters.form.periodicityValueAria' | transloco"
                  />
                </mat-form-field>
                <mat-form-field appearance="outline">
                  <mat-label>{{ 'mailFilters.form.periodicityUnit' | transloco }}</mat-label>
                  <mat-select
                    formControlName="periodicityUnit"
                    [attr.aria-label]="'mailFilters.form.periodicityUnitAria' | transloco"
                  >
                    @for (unit of periodicityUnits; track unit) {
                      <mat-option [value]="unit">{{ periodicityUnitKey(unit) | transloco }}</mat-option>
                    }
                  </mat-select>
                </mat-form-field>
              </div>
              <p class="app-mail-filter-form__help">
                {{ 'mailFilters.form.periodicityHelp' | transloco: { min: limits().minPeriodicityMinutes } }}
              </p>
              <app-field-error [control]="form.controls.periodicityValue" />
              @if (validationShown()) {
                @if (periodicityErrorKey(); as key) {
                  <p class="app-mail-filter-form__error" role="alert">
                    {{ key | transloco: { min: limits().minPeriodicityMinutes } }}
                  </p>
                }
              }
            </div>
          </div>

          <fieldset class="app-mail-filter-form__criteria">
            <legend>{{ 'mailFilters.criteria.section' | transloco }}</legend>
            <p class="app-mail-filter-form__help">{{ 'mailFilters.criteria.help' | transloco }}</p>

            <div class="app-mail-filter-form__criterion">
              <div class="app-mail-filter-form__field">
                <mat-form-field appearance="outline">
                  <mat-label>{{ 'mailFilters.criteria.mode.label' | transloco }}</mat-label>
                  <mat-select
                    formControlName="senderMode"
                    [attr.aria-label]="'mailFilters.criteria.senderModeAria' | transloco"
                  >
                    @for (mode of senderModes; track mode) {
                      <mat-option [value]="mode">{{ modeKey(mode) | transloco }}</mat-option>
                    }
                  </mat-select>
                </mat-form-field>
              </div>
              <div class="app-mail-filter-form__field">
                <mat-form-field appearance="outline">
                  <mat-label>{{ 'mailFilters.criteria.sender' | transloco }}</mat-label>
                  <input
                    matInput
                    type="text"
                    formControlName="senderValue"
                    autocomplete="off"
                    [maxlength]="senderMaxLength"
                  />
                </mat-form-field>
                @if (validationShown() && criteriaState()?.sender === 'tooLong') {
                  <p class="app-mail-filter-form__error" role="alert">
                    {{
                      'mailFilters.validation.senderTooLong'
                        | transloco: { max: senderMaxLength }
                    }}
                  </p>
                }
              </div>
            </div>

            <div class="app-mail-filter-form__criterion">
              <div class="app-mail-filter-form__field">
                <mat-form-field appearance="outline">
                  <mat-label>{{ 'mailFilters.criteria.mode.label' | transloco }}</mat-label>
                  <mat-select
                    formControlName="subjectMode"
                    [attr.aria-label]="'mailFilters.criteria.subjectModeAria' | transloco"
                  >
                    @for (mode of subjectModes; track mode) {
                      <mat-option [value]="mode">{{ modeKey(mode) | transloco }}</mat-option>
                    }
                  </mat-select>
                </mat-form-field>
              </div>
              <div class="app-mail-filter-form__field">
                <mat-form-field appearance="outline">
                  <mat-label>{{ 'mailFilters.criteria.subject' | transloco }}</mat-label>
                  <input
                    matInput
                    type="text"
                    formControlName="subjectValue"
                    autocomplete="off"
                    [maxlength]="subjectMaxLength"
                  />
                </mat-form-field>
                <app-field-error [control]="form.controls.subjectValue" />
                @if (validationShown()) {
                  @if (criteriaState()?.subject === 'tooLong' || criteriaState()?.subject === 'invalid') {
                    @if (subjectModeState() === 'REGEX') {
                      <p class="app-mail-filter-form__error" role="alert">
                        {{ 'errors.INVALID_REGEX' | transloco }}
                      </p>
                    } @else {
                      <p class="app-mail-filter-form__error" role="alert">
                        {{
                          'mailFilters.validation.subjectTooLong'
                            | transloco: { max: subjectMaxLength }
                        }}
                      </p>
                    }
                  }
                }
              </div>
            </div>

            <div class="app-mail-filter-form__criterion">
              <div class="app-mail-filter-form__field">
                <mat-form-field appearance="outline">
                  <mat-label>{{ 'mailFilters.criteria.attachment' | transloco }}</mat-label>
                  <mat-select formControlName="attachmentState">
                    @for (state of attachmentStates; track state) {
                      <mat-option [value]="state">{{ attachmentStateKey(state) | transloco }}</mat-option>
                    }
                  </mat-select>
                </mat-form-field>
              </div>
              @if (attachmentState() === 'NO' && validationShown() && criteriaState()?.attachmentConflict) {
                <p class="app-mail-filter-form__error" role="alert">
                  {{ 'mailFilters.validation.attachmentConflict' | transloco }}
                </p>
              }
            </div>

            @if (attachmentState() !== 'NO') {
              <div class="app-mail-filter-form__criterion">
                <div class="app-mail-filter-form__field">
                  <mat-form-field appearance="outline">
                    <mat-label>{{ 'mailFilters.criteria.mode.label' | transloco }}</mat-label>
                    <mat-select
                      formControlName="attachmentFilenameMode"
                      [attr.aria-label]="'mailFilters.criteria.attachmentFilenameModeAria' | transloco"
                    >
                      @for (mode of senderModes; track mode) {
                        <mat-option [value]="mode">{{ modeKey(mode) | transloco }}</mat-option>
                      }
                    </mat-select>
                  </mat-form-field>
                </div>
                <div class="app-mail-filter-form__field">
                  <mat-form-field appearance="outline">
                    <mat-label>{{ 'mailFilters.criteria.attachmentFilename' | transloco }}</mat-label>
                    <input
                      matInput
                      type="text"
                      formControlName="attachmentFilenameValue"
                      autocomplete="off"
                      [maxlength]="attachmentFilenameMaxLength"
                    />
                  </mat-form-field>
                  @if (
                    validationShown() &&
                    criteriaState()?.attachmentFilename === 'tooLong'
                  ) {
                    <p class="app-mail-filter-form__error" role="alert">
                      {{
                        'mailFilters.validation.attachmentFilenameTooLong'
                          | transloco: { max: attachmentFilenameMaxLength }
                      }}
                    </p>
                  }
                </div>
              </div>

              <div class="app-mail-filter-form__criterion">
                <div class="app-mail-filter-form__field">
                  <mat-form-field appearance="outline">
                    <mat-label>{{ 'mailFilters.criteria.mode.label' | transloco }}</mat-label>
                    <mat-select
                      formControlName="attachmentMimeTypeMode"
                      [attr.aria-label]="'mailFilters.criteria.attachmentMimeTypeModeAria' | transloco"
                    >
                      @for (mode of senderModes; track mode) {
                        <mat-option [value]="mode">{{ modeKey(mode) | transloco }}</mat-option>
                      }
                    </mat-select>
                  </mat-form-field>
                </div>
                <div class="app-mail-filter-form__field">
                  <mat-form-field appearance="outline">
                    <mat-label>{{ 'mailFilters.criteria.attachmentMimeType' | transloco }}</mat-label>
                    <input
                      matInput
                      type="text"
                      formControlName="attachmentMimeTypeValue"
                      autocomplete="off"
                      [maxlength]="attachmentMimeTypeMaxLength"
                    />
                  </mat-form-field>
                  @if (
                    validationShown() &&
                    criteriaState()?.attachmentMimeType === 'tooLong'
                  ) {
                    <p class="app-mail-filter-form__error" role="alert">
                      {{
                        'mailFilters.validation.attachmentMimeTypeTooLong'
                          | transloco: { max: attachmentMimeTypeMaxLength }
                      }}
                    </p>
                  }
                </div>
              </div>
            }

            <div class="app-mail-filter-form__field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'mailFilters.criteria.receivedFrom' | transloco }}</mat-label>
                <input matInput type="datetime-local" step="60" formControlName="receivedFrom" />
              </mat-form-field>
            </div>

            @if (validationShown() && criteriaState()?.hasAnyCriterion === false) {
              <p class="app-mail-filter-form__error" role="alert">
                {{ 'mailFilters.validation.noCriteria' | transloco }}
              </p>
            }
          </fieldset>

          @if (!isEdit) {
            <p class="app-mail-filter-form__guide" role="note">
              {{ 'mailFilters.form.previewGuide' | transloco }}
            </p>
          }
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        @if (isEdit) {
          <button
            mat-button
            type="button"
            [disabled]="loading() || saving() || catalogsError() !== null"
            [attr.aria-label]="'mailFilters.form.previewAria' | transloco"
            (click)="openPreview()"
          >
            {{ 'mailFilters.form.preview' | transloco }}
          </button>
        } @else {
          <button
            mat-button
            type="button"
            disabled
            [attr.aria-label]="'mailFilters.form.previewAria' | transloco"
          >
            {{ 'mailFilters.form.preview' | transloco }}
          </button>
        }
        <button mat-button type="button" (click)="cancel()">
          {{ 'mailFilters.form.close' | transloco }}
        </button>
        <button
          mat-flat-button
          type="submit"
          [disabled]="saving() || loading() || catalogsError() !== null"
        >
          {{ submitLabelKey() | transloco }}
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .app-mail-filter-form {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .app-mail-filter-form__content {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      min-width: 0;
      overflow-x: hidden;
    }

    .app-mail-filter-form__fields {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(15rem, 100%), 1fr));
      gap: 0.75rem;
      min-width: 0;
    }

    .app-mail-filter-form__field {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .app-mail-filter-form__periodicity {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(8rem, 100%), 1fr));
      gap: 0.5rem;
      min-width: 0;
    }

    .app-mail-filter-form__criteria {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      min-width: 0;
      margin: 0;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
    }

    .app-mail-filter-form__criteria legend {
      padding: 0 0.25rem;
      font-weight: 600;
    }

    .app-mail-filter-form__criterion {
      display: grid;
      grid-template-columns: minmax(0, 12rem) minmax(0, 1fr);
      gap: 0.5rem;
      align-items: start;
      min-width: 0;
    }

    @media (max-width: 40rem) {
      .app-mail-filter-form__criterion {
        grid-template-columns: minmax(0, 1fr);
      }
    }

    .app-mail-filter-form__notice,
    .app-mail-filter-form__guide,
    .app-mail-filter-form__help,
    .app-mail-filter-form__group,
    .app-mail-filter-form__warning,
    .app-mail-filter-form__error {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-mail-filter-form__notice {
      padding: 0.5rem 0.75rem;
      border-radius: 0.5rem;
      background-color: var(--mat-sys-secondary-container);
      color: var(--mat-sys-on-secondary-container);
    }

    .app-mail-filter-form__help {
      font-size: 0.75rem;
      opacity: 0.8;
    }

    .app-mail-filter-form__group {
      font-size: 0.8125rem;
    }

    .app-mail-filter-form__group-label {
      font-weight: 600;
    }

    .app-mail-filter-form__warning,
    .app-mail-filter-form__error {
      font-size: 0.75rem;
      color: var(--mat-sys-error);
    }

    .app-mail-filter-form__guide {
      font-size: 0.8125rem;
      opacity: 0.8;
    }
  `,
})
export class MailFilterFormDialogComponent implements OnInit {
  protected readonly data = inject<MailFilterFormDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<MailFilterFormDialogComponent, MailFilterResponse>>(
    MatDialogRef,
  );
  private readonly api = inject(MailFiltersApiService);
  private readonly dialog = inject(MatDialog);
  private readonly editVersion = inject(EditVersionService);
  private readonly serverFieldErrors = inject(ServerFieldErrorsService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly transloco = inject(TranslocoService);

  private readonly initialFilter = this.data.mode === 'edit' ? this.data.filter : null;
  private readonly initialPeriodicity = periodicityFromMinutes(
    this.initialFilter?.periodicityMinutes ?? null,
  );

  protected readonly isEdit = this.data.mode === 'edit';
  protected readonly titleKey = this.isEdit ? 'mailFilters.form.editTitle' : 'mailFilters.form.createTitle';
  protected readonly nameMaxLength = MAIL_FILTER_NAME_MAX_LENGTH;
  protected readonly descriptionMaxLength = MAIL_FILTER_DESCRIPTION_MAX_LENGTH;
  protected readonly senderMaxLength = MAIL_FILTER_SENDER_MAX_LENGTH;
  protected readonly subjectMaxLength = MAIL_FILTER_SUBJECT_MAX_LENGTH;
  protected readonly attachmentFilenameMaxLength = MAIL_FILTER_ATTACHMENT_FILENAME_MAX_LENGTH;
  protected readonly attachmentMimeTypeMaxLength = MAIL_FILTER_ATTACHMENT_MIME_TYPE_MAX_LENGTH;
  protected readonly processorPasswordMaxLength = MAIL_FILTER_PROCESSOR_PASSWORD_MAX_LENGTH;
  protected readonly periodicityUnits = MAIL_FILTER_PERIODICITY_UNITS;
  protected readonly senderModes = MAIL_FILTER_SENDER_MODES;
  protected readonly subjectModes = MAIL_FILTER_CRITERION_MODES;
  protected readonly attachmentStates = MAIL_FILTER_ATTACHMENT_STATES;
  protected readonly periodicityUnitKey = periodicityUnitKey;
  protected readonly modeKey = mailFilterCriterionModeKey;
  protected readonly attachmentStateKey = mailFilterAttachmentStateKey;

  protected readonly processors = signal<readonly string[]>([]);

  protected readonly form: MailFilterFormGroup = new FormGroup<MailFilterFormControls>({
    name: new FormControl(this.initialFilter?.name ?? '', {
      nonNullable: true,
      validators: [nonBlankValidator, Validators.maxLength(MAIL_FILTER_NAME_MAX_LENGTH)],
    }),
    description: new FormControl(this.initialFilter?.description ?? '', {
      nonNullable: true,
      validators: [Validators.maxLength(MAIL_FILTER_DESCRIPTION_MAX_LENGTH)],
    }),
    accountId: new FormControl<number | null>(this.initialFilter?.accountId ?? null, {
      validators: [accountValidator],
    }),
    processorCode: new FormControl(this.initialFilter?.processorCode ?? '', {
      nonNullable: true,
      validators: [nonBlankValidator, processorCatalogValidator(() => this.processors())],
    }),
    processorPassword: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(MAIL_FILTER_PROCESSOR_PASSWORD_MAX_LENGTH)],
    }),
    clearProcessorPassword: new FormControl(false, { nonNullable: true }),
    periodicityValue: new FormControl<number | null>(this.initialPeriodicity.value),
    periodicityUnit: new FormControl<MailFilterPeriodicityUnit>(this.initialPeriodicity.unit, {
      nonNullable: true,
    }),
    senderMode: new FormControl<MailFilterSenderMode>(
      toSenderMode(this.initialFilter?.criteria.sender?.mode),
      { nonNullable: true },
    ),
    senderValue: new FormControl(this.initialFilter?.criteria.sender?.value ?? '', {
      nonNullable: true,
    }),
    subjectMode: new FormControl<MailFilterCriterionMode>(
      toSubjectMode(this.initialFilter?.criteria.subject?.mode),
      { nonNullable: true },
    ),
    subjectValue: new FormControl(this.initialFilter?.criteria.subject?.value ?? '', {
      nonNullable: true,
    }),
    attachmentState: new FormControl<MailFilterAttachmentState>(
      attachmentStateFromHasAttachment(this.initialFilter?.criteria.hasAttachment ?? null),
      { nonNullable: true },
    ),
    attachmentFilenameMode: new FormControl<MailFilterSenderMode>(
      toSenderMode(this.initialFilter?.criteria.attachmentFilename?.mode),
      { nonNullable: true },
    ),
    attachmentFilenameValue: new FormControl(
      this.initialFilter?.criteria.attachmentFilename?.value ?? '',
      { nonNullable: true },
    ),
    attachmentMimeTypeMode: new FormControl<MailFilterSenderMode>(
      toSenderMode(this.initialFilter?.criteria.attachmentMimeType?.mode),
      { nonNullable: true },
    ),
    attachmentMimeTypeValue: new FormControl(
      this.initialFilter?.criteria.attachmentMimeType?.value ?? '',
      { nonNullable: true },
    ),
    receivedFrom: new FormControl(isoToLocalMinute(this.initialFilter?.criteria.receivedFrom ?? null), {
      nonNullable: true,
    }),
  });

  protected readonly loading = signal(true);
  protected readonly catalogsError = signal<string | null>(null);
  private readonly catalogsReady = signal(false);
  protected readonly saving = signal(false);
  protected readonly accounts = signal<readonly MailFilterAccountOption[]>([]);
  protected readonly limits = signal<MailFilterLimits>(normalizeMailFilterLimits(null));
  protected readonly selectedAccountId = signal<number | null>(
    this.initialFilter?.accountId ?? null,
  );
  protected readonly attachmentState = signal<MailFilterAttachmentState>(
    attachmentStateFromHasAttachment(this.initialFilter?.criteria.hasAttachment ?? null),
  );
  protected readonly subjectModeState = signal<MailFilterCriterionMode>(
    toSubjectMode(this.initialFilter?.criteria.subject?.mode),
  );
  protected readonly processorMissing = signal(false);
  protected readonly hasProcessorPassword = signal(
    this.initialFilter?.hasProcessorPassword === true,
  );
  protected readonly passwordConflict = signal(false);
  protected readonly validationShown = signal(false);
  protected readonly criteriaState = signal<MailFilterCriteriaValidation | null>(null);
  protected readonly periodicityIssue = signal<MailFilterPeriodicityIssue | null>(null);
  private readonly version = signal<number | null>(null);

  protected readonly selectedAccount = computed(() => {
    const id = this.selectedAccountId();
    if (id === null) {
      return null;
    }
    return this.accounts().find((account) => account.id === id) ?? null;
  });

  protected readonly submitLabelKey = computed(() => {
    if (this.saving()) {
      return 'mailFilters.form.saving';
    }
    return this.isEdit ? 'mailFilters.form.save' : 'mailFilters.form.create';
  });

  protected readonly periodicityErrorKey = computed(() => {
    switch (this.periodicityIssue()) {
      case 'required':
        return 'mailFilters.validation.periodicityRequired';
      case 'invalid':
        return 'mailFilters.validation.periodicityInvalid';
      case 'tooSmall':
        return 'mailFilters.validation.periodicityTooSmall';
      default:
        return null;
    }
  });

  constructor() {
    if (this.data.mode === 'edit') {
      const key = mailFilterVersionKey(this.data.filter.id);
      let current = this.editVersion.get(key);
      if (current === null && isValidVersion(this.data.filter.version)) {
        this.editVersion.set(key, this.data.filter.version);
        current = this.data.filter.version;
      }
      this.version.set(current);
    }

    this.form.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.syncDerivedState());

    this.watchServerErrorClear(this.form.controls.name);
    this.watchServerErrorClear(this.form.controls.description);
    this.watchServerErrorClear(this.form.controls.accountId);
    this.watchServerErrorClear(this.form.controls.periodicityValue);
    this.watchServerErrorClear(this.form.controls.periodicityUnit, this.form.controls.periodicityValue);
    this.watchServerErrorClear(this.form.controls.subjectValue);
    this.watchServerErrorClear(this.form.controls.subjectMode, this.form.controls.subjectValue);

    this.syncDerivedState();
  }

  ngOnInit(): void {
    this.loadCatalogs();
  }

  protected loadCatalogs(): void {
    this.loading.set(true);
    this.catalogsError.set(null);
    this.catalogsReady.set(false);
    forkJoin({
      accounts: this.api.accountOptions(),
      processors: this.api.processors(),
      limits: this.api.limits().pipe(
        map((value) => ({ ok: true as const, value })),
        catchError((error: unknown) => {
          if (shouldCloseDialogOnError(error)) {
            this.dialogRef.close();
          }
          return of({ ok: false as const });
        }),
      ),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ accounts, processors, limits }) => {
          this.accounts.set(normalizeMailFilterAccountOptions(accounts));
          this.processors.set(normalizeProcessorCodes(processors));
          this.limits.set(
            limits.ok ? normalizeMailFilterLimits(limits.value) : normalizeMailFilterLimits(null),
          );
          this.loading.set(false);
          this.catalogsReady.set(true);
          this.syncDerivedState();
        },
        error: (error: unknown) => {
          this.loading.set(false);
          this.catalogsReady.set(false);
          if (shouldCloseDialogOnError(error)) {
            this.dialogRef.close();
            return;
          }
          this.catalogsError.set('mailFilters.form.catalogsError');
        },
      });
  }

  protected processorLabel(processor: string): string {
    const key = mailFilterProcessorKey(processor);
    return key === null ? processor : this.transloco.translate(key);
  }

  protected openPreview(): void {
    if (this.data.mode !== 'edit') {
      return;
    }
    const currentName = this.form.controls.name.value.trim();
    this.dialog.open<MailFilterPreviewDialogComponent, { filterId: number; filterName: string }>(
      MailFilterPreviewDialogComponent,
      mailFilterPreviewDialogConfig({
        filterId: this.data.filter.id,
        filterName: currentName.length > 0 ? currentName : this.data.filter.name,
      }),
    );
  }

  protected cancel(): void {
    this.dialogRef.close();
  }

  protected submit(): void {
    if (this.saving() || this.loading() || this.catalogsError() !== null) {
      return;
    }
    this.clearServerErrors();
    this.validationShown.set(true);

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const values = this.form.getRawValue();
    const criteria = criteriaFromValues(values);
    const validation = validateMailFilterCriteria(criteria, this.limits());
    const periodicity = {
      value: normalizePeriodicityValue(values.periodicityValue),
      unit: values.periodicityUnit,
    };
    const periodicityIssue = validateMailFilterPeriodicity(periodicity, this.limits());
    this.criteriaState.set(validation);
    this.periodicityIssue.set(periodicityIssue);

    if (!validation.valid || periodicityIssue !== null) {
      return;
    }

    const processorPassword = values.processorPassword;
    const clearProcessorPassword =
      this.data.mode === 'edit' && this.hasProcessorPassword() && values.clearProcessorPassword;
    const passwordConflict = clearProcessorPassword && processorPassword.length > 0;
    this.passwordConflict.set(passwordConflict);
    if (passwordConflict) {
      return;
    }

    const periodicityMinutes = periodicityToMinutes(periodicity);
    const accountId = values.accountId;
    if (periodicityMinutes === null || accountId === null) {
      return;
    }

    const processorCode = values.processorCode.trim();
    if (!this.processors().includes(processorCode)) {
      this.processorMissing.set(this.isEdit);
      this.serverFieldErrors.apply(this.form, [
        { field: 'processorCode', code: 'PROCESSOR_NOT_FOUND' },
      ]);
      return;
    }

    const description = values.description.trim();
    const base: MailFilterRequestBody = {
      name: values.name.trim(),
      accountId,
      criteria: criteriaToDto(criteria),
      processorCode,
      periodicityMinutes,
    };
    if (description.length > 0) {
      base.description = description;
    }
    if (processorPassword.length > 0) {
      base.processorPassword = processorPassword;
    }

    if (this.data.mode === 'create') {
      const body: CreateMailFilterRequest = base;
      const context = new HttpContext()
        .set(FIELD_ERRORS_CONTROL, this.form)
        .set(SILENCED_ERROR_CODES, SILENCED_FILTER_ERROR_CODES);
      this.saving.set(true);
      this.api
        .create(body, context)
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: (saved) => this.handleSaved(saved),
          error: (error: unknown) => this.handleError(error),
        });
      return;
    }

    const id = this.data.filter.id;
    const key = mailFilterVersionKey(id);
    const version = this.version() ?? this.editVersion.get(key);
    if (version === null || !isValidVersion(version)) {
      this.reloadFilter();
      return;
    }
    const body: UpdateMailFilterRequest = { ...base, version };
    if (clearProcessorPassword) {
      body.clearProcessorPassword = true;
    }
    const context = new HttpContext()
      .set(FIELD_ERRORS_CONTROL, this.form)
      .set(SILENCED_ERROR_CODES, SILENCED_FILTER_ERROR_CODES)
      .set(OPTIMISTIC_LOCK_RELOAD, () => this.reloadFilter());
    this.saving.set(true);
    this.api
      .update(id, body, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => this.handleSaved(saved),
        error: (error: unknown) => this.handleError(error),
      });
  }

  private handleSaved(saved: MailFilterResponse): void {
    this.saving.set(false);
    if (this.data.mode === 'edit') {
      const id = this.data.filter.id;
      if (isValidVersion(saved.version)) {
        this.version.set(saved.version);
        this.editVersion.set(mailFilterVersionKey(id), saved.version);
      }
    }
    this.dialogRef.close(saved);
  }

  private handleError(error: unknown): void {
    this.saving.set(false);
    if (shouldCloseDialogOnError(error)) {
      this.dialogRef.close();
      return;
    }
    const code = extractMailFilterErrorCode(error);
    if (code === null) {
      return;
    }
    const field = ERROR_FIELD_BY_CODE[code];
    if (field === undefined) {
      return;
    }
    if (code === 'PROCESSOR_NOT_FOUND' && this.data.mode === 'edit') {
      this.processorMissing.set(true);
    }
    this.serverFieldErrors.apply(this.form, [{ field, code }]);
  }

  private reloadFilter(): void {
    if (this.data.mode !== 'edit') {
      return;
    }
    this.api
      .get(this.data.filter.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (raw) => {
          const current = normalizeMailFilter(raw);
          if (current !== null) {
            this.applyFilter(current);
          }
        },
        error: (error: unknown) => {
          if (shouldCloseDialogOnError(error)) {
            this.dialogRef.close();
          }
        },
      });
  }

  private applyFilter(filter: MailFilter): void {
    if (isValidVersion(filter.version)) {
      this.version.set(filter.version);
      this.editVersion.set(mailFilterVersionKey(filter.id), filter.version);
    }
    const criteria = filter.criteria;
    const periodicity = periodicityFromMinutes(filter.periodicityMinutes);
    this.clearServerErrors();
    this.validationShown.set(false);
    this.hasProcessorPassword.set(filter.hasProcessorPassword);
    this.passwordConflict.set(false);
    this.form.patchValue({
      name: filter.name,
      description: filter.description ?? '',
      accountId: filter.accountId,
      processorCode: filter.processorCode,
      processorPassword: '',
      clearProcessorPassword: false,
      periodicityValue: periodicity.value,
      periodicityUnit: periodicity.unit,
      senderMode: toSenderMode(criteria.sender?.mode),
      senderValue: criteria.sender?.value ?? '',
      subjectMode: toSubjectMode(criteria.subject?.mode),
      subjectValue: criteria.subject?.value ?? '',
      attachmentState: attachmentStateFromHasAttachment(criteria.hasAttachment),
      attachmentFilenameMode: toSenderMode(criteria.attachmentFilename?.mode),
      attachmentFilenameValue: criteria.attachmentFilename?.value ?? '',
      attachmentMimeTypeMode: toSenderMode(criteria.attachmentMimeType?.mode),
      attachmentMimeTypeValue: criteria.attachmentMimeType?.value ?? '',
      receivedFrom: isoToLocalMinute(criteria.receivedFrom),
    });
    this.form.markAsPristine();
    this.syncDerivedState();
  }

  private syncDerivedState(): void {
    const values = this.form.getRawValue();
    this.selectedAccountId.set(
      typeof values.accountId === 'number' && Number.isInteger(values.accountId)
        ? values.accountId
        : null,
    );
    this.attachmentState.set(values.attachmentState);
    this.subjectModeState.set(values.subjectMode);

    const criteria = criteriaFromValues(values);
    const currentLimits = this.limits();
    this.criteriaState.set(validateMailFilterCriteria(criteria, currentLimits));
    this.periodicityIssue.set(
      validateMailFilterPeriodicity(
        {
          value: normalizePeriodicityValue(values.periodicityValue),
          unit: values.periodicityUnit,
        },
        currentLimits,
      ),
    );

    const code = values.processorCode.trim();
    const missing =
      this.data.mode === 'edit' &&
      this.catalogsReady() &&
      code.length > 0 &&
      !this.processors().includes(code);
    this.processorMissing.set(missing);
    this.passwordConflict.set(
      this.isEdit &&
        this.hasProcessorPassword() &&
        values.clearProcessorPassword &&
        values.processorPassword.length > 0,
    );
  }

  private watchServerErrorClear(
    source: AbstractControl,
    target: AbstractControl = source,
  ): void {
    source.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.serverFieldErrors.clear(target));
  }

  private clearServerErrors(): void {
    for (const control of Object.values(this.form.controls)) {
      this.serverFieldErrors.clear(control);
    }
  }
}
