import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectChange, MatSelectModule } from '@angular/material/select';
import { TranslocoPipe } from '@jsverse/transloco';

import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import { normalizeGroupTree, type GroupNode } from '../groups/group-tree';

export interface UserGroupOption {
  readonly id: number;
  readonly name: string;
  readonly depth: number;
}

function flattenNodes(
  nodes: readonly GroupNode[],
  depth = 0,
  result: UserGroupOption[] = [],
): UserGroupOption[] {
  for (const node of nodes) {
    result.push({ id: node.id, name: node.name, depth });
    flattenNodes(node.children, depth + 1, result);
  }
  return result;
}

@Component({
  selector: 'app-user-group-select',
  imports: [MatFormFieldModule, MatSelectModule, TranslocoPipe],
  template: `
    <mat-form-field
      class="app-user-group-select"
      appearance="outline"
      subscriptSizing="dynamic"
    >
      <mat-label>{{ labelKey() | transloco }}</mat-label>
      <mat-select
        [value]="selectedId()"
        [aria-label]="ariaLabelKey() | transloco"
        (selectionChange)="onSelectionChange($event)"
      >
        @if (allowEmpty()) {
          <mat-option [value]="null">{{ 'users.group.all' | transloco }}</mat-option>
        }
        @for (option of options(); track option.id) {
          <mat-option [value]="option.id">
            <span
              class="app-user-group-select__label"
              [style.padding-left.rem]="option.depth * 1.25"
              >{{ option.name }}</span
            >
          </mat-option>
        }
      </mat-select>
    </mat-form-field>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .app-user-group-select {
      width: 100%;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UserGroupSelectComponent {
  readonly nodes = input.required<
    readonly (GroupTreeNodeResponse | null | undefined)[] | null | undefined
  >();
  readonly selectedId = input<number | null>(null);
  readonly allowEmpty = input(false);
  readonly labelKey = input('users.group.label');
  readonly ariaLabelKey = input('users.group.ariaLabel');
  readonly selectionChange = output<number | null>();

  protected readonly options = computed<UserGroupOption[]>(() =>
    flattenNodes(normalizeGroupTree(this.nodes())),
  );

  protected onSelectionChange(event: MatSelectChange): void {
    const value: unknown = event.value;
    this.selectionChange.emit(
      typeof value === 'number' && Number.isInteger(value) ? value : null,
    );
  }
}
