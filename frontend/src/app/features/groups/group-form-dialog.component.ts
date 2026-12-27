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
import { TranslocoPipe } from '@jsverse/transloco';

import type { CreateGroupRequest } from '../../core/api/generated/models/create-group-request';
import type { GroupResponse } from '../../core/api/generated/models/group-response';
import { FIELD_ERRORS_CONTROL, OPTIMISTIC_LOCK_RELOAD } from '../../core/errors/error-context';
import { ServerFieldErrorsService } from '../../core/errors/server-field-errors.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { FieldErrorComponent } from '../../shared/forms/field-error/field-error.component';
import { shouldCloseDialogOnError } from './group-dialog-errors';
import type { GroupNode } from './group-tree';
import { GroupsApiService } from './groups-api.service';

const NAME_MAX_LENGTH = 120;
const DESCRIPTION_MAX_LENGTH = 500;

export type GroupFormDialogData =
  | { readonly mode: 'create'; readonly parentId: number }
  | { readonly mode: 'edit'; readonly node: GroupNode };

function nonBlankValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'string' && value.trim().length > 0 ? null : { required: true };
}

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

@Component({
  selector: 'app-group-form-dialog',
  imports: [
    FieldErrorComponent,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    ReactiveFormsModule,
    TranslocoPipe,
  ],
  template: `
    <form class="app-group-form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h2 mat-dialog-title>{{ titleKey | transloco }}</h2>
      <mat-dialog-content class="app-group-form__content">
        <div class="app-group-form__field">
          <mat-form-field appearance="outline">
            <mat-label>{{ 'groups.form.name' | transloco }}</mat-label>
            <input matInput type="text" formControlName="name" autocomplete="off" />
          </mat-form-field>
          <app-field-error [control]="form.controls.name" />
        </div>
        <div class="app-group-form__field">
          <mat-form-field appearance="outline">
            <mat-label>{{ 'groups.form.description' | transloco }}</mat-label>
            <textarea matInput formControlName="description" rows="3"></textarea>
          </mat-form-field>
          <app-field-error [control]="form.controls.description" />
        </div>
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
    .app-group-form__content {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
    }

    .app-group-form__field {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GroupFormDialogComponent {
  protected readonly data = inject<GroupFormDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<GroupFormDialogComponent, GroupResponse>>(
    MatDialogRef,
  );
  private readonly groupsApi = inject(GroupsApiService);
  private readonly editVersion = inject(EditVersionService);
  private readonly serverFieldErrors = inject(ServerFieldErrorsService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly saving = signal(false);
  protected readonly titleKey =
    this.data.mode === 'edit' ? 'groups.form.editTitle' : 'groups.form.createTitle';

  protected readonly form = new FormGroup({
    name: new FormControl(this.data.mode === 'edit' ? this.data.node.name : '', {
      nonNullable: true,
      validators: [nonBlankValidator, Validators.maxLength(NAME_MAX_LENGTH)],
    }),
    description: new FormControl(this.data.mode === 'edit' ? this.data.node.description : '', {
      nonNullable: true,
      validators: [Validators.maxLength(DESCRIPTION_MAX_LENGTH)],
    }),
  });

  protected readonly submitLabelKey = computed(() => {
    if (this.saving()) {
      return 'groups.form.saving';
    }
    return this.data.mode === 'edit' ? 'groups.form.save' : 'groups.form.create';
  });

  constructor() {
    if (this.data.mode === 'edit') {
      const key = this.versionKey(this.data.node.id);
      if (this.editVersion.get(key) === null) {
        this.editVersion.set(key, this.data.node.version);
      }
    }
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
      const body: CreateGroupRequest = { name, description, parentId: this.data.parentId };
      const context = new HttpContext().set(FIELD_ERRORS_CONTROL, this.form);
      this.groupsApi
        .create(body, context)
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: (saved) => this.handleSuccess(saved),
          error: (error: unknown) => this.handleError(error),
        });
      return;
    }

    const node = this.data.node;
    const payload = this.editVersion.withVersion(this.versionKey(node.id), {
      name,
      description,
    });
    const context = new HttpContext()
      .set(FIELD_ERRORS_CONTROL, this.form)
      .set(OPTIMISTIC_LOCK_RELOAD, () => this.reloadVersion(node.id));
    this.groupsApi
      .update(node.id, payload, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => this.handleSuccess(saved),
        error: (error: unknown) => this.handleError(error),
      });
  }

  private handleSuccess(saved: GroupResponse): void {
    this.saving.set(false);
    if (this.data.mode === 'edit') {
      this.updateVersion(this.data.node.id, saved.version);
    } else if (typeof saved.id === 'number' && Number.isInteger(saved.id)) {
      this.updateVersion(saved.id, saved.version);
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
    this.groupsApi
      .getVersion(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (version) => this.updateVersion(id, version),
        error: (error: unknown) => this.handleError(error),
      });
  }

  private updateVersion(id: number, version: unknown): void {
    if (isValidVersion(version)) {
      this.editVersion.set(this.versionKey(id), version);
    }
  }

  private clearServerErrors(): void {
    this.serverFieldErrors.clear(this.form.controls.name);
    this.serverFieldErrors.clear(this.form.controls.description);
  }

  private versionKey(id: number): string {
    return `group:${id}`;
  }
}
