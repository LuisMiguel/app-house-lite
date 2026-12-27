import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTreeModule } from '@angular/material/tree';
import { TranslocoPipe } from '@jsverse/transloco';

import { AppIconsService } from '../../core/icons/app-icons.service';
import type { GroupNode } from './group-tree';

export interface GroupExpansionChange {
  readonly id: number;
  readonly expanded: boolean;
}

@Component({
  selector: 'app-group-tree',
  imports: [MatButtonModule, MatIconModule, MatTreeModule, TranslocoPipe],
  template: `
    <mat-tree
      class="app-group-tree"
      [dataSource]="dataSource()"
      [childrenAccessor]="childrenAccessor"
      [trackBy]="trackBy"
      [expansionKey]="expansionKey"
      [attr.aria-label]="labelKey() | transloco"
    >
      <mat-nested-tree-node
        *matTreeNodeDef="let node"
        class="app-group-tree__node"
        [isExpandable]="hasChildren(node)"
        [isExpanded]="isExpanded(node.id)"
        [isDisabled]="isDisabled(node.id)"
        [attr.aria-selected]="isSelected(node.id) ? 'true' : 'false'"
        [attr.aria-disabled]="isDisabled(node.id) ? 'true' : null"
        [cdkTreeNodeTypeaheadLabel]="node.name"
        (activation)="onActivate(node)"
        (expandedChange)="onExpandedChange(node, $event)"
      >
        <div class="app-group-tree__row">
          @if (hasChildren(node)) {
            <button
              mat-icon-button
              type="button"
              class="app-group-tree__toggle"
              matTreeNodeToggle
              [attr.aria-label]="toggleLabelKey(node.id) | transloco: { name: node.name }"
            >
              <mat-icon
                class="app-group-tree__chevron"
                [class.app-group-tree__chevron--expanded]="isExpanded(node.id)"
                svgIcon="chevron_right"
                aria-hidden="true"
              />
            </button>
          } @else {
            <span class="app-group-tree__toggle-spacer" aria-hidden="true"></span>
          }
          <button
            type="button"
            class="app-group-tree__label"
            tabindex="-1"
            [disabled]="isDisabled(node.id)"
            (click)="onSelect(node)"
          >
            {{ node.name }}
          </button>
        </div>
        @if (hasChildren(node) && isExpanded(node.id)) {
          <div class="app-group-tree__children" role="group">
            <ng-container matTreeNodeOutlet />
          </div>
        }
      </mat-nested-tree-node>
    </mat-tree>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-group-tree {
      max-width: 100%;
      background: transparent;
    }

    .app-group-tree__node {
      display: block;
      min-width: 0;
    }

    .app-group-tree__row {
      display: flex;
      align-items: center;
      gap: 0.25rem;
      min-width: 0;
      min-height: 2.5rem;
      cursor: pointer;
      border-radius: 0.25rem;
    }

    .app-group-tree__row:hover {
      background-color: var(--mat-sys-surface-container-high);
    }

    .app-group-tree__node[aria-selected='true'] > .app-group-tree__row {
      background-color: var(--mat-sys-secondary-container);
    }

    .app-group-tree__node[aria-disabled='true'] > .app-group-tree__row {
      cursor: not-allowed;
      opacity: 0.6;
    }

    .app-group-tree__toggle {
      flex: 0 0 auto;
      width: 2rem;
      height: 2rem;
      padding: 0;
      --mat-icon-button-state-layer-size: 2rem;
    }

    .app-group-tree__toggle-spacer {
      flex: 0 0 auto;
      width: 2rem;
    }

    .app-group-tree__chevron {
      width: 1.25rem;
      height: 1.25rem;
      font-size: 1.25rem;
      transition: transform 150ms ease;
    }

    .app-group-tree__chevron--expanded {
      transform: rotate(90deg);
    }

    .app-group-tree__label {
      flex: 1 1 auto;
      min-width: 0;
      padding: 0.5rem 0.25rem;
      border: 0;
      background: transparent;
      color: inherit;
      font: inherit;
      text-align: start;
      cursor: pointer;
      overflow-wrap: anywhere;
    }

    .app-group-tree__label:disabled {
      cursor: not-allowed;
    }

    .app-group-tree__children {
      margin-inline-start: 1rem;
      min-width: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GroupTreeComponent {
  readonly nodes = input.required<readonly GroupNode[]>();
  readonly selectedId = input<number | null>(null);
  readonly expandedIds = input<readonly number[]>([]);
  readonly disabledIds = input<readonly number[]>([]);
  readonly labelKey = input<string>('groups.tree.label');
  readonly nodeSelected = output<GroupNode>();
  readonly expansionChange = output<GroupExpansionChange>();

  protected readonly dataSource = computed<GroupNode[]>(() => [...this.nodes()]);
  protected readonly childrenAccessor = (node: GroupNode): GroupNode[] => node.children;
  // Nested tree nodes cache their direct children from the node object they were
  // created with, so views are recreated whenever a new tree snapshot arrives.
  protected readonly trackBy = (_index: number, node: GroupNode): GroupNode => node;
  protected readonly expansionKey = (node: GroupNode): number => node.id;

  private readonly expandedSet = computed(() => new Set(this.expandedIds()));
  private readonly disabledSet = computed(() => new Set(this.disabledIds()));

  constructor() {
    inject(AppIconsService);
  }

  protected hasChildren(node: GroupNode): boolean {
    return node.children.length > 0;
  }

  protected isExpanded(id: number): boolean {
    return this.expandedSet().has(id);
  }

  protected isDisabled(id: number): boolean {
    return this.disabledSet().has(id);
  }

  protected isSelected(id: number): boolean {
    return this.selectedId() === id;
  }

  protected toggleLabelKey(id: number): string {
    return this.isExpanded(id) ? 'groups.tree.collapse' : 'groups.tree.expand';
  }

  protected onSelect(node: GroupNode): void {
    if (this.isDisabled(node.id)) {
      return;
    }
    this.nodeSelected.emit(node);
  }

  protected onActivate(node: GroupNode): void {
    if (this.isDisabled(node.id)) {
      return;
    }
    this.nodeSelected.emit(node);
  }

  protected onExpandedChange(node: GroupNode, expanded: boolean): void {
    this.expansionChange.emit({ id: node.id, expanded });
  }
}
