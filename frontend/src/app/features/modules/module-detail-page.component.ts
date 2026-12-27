import { ChangeDetectionStrategy, Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpContext } from '@angular/common/http';
import {
  type AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  type ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';
import { type Subscription, take } from 'rxjs';

import { AccessService } from '../../core/access.service';
import type { ModuleResponse } from '../../core/api/generated/models/module-response';
import type { UpdateModuleRequest } from '../../core/api/generated/models/update-module-request';
import { FIELD_ERRORS_CONTROL, OPTIMISTIC_LOCK_RELOAD } from '../../core/errors/error-context';
import { ServerFieldErrorsService } from '../../core/errors/server-field-errors.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { FieldErrorComponent } from '../../shared/forms/field-error/field-error.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { isSystemModule } from './module-system-codes';
import { ModulesApiService } from './modules-api.service';

const NAME_MAX_LENGTH = 120;
const DESCRIPTION_MAX_LENGTH = 500;

function nonBlankValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'string' && value.trim().length > 0 ? null : { required: true };
}

@Component({
  selector: 'app-module-detail',
  imports: [
    ErrorStateComponent,
    FieldErrorComponent,
    LoadingStateComponent,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSlideToggleModule,
    PageHeaderComponent,
    ReactiveFormsModule,
    RouterLink,
    TranslocoPipe,
  ],
  template: `
    <section class="app-module-detail">
      <app-page-header titleKey="modules.detail.title">
        <a mat-button routerLink="/mantenimiento/modulos">
          {{ 'modules.detail.backToList' | transloco }}
        </a>
      </app-page-header>

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="retry()" />
      } @else if (module(); as current) {
        @if (!canWrite()) {
          <p class="app-module-detail__read-only" role="status">
            {{ 'modules.detail.readOnly' | transloco }}
          </p>
          <dl class="app-module-detail__fields">
            <div class="app-module-detail__field">
              <dt>{{ 'modules.detail.code' | transloco }}</dt>
              <dd>{{ current.code ?? code() }}</dd>
            </div>
            <div class="app-module-detail__field">
              <dt>{{ 'modules.detail.name' | transloco }}</dt>
              <dd>{{ current.name ?? '' }}</dd>
            </div>
            <div class="app-module-detail__field">
              <dt>{{ 'modules.detail.description' | transloco }}</dt>
              <dd>{{ current.description ?? '' }}</dd>
            </div>
            <div class="app-module-detail__field">
              <dt>{{ 'modules.detail.status' | transloco }}</dt>
              <dd>
                {{ (current.active ? 'modules.status.active' : 'modules.status.inactive') | transloco }}
              </dd>
            </div>
          </dl>
        } @else {
          <form class="app-module-detail__form" [formGroup]="form" (ngSubmit)="onSubmit()" novalidate>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'modules.detail.code' | transloco }}</mat-label>
              <input
                matInput
                type="text"
                [value]="current.code ?? code()"
                readonly
                aria-readonly="true"
              />
            </mat-form-field>

            <div class="app-module-detail__form-field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'modules.form.name' | transloco }}</mat-label>
                <input matInput type="text" formControlName="name" autocomplete="off" />
              </mat-form-field>
              <app-field-error [control]="form.controls.name" />
            </div>

            <div class="app-module-detail__form-field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'modules.form.description' | transloco }}</mat-label>
                <textarea matInput formControlName="description" rows="3"></textarea>
              </mat-form-field>
              <app-field-error [control]="form.controls.description" />
            </div>

            <div class="app-module-detail__active">
              @if (isSystem()) {
                <mat-slide-toggle
                  formControlName="active"
                  aria-describedby="module-system-protected"
                >
                  {{ 'modules.form.active' | transloco }}
                </mat-slide-toggle>
                <p id="module-system-protected" class="app-module-detail__hint">
                  {{ 'modules.form.systemProtected' | transloco }}
                </p>
              } @else {
                <mat-slide-toggle formControlName="active">
                  {{ 'modules.form.active' | transloco }}
                </mat-slide-toggle>
              }
            </div>

            <div class="app-module-detail__actions">
              <button mat-flat-button type="submit" [disabled]="saving()">
                {{ (saving() ? 'modules.form.saving' : 'modules.form.save') | transloco }}
              </button>
            </div>
          </form>
        }
      }
    </section>
  `,
  styles: `
    .app-module-detail__read-only {
      margin: 0 0 1rem;
      font-weight: 600;
    }

    .app-module-detail__fields {
      display: flex;
      flex-direction: column;
      gap: 1rem;
      margin: 0;
      max-width: 40rem;
    }

    .app-module-detail__field {
      min-width: 0;
    }

    .app-module-detail__field dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-module-detail__field dd {
      margin: 0.25rem 0 0;
      overflow-wrap: anywhere;
    }

    .app-module-detail__form {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      max-width: 40rem;
    }

    .app-module-detail__form-field {
      display: flex;
      flex-direction: column;
    }

    .app-module-detail__active {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      margin: 0.5rem 0;
    }

    .app-module-detail__hint {
      margin: 0;
      font-size: 0.875rem;
      opacity: 0.8;
    }

    .app-module-detail__actions {
      display: flex;
      gap: 0.5rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ModuleDetailPageComponent {
  readonly code = input.required<string>();

  private readonly modulesApi = inject(ModulesApiService);
  private readonly access = inject(AccessService);
  private readonly confirmDialog = inject(ConfirmDialogService);
  private readonly editVersion = inject(EditVersionService);
  private readonly serverFieldErrors = inject(ServerFieldErrorsService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly reloadTrigger = signal(0);

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly module = signal<ModuleResponse | null>(null);
  protected readonly saving = signal(false);
  protected readonly baselineActive = signal<boolean | null>(null);

  protected readonly canWrite = computed(() => this.access.canWrite('modules'));
  protected readonly isSystem = computed(() => isSystemModule(this.code()));

  protected readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [nonBlankValidator, Validators.maxLength(NAME_MAX_LENGTH)],
    }),
    description: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(DESCRIPTION_MAX_LENGTH)],
    }),
    active: new FormControl(true, { nonNullable: true }),
  });

  constructor() {
    effect((onCleanup) => {
      const code = this.code();
      this.reloadTrigger();
      const subscription = this.loadModule(code);
      onCleanup(() => subscription.unsubscribe());
    });
  }

  protected retry(): void {
    this.reloadTrigger.update((value) => value + 1);
  }

  protected onSubmit(): void {
    if (this.saving()) {
      return;
    }
    this.clearServerErrors();
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const active = this.form.controls.active.getRawValue();
    if (this.requiresDeactivationConfirmation(active)) {
      this.confirmDialog
        .confirm({
          titleKey: 'modules.confirm.deactivateTitle',
          messageKey: 'modules.confirm.deactivateMessage',
          confirmTone: 'warn',
        })
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe((confirmed) => {
          if (confirmed) {
            this.save();
          } else {
            this.form.controls.active.setValue(true);
          }
        });
      return;
    }
    this.save();
  }

  private loadModule(code: string): Subscription {
    this.loading.set(true);
    this.errorKey.set(null);
    return this.modulesApi.get(code).subscribe({
      next: (module) => {
        this.applyLoadedModule(code, module);
        this.loading.set(false);
      },
      error: () => {
        this.module.set(null);
        this.baselineActive.set(null);
        this.errorKey.set('modules.errors.load');
        this.loading.set(false);
      },
    });
  }

  private applyLoadedModule(code: string, module: ModuleResponse): void {
    this.module.set(module);
    if (typeof module.version === 'number') {
      this.editVersion.set(this.versionKeyFor(code), module.version);
    }
    this.baselineActive.set(module.active === true);
    this.form.setValue({
      name: module.name ?? '',
      description: module.description ?? '',
      active: module.active === true,
    });
    this.form.markAsPristine();
    this.syncActiveControlState(code);
  }

  private requiresDeactivationConfirmation(active: boolean): boolean {
    return (
      !isSystemModule(this.code()) &&
      this.baselineActive() === true &&
      active === false
    );
  }

  private clearServerErrors(): void {
    this.serverFieldErrors.clear(this.form.controls.name);
    this.serverFieldErrors.clear(this.form.controls.description);
  }

  private save(): void {
    const code = this.code();
    const values = this.form.getRawValue();
    const payload: UpdateModuleRequest = this.editVersion.withVersion(
      this.versionKeyFor(code),
      {
        name: values.name.trim(),
        description: values.description.trim(),
        active: values.active,
      },
    );
    const context = new HttpContext()
      .set(FIELD_ERRORS_CONTROL, this.form)
      .set(OPTIMISTIC_LOCK_RELOAD, () => this.reloadAfterConflict(code));
    this.saving.set(true);
    this.modulesApi
      .update(code, payload, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => {
          this.saving.set(false);
          this.applySaved(code, saved);
          this.access
            .reload()
            .pipe(take(1), takeUntilDestroyed(this.destroyRef))
            .subscribe({ error: () => undefined });
        },
        error: () => {
          this.saving.set(false);
        },
      });
  }

  private applySaved(code: string, saved: ModuleResponse): void {
    this.editVersion.applySaved(this.versionKeyFor(code), saved);
    this.module.set(saved);
    this.baselineActive.set(saved.active === true);
    this.form.setValue({
      name: saved.name ?? this.form.controls.name.value,
      description: saved.description ?? '',
      active: saved.active === true,
    });
    this.form.markAsPristine();
    this.syncActiveControlState(code);
  }

  private reloadAfterConflict(code: string): void {
    this.modulesApi
      .get(code)
      .pipe(take(1), takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (module) => this.applyConflictReload(code, module),
        error: () => undefined,
      });
  }

  private applyConflictReload(code: string, module: ModuleResponse): void {
    this.module.set(module);
    if (typeof module.version === 'number') {
      this.editVersion.set(this.versionKeyFor(code), module.version);
    }
    this.baselineActive.set(module.active === true);
  }

  private syncActiveControlState(code: string): void {
    const activeControl = this.form.controls.active;
    if (isSystemModule(code)) {
      if (activeControl.enabled) {
        activeControl.disable({ emitEvent: false });
      }
    } else if (activeControl.disabled) {
      activeControl.enable({ emitEvent: false });
    }
  }

  private versionKeyFor(code: string): string {
    return `module:${code}`;
  }
}
