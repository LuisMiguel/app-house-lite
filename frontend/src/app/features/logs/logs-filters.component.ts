import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import {
  type AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  type ValidationErrors,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { TranslocoPipe } from '@jsverse/transloco';

import { ViewportService } from '../../core/layout/viewport.service';
import {
  ACCESS_LOG_TYPES,
  AUDIT_ACTIONS,
  accessTypeKey,
  auditActionKey,
  isAuditAction,
  isValidAuditActionCode,
  type AccessLogType,
} from './audit-catalog';
import {
  isoToLocalMinute,
  localMinuteEndToIso,
  localMinuteStartToIso,
  type LogsFilters,
  type LogsQuery,
} from './logs-query';

const POSITIVE_INTEGER_PATTERN = /^\d+$/;

type LogsFiltersForm = FormGroup<{
  userId: FormControl<string>;
  type: FormControl<AccessLogType | null>;
  action: FormControl<string | null>;
  from: FormControl<string>;
  to: FormControl<string>;
}>;

function positiveIntegerValidator(control: AbstractControl): ValidationErrors | null {
  const value: unknown = control.value;
  if (typeof value !== 'string' || value.trim().length === 0) {
    return null;
  }
  const text = value.trim();
  if (!POSITIVE_INTEGER_PATTERN.test(text)) {
    return { positiveInteger: true };
  }
  const parsed = Number(text);
  return Number.isSafeInteger(parsed) && parsed >= 1 ? null : { positiveInteger: true };
}

function actionCodeValidator(control: AbstractControl): ValidationErrors | null {
  const value: unknown = control.value;
  if (value === null || value === undefined || value === '') {
    return null;
  }
  return typeof value === 'string' && isValidAuditActionCode(value)
    ? null
    : { actionCode: true };
}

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

@Component({
  selector: 'app-logs-filters',
  imports: [
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    ReactiveFormsModule,
    TranslocoPipe,
  ],
  template: `
    <div class="app-logs-filters">
      @if (!viewport.isDesktop()) {
        <button
          mat-stroked-button
          type="button"
          class="app-logs-filters__toggle"
          [attr.aria-expanded]="mobileFiltersOpen()"
          aria-controls="logs-filters-panel"
          [attr.aria-label]="'logs.filters.toggle' | transloco"
          (click)="toggleFilters()"
        >
          {{ (mobileFiltersOpen() ? 'logs.filters.hide' : 'logs.filters.show') | transloco }}
        </button>
      }

      @if (viewport.isDesktop() || mobileFiltersOpen()) {
        <form
          id="logs-filters-panel"
          class="app-logs-filters__form"
          [formGroup]="form"
          [attr.aria-label]="'logs.filters.label' | transloco"
          (ngSubmit)="submit()"
          novalidate
        >
          <div class="app-logs-filters__field">
            <mat-form-field appearance="outline" subscriptSizing="dynamic">
              <mat-label>{{ 'logs.filters.userId.label' | transloco }}</mat-label>
              <input
                matInput
                type="text"
                inputmode="numeric"
                autocomplete="off"
                formControlName="userId"
              />
            </mat-form-field>
            @if (
              form.controls.userId.invalid &&
              (form.controls.userId.touched || submitted())
            ) {
              <p class="app-logs-filters__error" role="alert">
                {{ 'logs.filters.userId.error' | transloco }}
              </p>
            }
          </div>

          @if (tab() === 'access') {
            <div class="app-logs-filters__field">
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-label>{{ 'logs.filters.type.label' | transloco }}</mat-label>
                <mat-select
                  formControlName="type"
                  [attr.aria-label]="'logs.filters.type.label' | transloco"
                >
                  <mat-option [value]="null">{{ 'logs.filters.type.all' | transloco }}</mat-option>
                  @for (option of accessTypes; track option) {
                    <mat-option [value]="option">{{ typeKey(option) | transloco }}</mat-option>
                  }
                </mat-select>
              </mat-form-field>
            </div>
          } @else {
            <div class="app-logs-filters__field">
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-label>{{ 'logs.filters.action.label' | transloco }}</mat-label>
                <mat-select
                  formControlName="action"
                  [attr.aria-label]="'logs.filters.action.label' | transloco"
                >
                  <mat-option [value]="null">{{ 'logs.filters.action.all' | transloco }}</mat-option>
                  @for (option of actionOptions(); track option) {
                    <mat-option [value]="option">
                      @if (actionKey(option); as key) {
                        {{ key | transloco }}
                      } @else {
                        {{ option }}
                      }
                    </mat-option>
                  }
                </mat-select>
              </mat-form-field>
              @if (
                form.controls.action.invalid &&
                (form.controls.action.touched || submitted())
              ) {
                <p class="app-logs-filters__error" role="alert">
                  {{ 'logs.filters.action.error' | transloco }}
                </p>
              }
            </div>
          }

          <div class="app-logs-filters__field">
            <mat-form-field appearance="outline" subscriptSizing="dynamic">
              <mat-label>{{ 'logs.filters.from.label' | transloco }}</mat-label>
              <input matInput type="datetime-local" step="60" formControlName="from" />
            </mat-form-field>
          </div>

          <div class="app-logs-filters__field">
            <mat-form-field appearance="outline" subscriptSizing="dynamic">
              <mat-label>{{ 'logs.filters.to.label' | transloco }}</mat-label>
              <input matInput type="datetime-local" step="60" formControlName="to" />
            </mat-form-field>
          </div>

          @if (
            form.hasError('range') &&
            (form.controls.from.touched || form.controls.to.touched || submitted())
          ) {
            <p class="app-logs-filters__error app-logs-filters__error--range" role="alert">
              {{ 'logs.filters.rangeError' | transloco }}
            </p>
          }

          <div class="app-logs-filters__actions">
            <button mat-flat-button type="submit">{{ 'logs.filters.apply' | transloco }}</button>
            <button mat-stroked-button type="button" (click)="clear()">
              {{ 'logs.filters.clear' | transloco }}
            </button>
          </div>
        </form>
      }
    </div>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .app-logs-filters {
      min-width: 0;
      margin-bottom: 1rem;
    }

    .app-logs-filters__toggle {
      margin-bottom: 0.75rem;
    }

    .app-logs-filters__form {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      gap: 0.75rem;
    }

    .app-logs-filters__field {
      display: flex;
      flex: 1 1 12rem;
      flex-direction: column;
      min-width: 0;
    }

    .app-logs-filters__error {
      margin: 0.25rem 0 0;
      font-size: 0.75rem;
      line-height: 1rem;
      color: var(--mat-sys-error);
    }

    .app-logs-filters__error--range {
      flex-basis: 100%;
    }

    .app-logs-filters__actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem;
      align-self: flex-start;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LogsFiltersComponent {
  protected readonly viewport = inject(ViewportService);

  readonly query = input.required<LogsQuery>();
  readonly applyFilters = output<LogsFilters>();
  readonly clearFilters = output<void>();

  protected readonly accessTypes = ACCESS_LOG_TYPES;
  protected readonly submitted = signal(false);
  protected readonly mobileFiltersOpen = signal(false);
  protected readonly tab = computed(() => this.query().tab);

  protected readonly actionOptions = computed<readonly string[]>(() => {
    const current = this.query().action;
    if (
      current !== null &&
      !isAuditAction(current) &&
      isValidAuditActionCode(current)
    ) {
      return [...AUDIT_ACTIONS, current];
    }
    return [...AUDIT_ACTIONS];
  });

  protected readonly form: LogsFiltersForm = new FormGroup({
    userId: new FormControl<string>('', { nonNullable: true, validators: [positiveIntegerValidator] }),
    type: new FormControl<AccessLogType | null>(null),
    action: new FormControl<string | null>(null, { validators: [actionCodeValidator] }),
    from: new FormControl<string>('', { nonNullable: true }),
    to: new FormControl<string>('', { nonNullable: true }),
  }, { validators: rangeValidator });

  constructor() {
    effect(() => {
      const query = this.query();
      this.syncForm(query);
    });
  }

  protected typeKey(value: AccessLogType): string | null {
    return accessTypeKey(value);
  }

  protected actionKey(value: string): string | null {
    return auditActionKey(value);
  }

  protected toggleFilters(): void {
    this.mobileFiltersOpen.update((open) => !open);
  }

  protected submit(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    const userIdText = value.userId.trim();
    const filters: LogsFilters = {
      userId: userIdText === '' ? null : Number(userIdText),
      type: this.tab() === 'access' ? value.type : null,
      action: this.tab() === 'audit' ? value.action : null,
      from: value.from === '' ? null : localMinuteStartToIso(value.from),
      to: value.to === '' ? null : localMinuteEndToIso(value.to),
    };
    this.submitted.set(false);
    this.applyFilters.emit(filters);
  }

  protected clear(): void {
    this.form.reset({
      userId: '',
      type: null,
      action: null,
      from: '',
      to: '',
    });
    this.form.markAsPristine();
    this.form.markAsUntouched();
    this.submitted.set(false);
    this.clearFilters.emit();
  }

  private syncForm(query: LogsQuery): void {
    this.form.setValue(
      {
        userId: query.userId === null ? '' : String(query.userId),
        type: query.type,
        action: query.action,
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
