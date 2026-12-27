import { HttpContext } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { TranslocoPipe } from '@jsverse/transloco';

import { AccessService } from '../../core/access.service';
import type { ApproveUserRequest } from '../../core/api/generated/models/approve-user-request';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UserDetailResponse } from '../../core/api/generated/models/user-detail-response';
import { FIELD_ERRORS_CONTROL } from '../../core/errors/error-context';
import { ServerFieldErrorsService } from '../../core/errors/server-field-errors.service';
import { FieldErrorComponent } from '../../shared/forms/field-error/field-error.component';
import { shouldCloseDialogOnError } from '../groups/group-dialog-errors';
import { UserGroupSelectComponent } from './user-group-select.component';
import {
  normalizeModuleRole,
  roleOptionsForUser,
  type RoleOption,
  type UserModuleRole,
} from './user-access';
import { UsersApiService } from './users-api.service';

export interface ApproveUserDialogData {
  readonly user: UserDetailResponse;
  readonly groups: readonly (GroupTreeNodeResponse | null | undefined)[] | null | undefined;
  readonly isSelf: boolean;
}

interface ApproveModuleRow {
  readonly code: string;
  readonly name: string;
  readonly role: UserModuleRole;
  readonly options: readonly RoleOption[];
}

function isValidUserId(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value > 0;
}

@Component({
  selector: 'app-approve-user-dialog',
  imports: [
    FieldErrorComponent,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatSelectModule,
    ReactiveFormsModule,
    TranslocoPipe,
    UserGroupSelectComponent,
  ],
  template: `
    <form class="app-approve-user" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h2 mat-dialog-title>{{ 'users.approveDialog.title' | transloco }}</h2>
      <mat-dialog-content class="app-approve-user__content">
        <div class="app-approve-user__field">
          <app-user-group-select
            [nodes]="data.groups"
            [selectedId]="selectedGroupId()"
            labelKey="users.group.label"
            ariaLabelKey="users.group.ariaLabel"
            (selectionChange)="onGroupSelected($event)"
          />
          <app-field-error [control]="form.controls.groupId" />
          @if (showGroupError()) {
            <p class="app-approve-user__error" role="alert">
              {{ 'users.approveDialog.groupError' | transloco }}
            </p>
          }
        </div>

        <section
          class="app-approve-user__modules"
          [attr.aria-label]="'users.detail.modules.title' | transloco"
        >
          <h3 class="app-approve-user__section-title">
            {{ 'users.detail.modules.title' | transloco }}
          </h3>
          @if (moduleRows().length === 0) {
            <p class="app-approve-user__hint">{{ 'users.detail.modules.empty' | transloco }}</p>
          } @else {
            @for (row of moduleRows(); track row.code) {
              <div class="app-approve-user__module">
                <span class="app-approve-user__module-name">{{ row.name }}</span>
                <mat-form-field appearance="outline" subscriptSizing="dynamic">
                  <mat-label>{{ 'users.detail.modules.role' | transloco }}</mat-label>
                  <mat-select
                    [value]="row.role"
                    [aria-label]="
                      'users.detail.modules.ariaLabel' | transloco: { module: row.name }
                    "
                    (selectionChange)="onRoleChange(row.code, $event.value)"
                  >
                    @for (option of row.options; track option.value) {
                      <mat-option [value]="option.value" [disabled]="option.disabled">
                        {{ option.labelKey | transloco }}
                      </mat-option>
                    }
                  </mat-select>
                </mat-form-field>
              </div>
            }
          }
        </section>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" (click)="cancel()">
          {{ 'users.approveDialog.cancel' | transloco }}
        </button>
        <button
          mat-flat-button
          type="submit"
          [disabled]="selectedGroupId() === null || saving()"
        >
          {{ (saving() ? 'users.approveDialog.submitting' : 'users.approveDialog.submit') | transloco }}
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .app-approve-user__content {
      display: flex;
      flex-direction: column;
      gap: 1rem;
      min-width: 0;
    }

    .app-approve-user__field {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .app-approve-user__error {
      margin: 0.25rem 0 0;
      font-size: 0.75rem;
      line-height: 1rem;
      color: var(--mat-sys-error);
    }

    .app-approve-user__section-title {
      margin: 0 0 0.5rem;
      font-size: 1rem;
      font-weight: 600;
    }

    .app-approve-user__module {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 0.5rem;
      margin-bottom: 0.5rem;
      min-width: 0;
    }

    .app-approve-user__module-name {
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .app-approve-user__hint {
      margin: 0;
      font-size: 0.875rem;
      opacity: 0.8;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ApproveUserDialogComponent {
  protected readonly data = inject<ApproveUserDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<ApproveUserDialogComponent, UserDetailResponse>>(
    MatDialogRef,
  );
  private readonly usersApi = inject(UsersApiService);
  private readonly access = inject(AccessService);
  private readonly serverFieldErrors = inject(ServerFieldErrorsService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly saving = signal(false);
  protected readonly selectedGroupId = signal<number | null>(null);
  private readonly roleValues = signal<Readonly<Record<string, UserModuleRole>>>({});

  protected readonly form = new FormGroup({
    groupId: new FormControl<number | null>(null, { validators: [Validators.required] }),
  });

  protected readonly showGroupError = computed(
    () => this.selectedGroupId() === null && this.form.controls.groupId.touched,
  );

  protected readonly moduleRows = computed<readonly ApproveModuleRow[]>(() => {
    const values = this.roleValues();
    const rows: ApproveModuleRow[] = [];
    for (const module of this.data.user.modules ?? []) {
      const code = module?.code;
      if (typeof code !== 'string' || code.length === 0) {
        continue;
      }
      rows.push({
        code,
        name: typeof module.name === 'string' && module.name.length > 0 ? module.name : code,
        role: values[code] ?? normalizeModuleRole(module.role),
        options: roleOptionsForUser(code, this.access.role(code), this.data.isSelf),
      });
    }
    return rows;
  });

  protected onGroupSelected(value: number | null): void {
    this.selectedGroupId.set(value);
    const control = this.form.controls.groupId;
    this.serverFieldErrors.clear(control);
    control.setValue(value);
    control.markAsTouched();
  }

  protected onRoleChange(moduleCode: string, value: unknown): void {
    const role = normalizeModuleRole(value);
    this.roleValues.update((values) => ({ ...values, [moduleCode]: role }));
  }

  protected cancel(): void {
    this.dialogRef.close();
  }

  protected submit(): void {
    if (this.saving()) {
      return;
    }
    const control = this.form.controls.groupId;
    this.serverFieldErrors.clear(control);
    const groupId = this.selectedGroupId();
    if (groupId === null || control.invalid) {
      control.markAsTouched();
      return;
    }
    const userId = this.data.user.id;
    if (!isValidUserId(userId)) {
      return;
    }

    const modules: Record<string, UserModuleRole> = {};
    for (const row of this.moduleRows()) {
      if (row.role !== 'NO_ACCESS') {
        modules[row.code] = row.role;
      }
    }
    const body: ApproveUserRequest = { groupId, modules };
    const context = new HttpContext().set(FIELD_ERRORS_CONTROL, this.form);
    this.saving.set(true);
    this.usersApi
      .approve(userId, body, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => {
          this.saving.set(false);
          this.dialogRef.close(saved);
        },
        error: (error: unknown) => {
          this.saving.set(false);
          if (shouldCloseDialogOnError(error)) {
            this.dialogRef.close();
          }
        },
      });
  }
}
