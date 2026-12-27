import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslocoPipe } from '@jsverse/transloco';

import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { EditVersionService } from '../../core/version/edit-version.service';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import {
  type GroupNode,
  findNode,
  normalizeGroupTree,
  reconcile,
} from './group-tree';
import {
  GroupTreeComponent,
  type GroupExpansionChange,
} from './group-tree.component';
import { GroupDetailComponent } from './group-detail.component';
import { GroupUsersComponent } from './group-users.component';
import { GroupsApiService } from './groups-api.service';

@Component({
  selector: 'app-groups-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    GroupDetailComponent,
    GroupTreeComponent,
    GroupUsersComponent,
    LoadingStateComponent,
    MatButtonModule,
    PageHeaderComponent,
    TranslocoPipe,
  ],
  template: `
    <section class="app-groups-page">
      <app-page-header titleKey="groups.title" subtitleKey="groups.subtitle" />

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="load()" />
      } @else if (viewport.isDesktop()) {
        <div class="app-groups-page__desktop">
          <aside class="app-groups-page__tree min-w-0">
            @if (tree().length === 0) {
              <app-empty-state messageKey="groups.tree.empty" />
            } @else {
              <app-group-tree
                [nodes]="tree()"
                [selectedId]="selectedId()"
                [expandedIds]="expandedIds()"
                (nodeSelected)="onNodeSelected($event)"
                (expansionChange)="onExpansionChange($event)"
              />
            }
          </aside>
          <div class="app-groups-page__detail min-w-0">
            @if (selectedNode(); as node) {
              <app-group-detail [node]="node" [parentName]="parentName()" />
              <app-group-users [groupId]="node.id" />
            } @else {
              <p class="app-groups-page__hint">{{ 'groups.tree.noSelection' | transloco }}</p>
            }
          </div>
        </div>
      } @else if (showMobileDetail()) {
        <div class="app-groups-page__mobile-detail min-w-0">
          <button
            mat-button
            type="button"
            class="app-groups-page__back"
            (click)="backToTree()"
          >
            {{ 'groups.detail.backToTree' | transloco }}
          </button>
          @if (selectedNode(); as node) {
            <app-group-detail [node]="node" [parentName]="parentName()" />
            <app-group-users [groupId]="node.id" />
          }
        </div>
      } @else {
        <div class="app-groups-page__mobile-tree min-w-0">
          @if (tree().length === 0) {
            <app-empty-state messageKey="groups.tree.empty" />
          } @else {
            <app-group-tree
              [nodes]="tree()"
              [selectedId]="selectedId()"
              [expandedIds]="expandedIds()"
              (nodeSelected)="onNodeSelected($event)"
              (expansionChange)="onExpansionChange($event)"
            />
          }
        </div>
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-groups-page {
      min-width: 0;
      max-width: 100%;
    }

    .app-groups-page__desktop {
      display: grid;
      grid-template-columns: minmax(14rem, 22rem) minmax(0, 1fr);
      gap: 1.5rem;
      align-items: start;
      min-width: 0;
    }

    .app-groups-page__tree {
      padding: 0.5rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
      overflow-x: hidden;
    }

    .app-groups-page__detail {
      min-width: 0;
    }

    .app-groups-page__hint {
      margin: 0;
      padding: 1rem;
      border: 1px dashed var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-groups-page__mobile-tree,
    .app-groups-page__mobile-detail {
      min-width: 0;
    }

    .app-groups-page__back {
      margin-bottom: 0.75rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GroupsPageComponent {
  protected readonly viewport = inject(ViewportService);
  private readonly groupsApi = inject(GroupsApiService);
  private readonly editVersion = inject(EditVersionService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly tree = signal<readonly GroupNode[]>([]);
  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly selectedId = signal<number | null>(null);
  protected readonly expandedIds = signal<readonly number[]>([]);
  protected readonly mobileView = signal<'tree' | 'detail'>('tree');

  private initialized = false;

  protected readonly selectedNode = computed(() => {
    const id = this.selectedId();
    return id === null ? null : findNode(this.tree(), id);
  });

  protected readonly parentName = computed(() => {
    const node = this.selectedNode();
    if (node === null || node.parentId === null) {
      return null;
    }
    return findNode(this.tree(), node.parentId)?.name ?? null;
  });

  protected readonly showMobileDetail = computed(
    () =>
      !this.viewport.isDesktop() &&
      this.mobileView() === 'detail' &&
      this.selectedNode() !== null,
  );

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    this.groupsApi
      .tree()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (rawNodes) => {
          this.applyTree(rawNodes);
          this.loading.set(false);
        },
        error: () => {
          this.errorKey.set('groups.tree.loadError');
          this.loading.set(false);
        },
      });
  }

  protected onNodeSelected(node: GroupNode): void {
    this.selectedId.set(node.id);
    if (!this.viewport.isDesktop()) {
      this.mobileView.set('detail');
    }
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

  protected backToTree(): void {
    this.mobileView.set('tree');
  }

  private applyTree(rawNodes: readonly GroupTreeNodeResponse[]): void {
    const tree = normalizeGroupTree(rawNodes);
    this.tree.set(tree);
    this.registerVersions(tree);

    if (!this.initialized) {
      this.initialized = true;
      this.expandedIds.set(
        tree.filter((node) => node.children.length > 0).map((node) => node.id),
      );
      this.selectedId.set(null);
      return;
    }

    const state = reconcile(tree, {
      selectedId: this.selectedId(),
      expandedIds: this.expandedIds(),
    });
    this.selectedId.set(state.selectedId);
    this.expandedIds.set([...state.expandedIds]);
  }

  private registerVersions(nodes: readonly GroupNode[]): void {
    for (const node of nodes) {
      this.editVersion.set(`group:${node.id}`, node.version);
      this.registerVersions(node.children);
    }
  }
}
