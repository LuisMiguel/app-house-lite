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
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { TranslocoPipe } from '@jsverse/transloco';
import { forkJoin } from 'rxjs';

import type { GroupResponse } from '../../core/api/generated/models/group-response';
import { OPTIMISTIC_LOCK_RELOAD } from '../../core/errors/error-context';
import { EditVersionService } from '../../core/version/edit-version.service';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { shouldCloseDialogOnError } from './group-dialog-errors';
import { type GroupNode, descendantIds, findNode, normalizeGroupTree } from './group-tree';
import {
  GroupTreeComponent,
  type GroupExpansionChange,
} from './group-tree.component';
import { GroupsApiService } from './groups-api.service';

export interface MoveGroupDialogData {
  readonly tree: readonly GroupNode[];
  readonly target: GroupNode;
}

function expandableIds(nodes: readonly GroupNode[]): number[] {
  const ids: number[] = [];
  for (const node of nodes) {
    if (node.children.length > 0) {
      ids.push(node.id, ...expandableIds(node.children));
    }
  }
  return ids;
}

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

@Component({
  selector: 'app-move-group-dialog',
  imports: [
    EmptyStateComponent,
    GroupTreeComponent,
    MatButtonModule,
    MatDialogModule,
    TranslocoPipe,
  ],
  template: `
    <h2 mat-dialog-title>{{ 'groups.move.title' | transloco }}</h2>
    <mat-dialog-content class="app-move-group">
      <p class="app-move-group__hint">{{ 'groups.move.hint' | transloco }}</p>
      @if (tree().length === 0) {
        <app-empty-state messageKey="groups.tree.empty" />
      } @else {
        <app-group-tree
          [nodes]="tree()"
          [selectedId]="selectedId()"
          [expandedIds]="expandedIds()"
          [disabledIds]="disabledIds()"
          [labelKey]="'groups.move.treeLabel'"
          (nodeSelected)="onSelect($event)"
          (expansionChange)="onExpansionChange($event)"
        />
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="cancel()">
        {{ 'shared.actions.cancel' | transloco }}
      </button>
      <button mat-flat-button type="button" [disabled]="!canConfirm()" (click)="confirm()">
        {{ (saving() ? 'groups.move.saving' : 'groups.move.confirm') | transloco }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .app-move-group {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
    }

    .app-move-group__hint {
      margin: 0;
      font-size: 0.875rem;
      opacity: 0.8;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MoveGroupDialogComponent {
  protected readonly data = inject<MoveGroupDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<MoveGroupDialogComponent, GroupResponse>>(
    MatDialogRef,
  );
  private readonly groupsApi = inject(GroupsApiService);
  private readonly editVersion = inject(EditVersionService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly tree = signal<readonly GroupNode[]>(this.data.tree);
  protected readonly expandedIds = signal<readonly number[]>(
    expandableIds(this.data.tree),
  );
  protected readonly selectedId = signal<number | null>(null);
  protected readonly saving = signal(false);
  protected readonly disabledIds = computed(() =>
    descendantIds(this.tree(), this.data.target.id),
  );
  protected readonly canConfirm = computed(() => {
    const id = this.selectedId();
    return id !== null && !this.disabledIds().includes(id) && !this.saving();
  });

  constructor() {
    const key = this.versionKey(this.data.target.id);
    if (this.editVersion.get(key) === null) {
      this.editVersion.set(key, this.data.target.version);
    }
  }

  protected cancel(): void {
    this.dialogRef.close();
  }

  protected onSelect(node: GroupNode): void {
    if (this.disabledIds().includes(node.id)) {
      return;
    }
    this.selectedId.set(node.id);
  }

  protected onExpansionChange(change: GroupExpansionChange): void {
    this.expandedIds.update((ids) => {
      const alreadyExpanded = ids.includes(change.id);
      if (alreadyExpanded === change.expanded) {
        return ids;
      }
      return change.expanded ? [...ids, change.id] : ids.filter((id) => id !== change.id);
    });
  }

  protected confirm(): void {
    if (!this.canConfirm()) {
      return;
    }
    const parentId = this.selectedId();
    if (parentId === null) {
      return;
    }
    const targetId = this.data.target.id;
    const payload = this.editVersion.withVersion(this.versionKey(targetId), { parentId });
    const context = new HttpContext().set(OPTIMISTIC_LOCK_RELOAD, () =>
      this.reloadAfterConflict(),
    );
    this.saving.set(true);
    this.groupsApi
      .move(targetId, payload, context)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (saved) => this.handleSuccess(saved),
        error: (error: unknown) => this.handleError(error),
      });
  }

  private handleSuccess(saved: GroupResponse): void {
    this.saving.set(false);
    if (isValidVersion(saved.version)) {
      this.editVersion.set(this.versionKey(this.data.target.id), saved.version);
    }
    this.dialogRef.close(saved);
  }

  private handleError(error: unknown): void {
    this.saving.set(false);
    if (shouldCloseDialogOnError(error)) {
      this.dialogRef.close();
    }
  }

  private reloadAfterConflict(): void {
    const targetId = this.data.target.id;
    forkJoin({
      tree: this.groupsApi.tree(),
      version: this.groupsApi.getVersion(targetId),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ tree, version }) => {
          const normalized = normalizeGroupTree(tree);
          this.tree.set(normalized);
          this.expandedIds.set(expandableIds(normalized));
          this.editVersion.set(this.versionKey(targetId), version);
          const current = this.selectedId();
          if (
            current !== null &&
            (findNode(normalized, current) === null ||
              descendantIds(normalized, targetId).includes(current))
          ) {
            this.selectedId.set(null);
          }
        },
        error: (error: unknown) => this.handleError(error),
      });
  }

  private versionKey(id: number): string {
    return `group:${id}`;
  }
}
