import { HttpContext, HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  inject,
  input,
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
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';
import { catchError, forkJoin, Observable, of, Subscription } from 'rxjs';

import { AccessService } from '../../core/access.service';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UpdateUserRequest } from '../../core/api/generated/models/update-user-request';
import type { UserDetailResponse } from '../../core/api/generated/models/user-detail-response';
import { SessionService } from '../../core/auth-session/session.service';
import { FIELD_ERRORS_CONTROL, OPTIMISTIC_LOCK_RELOAD } from '../../core/errors/error-context';
import { NotificationService } from '../../core/errors/notification.service';
import { ServerFieldErrorsService } from '../../core/errors/server-field-errors.service';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { PendingUsersService } from '../../core/users-pending/pending-users.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { FieldErrorComponent } from '../../shared/forms/field-error/field-error.component';
import { ConfirmDialogService } from '../../shared/ui/confirm-dialog/confirm-dialog.service';
import { type ConfirmDialogData } from '../../shared/ui/confirm-dialog/confirm-dialog-data';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import {
  ApproveUserDialogComponent,
  type ApproveUserDialogData,
} from './approve-user-dialog.component';
import { findNode, normalizeGroupTree } from '../groups/group-tree';
import { UserGroupSelectComponent } from './user-group-select.component';
import {
  allowedActions,
  moduleRoleKey,
  normalizeModuleRole,
  normalizeUserStatus,
  roleOptionsForUser,
  userStatusKey,
  type NormalizedUserStatus,
  type RoleOption,
  type UserAllowedActions,
  type UserModuleRole,
} from './user-access';
import { UsersApiService } from './users-api.service';

const FIRST_NAME_MAX_LENGTH = 120;
const LAST_NAME_MAX_LENGTH = 200;

interface ModuleRoleRow {
  readonly code: string;
  readonly name: string;
  readonly role: UserModuleRole;
  readonly options: readonly RoleOption[];
}

function nonBlankValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'string' && value.trim().length > 0 ? null : { required: true };
}

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

function isNotFound(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 404;
}

function normalizedEmail(value: unknown): string | null {
  if (typeof value !== 'string') {
    return null;
  }
  const trimmed = value.trim().toLowerCase();
  return trimmed.length > 0 ? trimmed : null;
}

@Component({
  selector: 'app-user-detail',
  imports: [
    ErrorStateComponent,
    FieldErrorComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    PageHeaderComponent,
    ReactiveFormsModule,
    RouterLink,
    TranslocoPipe,
    UserGroupSelectComponent,
  ],
  template: `
    <section class="app-user-detail">
      <app-page-header titleKey="users.detail.title">
        <a mat-button routerLink="/mantenimiento/usuarios">
          {{ 'users.detail.backToList' | transloco }}
        </a>
      </app-page-header>

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="reload()" />
      } @else if (detail(); as current) {
        @if (!canWrite()) {
          <p class="app-user-detail__read-only" role="status">
            {{ 'users.detail.readOnly' | transloco }}
          </p>
        }

        <dl class="app-user-detail__fields">
          <div class="app-user-detail__field">
            <dt>{{ 'users.detail.email' | transloco }}</dt>
            <dd>{{ current.email ?? '' }}</dd>
          </div>
          <div class="app-user-detail__field">
            <dt>{{ 'users.detail.status' | transloco }}</dt>
            <dd>{{ statusKey(current.status) | transloco }}</dd>
          </div>
          <div class="app-user-detail__field">
            <dt>{{ 'users.detail.group' | transloco }}</dt>
            <dd>
              @if (groupName(); as name) {
                {{ name }}
              } @else {
                {{ 'users.group.none' | transloco }}
              }
            </dd>
          </div>
          <div class="app-user-detail__field">
            <dt>{{ 'users.detail.createdAt' | transloco }}</dt>
            <dd>{{ current.createdAt | localizedDate }}</dd>
          </div>
          <div class="app-user-detail__field">
            <dt>{{ 'users.detail.approvedAt' | transloco }}</dt>
            <dd>
              @if (current.approvedAt) {
                {{ current.approvedAt | localizedDate }}
              }
            </dd>
          </div>
          <div class="app-user-detail__field">
            <dt>{{ 'users.detail.lastAccessAt' | transloco }}</dt>
            <dd>
              @if (current.lastAccessAt) {
                {{ current.lastAccessAt | localizedDate }}
              } @else {
                {{ 'users.lastAccess.never' | transloco }}
              }
            </dd>
          </div>
        </dl>

        @if (canWrite()) {
          <div
            class="app-user-detail__actions"
            role="group"
            [attr.aria-label]="'users.actions.ariaLabel' | transloco"
          >
            @if (actions().approve) {
              <button
                mat-flat-button
                type="button"
                [disabled]="actionSaving()"
                (click)="openApproveDialog()"
              >
                {{ 'users.actions.approve' | transloco }}
              </button>
            }
            @if (actions().reject) {
              <button
                mat-button
                type="button"
                color="warn"
                [disabled]="actionSaving()"
                (click)="reject()"
              >
                {{ 'users.actions.reject' | transloco }}
              </button>
            }
            @if (actions().reopen) {
              <button
                mat-button
                type="button"
                [disabled]="actionSaving()"
                (click)="reopen()"
              >
                {{ 'users.actions.reopen' | transloco }}
              </button>
            }
            @if (actions().disable) {
              <button
                mat-button
                type="button"
                color="warn"
                [disabled]="actionSaving()"
                (click)="disable()"
              >
                {{ 'users.actions.disable' | transloco }}
              </button>
            }
            @if (actions().enable) {
              <button
                mat-button
                type="button"
                [disabled]="actionSaving()"
                (click)="enable()"
              >
                {{ 'users.actions.enable' | transloco }}
              </button>
            }
          </div>

          <form
            class="app-user-detail__form"
            [formGroup]="nameForm"
            (ngSubmit)="saveName()"
            novalidate
          >
            <h2 class="app-user-detail__section-title">
              {{ 'users.detail.name.title' | transloco }}
            </h2>
            <div class="app-user-detail__form-field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'users.detail.name.firstName' | transloco }}</mat-label>
                <input matInput type="text" formControlName="firstName" autocomplete="off" />
              </mat-form-field>
              <app-field-error [control]="nameForm.controls.firstName" />
            </div>
            <div class="app-user-detail__form-field">
              <mat-form-field appearance="outline">
                <mat-label>{{ 'users.detail.name.lastName' | transloco }}</mat-label>
                <input matInput type="text" formControlName="lastName" autocomplete="off" />
              </mat-form-field>
              <app-field-error [control]="nameForm.controls.lastName" />
            </div>
            <div>
              <button mat-flat-button type="submit" [disabled]="savingName()">
                {{ (savingName() ? 'users.detail.name.saving' : 'users.detail.name.save') | transloco }}
              </button>
            </div>
          </form>

          @if (canChangeGroup()) {
            <form
              class="app-user-detail__form"
              [formGroup]="groupForm"
              (ngSubmit)="saveGroup()"
              novalidate
            >
              <h2 class="app-user-detail__section-title">
                {{ 'users.detail.groupChange.title' | transloco }}
              </h2>
              <div class="app-user-detail__form-field">
                <app-user-group-select
                  [nodes]="groups()"
                  [selectedId]="selectedGroupId()"
                  labelKey="users.detail.groupChange.label"
                  ariaLabelKey="users.detail.groupChange.ariaLabel"
                  (selectionChange)="onGroupSelected($event)"
                />
                <app-field-error [control]="groupForm.controls.groupId" />
              </div>
              <div>
                <button mat-flat-button type="submit" [disabled]="selectedGroupId() === null || savingGroup()">
                  {{ (savingGroup() ? 'users.detail.groupChange.saving' : 'users.detail.groupChange.save') | transloco }}
                </button>
              </div>
            </form>
          }
        }

        <section
          class="app-user-detail__matrix"
          [attr.aria-label]="'users.detail.modules.title' | transloco"
        >
          <h2 class="app-user-detail__section-title">
            {{ 'users.detail.modules.title' | transloco }}
          </h2>
          @if (moduleRows().length === 0) {
            <p class="app-user-detail__hint">{{ 'users.detail.modules.empty' | transloco }}</p>
          } @else {
            <div class="app-user-detail__matrix-wrapper">
              <table class="app-user-detail__matrix-table">
                <thead>
                  <tr>
                    <th scope="col">{{ 'users.detail.modules.module' | transloco }}</th>
                    <th scope="col">{{ 'users.detail.modules.role' | transloco }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (row of moduleRows(); track row.code) {
                    <tr>
                      <th scope="row">{{ row.name }}</th>
                      <td>
                        @if (canWrite()) {
                          <mat-form-field
                            class="app-user-detail__matrix-select"
                            appearance="outline"
                            subscriptSizing="dynamic"
                          >
                            <mat-select
                              [value]="row.role"
                              [disabled]="savingModuleCode() === row.code"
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
                          @if (savingModuleCode() === row.code) {
                            <span class="app-user-detail__hint" role="status">
                              {{ 'users.detail.modules.saving' | transloco }}
                            </span>
                          }
                        } @else {
                          {{ roleKey(row.role) | transloco }}
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </section>
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-user-detail {
      min-width: 0;
    }

    .app-user-detail__read-only {
      margin: 0 0 1rem;
      font-weight: 600;
    }

    .app-user-detail__fields {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
      gap: 0.75rem 1rem;
      margin: 0 0 1rem;
    }

    .app-user-detail__field {
      min-width: 0;
    }

    .app-user-detail__field dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-user-detail__field dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-user-detail__actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
      margin-bottom: 1rem;
    }

    .app-user-detail__form {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      max-width: 40rem;
      width: 100%;
      min-width: 0;
      margin-bottom: 1rem;
    }

    .app-user-detail__form-field {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .app-user-detail__form mat-form-field {
      width: 100%;
    }

    .app-user-detail__section-title {
      margin: 0 0 0.5rem;
      font-size: 1.125rem;
      font-weight: 600;
    }

    .app-user-detail__matrix {
      max-width: 48rem;
      min-width: 0;
    }

    .app-user-detail__matrix-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-user-detail__matrix-table {
      width: 100%;
      border-collapse: collapse;
    }

    .app-user-detail__matrix-table th,
    .app-user-detail__matrix-table td {
      padding: 0.5rem;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
      text-align: left;
      vertical-align: middle;
      overflow-wrap: anywhere;
    }

    .app-user-detail__matrix-select {
      width: 100%;
    }

    .app-user-detail__hint {
      margin: 0;
      font-size: 0.875rem;
      opacity: 0.8;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UserDetailPageComponent {
  readonly id = input.required<string>();

  private readonly usersApi = inject(UsersApiService);
  private readonly access = inject(AccessService);
  private readonly session = inject(SessionService);
  private readonly editVersion = inject(EditVersionService);
  private readonly serverFieldErrors = inject(ServerFieldErrorsService);
  private readonly notifications = inject(NotificationService);
  private readonly confirmDialog = inject(ConfirmDialogService);
  private readonly pendingUsers = inject(PendingUsersService);
  private readonly dialog = inject(MatDialog);
  private readonly destroyRef = inject(DestroyRef);
  private readonly reloadTrigger = signal(0);

  protected readonly statusKey = userStatusKey;
  protected readonly roleKey = moduleRoleKey;
  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly detail = signal<UserDetailResponse | null>(null);
  protected readonly groups = signal<readonly GroupTreeNodeResponse[]>([]);
  protected readonly savingName = signal(false);
  protected readonly savingGroup = signal(false);
  protected readonly savingModuleCode = signal<string | null>(null);
  protected readonly actionSaving = signal(false);
  protected readonly selectedGroupId = signal<number | null>(null);

  protected readonly nameForm = new FormGroup({
    firstName: new FormControl('', {
      nonNullable: true,
      validators: [nonBlankValidator, Validators.maxLength(FIRST_NAME_MAX_LENGTH)],
    }),
    lastName: new FormControl('', {
      nonNullable: true,
      validators: [nonBlankValidator, Validators.maxLength(LAST_NAME_MAX_LENGTH)],
    }),
  });

  protected readonly groupForm = new FormGroup({
    groupId: new FormControl<number | null>(null, { validators: [Validators.required] }),
  });

  private readonly userId = computed<number | null>(() => {
    const raw = this.id();
    const parsed =
      typeof raw === 'number'
        ? raw
        : typeof raw === 'string' && /^\d+$/.test(raw.trim())
          ? Number(raw.trim())
          : Number.NaN;
    return Number.isInteger(parsed) && parsed > 0 ? parsed : null;
  });

  protected readonly canWrite = computed(() => this.access.canWrite('users'));

  protected readonly isSelf = computed(() => {
    const actor = normalizedEmail(this.session.user()?.email);
    const target = normalizedEmail(this.detail()?.email);
    return actor !== null && target !== null && actor === target;
  });

  protected readonly actions = computed<UserAllowedActions>(() => {
    if (!this.canWrite()) {
      return { approve: false, reject: false, reopen: false, disable: false, enable: false };
    }
    return allowedActions(this.detail()?.status, this.isSelf());
  });

  protected readonly canChangeGroup = computed(() => {
    if (!this.canWrite()) {
      return false;
    }
    const status: NormalizedUserStatus = normalizeUserStatus(this.detail()?.status);
    return status === 'APPROVED' || status === 'DISABLED';
  });

  protected readonly groupName = computed<string | null>(() => {
    const groupId = this.detail()?.groupId;
    if (typeof groupId !== 'number' || !Number.isInteger(groupId)) {
      return null;
    }
    return findNode(normalizeGroupTree(this.groups()), groupId)?.name ?? String(groupId);
  });

  protected readonly moduleRows = computed<readonly ModuleRoleRow[]>(() => {
    const rows: ModuleRoleRow[] = [];
    for (const module of this.detail()?.modules ?? []) {
      const code = module?.code;
      if (typeof code !== 'string' || code.length === 0) {
        continue;
      }
      rows.push({
        code,
        name: typeof module.name === 'string' && module.name.length > 0 ? module.name : code,
        role: normalizeModuleRole(module.role),
        options: roleOptionsForUser(code, this.access.role(code), this.isSelf()),
      });
    }
    return rows;
  });

  constructor() {
    effect((onCleanup) => {
      this.id();
      this.reloadTrigger();
      const subscription = this.loadData(true);
      onCleanup(() => subscription.unsubscribe());
    });
  }

  protected reload(): void {
    this.reloadTrigger.update((value) => value + 1);
  }

  protected onGroupSelected(value: number | null): void {
    this.selectedGroupId.set(value);
    const control = this.groupForm.controls.groupId;
    this.serverFieldErrors.clear(control);
    control.setValue(value);
    control.markAsTouched();
  }

  protected saveName(): void {
    if (this.savingName()) {
      return;
    }
    this.clearNameServerErrors();
    if (this.nameForm.invalid) {
      this.nameForm.markAllAsTouched();
      return;
    }
    const userId = this.userId();
    if (userId === null) {
      return;
    }
    const values = this.nameForm.getRawValue();
    const payload: UpdateUserRequest = this.editVersion.withVersion(this.versionKey(userId), {
      firstName: values.firstName.trim(),
      lastName: values.lastName.trim(),
    });
    const context = new HttpContext()
      .set(FIELD_ERRORS_CONTROL, this.nameForm)
      .set(OPTIMISTIC_LOCK_RELOAD, () => this.reloadAfterConflict());
    this.savingName.set(true);
    this.usersApi
      .update(userId, payload, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => {
          this.savingName.set(false);
          this.handleMutationSuccess(saved, 'users.messages.updated');
        },
        error: () => {
          this.savingName.set(false);
        },
      });
  }

  protected saveGroup(): void {
    if (this.savingGroup() || !this.canChangeGroup()) {
      return;
    }
    this.clearGroupServerErrors();
    const groupId = this.selectedGroupId();
    const userId = this.userId();
    if (groupId === null || userId === null) {
      this.groupForm.controls.groupId.markAsTouched();
      return;
    }
    const payload = this.editVersion.withVersion(this.versionKey(userId), { groupId });
    const context = new HttpContext()
      .set(FIELD_ERRORS_CONTROL, this.groupForm)
      .set(OPTIMISTIC_LOCK_RELOAD, () => this.reloadAfterConflict());
    this.savingGroup.set(true);
    this.usersApi
      .changeGroup(userId, payload, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => {
          this.savingGroup.set(false);
          this.handleMutationSuccess(saved, 'users.messages.groupChanged');
        },
        error: () => {
          this.savingGroup.set(false);
        },
      });
  }

  protected onRoleChange(moduleCode: string, value: unknown): void {
    if (!this.canWrite() || this.savingModuleCode() !== null) {
      return;
    }
    const role = normalizeModuleRole(value);
    const current = this.moduleRows().find((row) => row.code === moduleCode);
    if (current === undefined || current.role === role) {
      return;
    }
    const userId = this.userId();
    if (userId === null) {
      return;
    }
    this.savingModuleCode.set(moduleCode);
    this.usersApi
      .changeModuleRole(userId, moduleCode, role)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => {
          this.savingModuleCode.set(null);
          this.handleMutationSuccess(saved, 'users.messages.roleChanged');
        },
        error: () => {
          this.savingModuleCode.set(null);
        },
      });
  }

  protected openApproveDialog(): void {
    const current = this.detail();
    const userId = this.userId();
    if (current === null || userId === null || !this.canWrite() || !this.actions().approve) {
      return;
    }
    const data: ApproveUserDialogData = {
      user: current,
      groups: this.groups(),
      isSelf: this.isSelf(),
    };
    this.dialog
      .open<ApproveUserDialogComponent, ApproveUserDialogData, UserDetailResponse>(
        ApproveUserDialogComponent,
        {
          data,
          autoFocus: 'dialog',
          restoreFocus: true,
          width: 'min(36rem, 92vw)',
        },
      )
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((saved) => {
        if (saved) {
          this.handleMutationSuccess(saved, 'users.messages.approved');
        }
      });
  }

  protected reject(): void {
    this.confirmAction(
      {
        titleKey: 'users.confirm.rejectTitle',
        messageKey: 'users.confirm.rejectMessage',
        confirmKey: 'users.confirm.rejectConfirm',
      },
      (userId) => this.usersApi.reject(userId),
      'users.messages.rejected',
    );
  }

  protected reopen(): void {
    this.confirmAction(
      {
        titleKey: 'users.confirm.reopenTitle',
        messageKey: 'users.confirm.reopenMessage',
        confirmKey: 'users.confirm.reopenConfirm',
      },
      (userId) => this.usersApi.reopen(userId),
      'users.messages.reopened',
    );
  }

  protected disable(): void {
    this.confirmAction(
      {
        titleKey: 'users.confirm.disableTitle',
        messageKey: 'users.confirm.disableMessage',
        confirmKey: 'users.confirm.disableConfirm',
      },
      (userId) => this.usersApi.disable(userId),
      'users.messages.disabled',
    );
  }

  protected enable(): void {
    this.confirmAction(
      {
        titleKey: 'users.confirm.enableTitle',
        messageKey: 'users.confirm.enableMessage',
        confirmKey: 'users.confirm.enableConfirm',
      },
      (userId) => this.usersApi.enable(userId),
      'users.messages.enabled',
    );
  }

  private confirmAction(
    data: Omit<ConfirmDialogData, 'confirmTone'>,
    request: (userId: number) => Observable<UserDetailResponse>,
    successKey: string,
  ): void {
    const userId = this.userId();
    if (userId === null || !this.canWrite() || this.actionSaving()) {
      return;
    }
    this.confirmDialog
      .confirm({ ...data, confirmTone: 'warn' })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (!confirmed) {
          return;
        }
        this.actionSaving.set(true);
        request(userId)
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
            next: (saved) => {
              this.actionSaving.set(false);
              this.handleMutationSuccess(saved, successKey);
            },
            error: () => {
              this.actionSaving.set(false);
            },
          });
      });
  }

  private loadData(showLoading: boolean): Subscription {
    const userId = this.userId();
    if (userId === null) {
      this.detail.set(null);
      this.loading.set(false);
      this.errorKey.set('users.states.detailLoadError');
      return Subscription.EMPTY;
    }
    if (showLoading) {
      this.loading.set(true);
      this.errorKey.set(null);
    }
    const groups$ = this.usersApi.visibleGroups().pipe(catchError(() => of([])));
    return forkJoin({
      detail: this.usersApi.detail(userId),
      groups: groups$,
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ detail, groups }) => {
          this.groups.set(groups ?? []);
          this.applyDetail(detail, userId);
          this.errorKey.set(null);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          if (showLoading) {
            this.loading.set(false);
            if (isNotFound(error)) {
              this.detail.set(null);
              return;
            }
            this.errorKey.set('users.states.detailLoadError');
          }
        },
      });
  }

  private reloadAfterConflict(): void {
    this.loadData(false);
  }

  private applyDetail(detail: UserDetailResponse, userId: number): void {
    this.detail.set(detail);
    if (isValidVersion(detail.version)) {
      this.editVersion.set(this.versionKey(userId), detail.version);
    }
    this.nameForm.setValue(
      {
        firstName: typeof detail.firstName === 'string' ? detail.firstName : '',
        lastName: typeof detail.lastName === 'string' ? detail.lastName : '',
      },
      { emitEvent: false },
    );
    this.nameForm.markAsPristine();
    this.clearNameServerErrors();
    const groupId =
      typeof detail.groupId === 'number' && Number.isInteger(detail.groupId)
        ? detail.groupId
        : null;
    this.selectedGroupId.set(groupId);
    this.groupForm.controls.groupId.setValue(groupId, { emitEvent: false });
    this.clearGroupServerErrors();
  }

  private handleMutationSuccess(saved: UserDetailResponse, successKey: string): void {
    const actor = this.isActorEmail(saved.email);
    const userId = this.userId();
    if (userId !== null) {
      this.applyDetail(saved, userId);
    }
    this.notifications.showSuccessKey(successKey);
    this.refreshAfterMutation(actor);
  }

  private refreshAfterMutation(isActor: boolean): void {
    const refreshPending = (): void => {
      this.pendingUsers
        .refresh()
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({ error: () => undefined });
    };
    if (!isActor) {
      refreshPending();
      return;
    }
    this.access
      .reload()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => refreshPending(),
        error: () => refreshPending(),
      });
  }

  private isActorEmail(email: unknown): boolean {
    const actor = normalizedEmail(this.session.user()?.email);
    const target = normalizedEmail(email);
    return actor !== null && target !== null && actor === target;
  }

  private versionKey(userId: number): string {
    return `user:${userId}`;
  }

  private clearNameServerErrors(): void {
    this.serverFieldErrors.clear(this.nameForm.controls.firstName);
    this.serverFieldErrors.clear(this.nameForm.controls.lastName);
  }

  private clearGroupServerErrors(): void {
    this.serverFieldErrors.clear(this.groupForm.controls.groupId);
  }
}
