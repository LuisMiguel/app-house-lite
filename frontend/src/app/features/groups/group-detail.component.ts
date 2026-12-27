import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { TranslocoPipe } from '@jsverse/transloco';

import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import type { GroupNode } from './group-tree';

@Component({
  selector: 'app-group-detail',
  imports: [LocalizedDatePipe, MatButtonModule, TranslocoPipe],
  template: `
    <section class="app-group-detail" [attr.aria-label]="'groups.detail.title' | transloco">
      <h2 class="app-group-detail__title">{{ 'groups.detail.title' | transloco }}</h2>
      <dl class="app-group-detail__fields">
        <div class="app-group-detail__field">
          <dt>{{ 'groups.detail.name' | transloco }}</dt>
          <dd>{{ node().name }}</dd>
        </div>
        <div class="app-group-detail__field">
          <dt>{{ 'groups.detail.description' | transloco }}</dt>
          <dd>
            @if (node().description.length > 0) {
              {{ node().description }}
            } @else {
              {{ 'groups.detail.noDescription' | transloco }}
            }
          </dd>
        </div>
        <div class="app-group-detail__field">
          <dt>{{ 'groups.detail.createdAt' | transloco }}</dt>
          <dd>{{ node().createdAt | localizedDate }}</dd>
        </div>
        <div class="app-group-detail__field">
          <dt>{{ 'groups.detail.parent' | transloco }}</dt>
          <dd>
            @if (parentName(); as name) {
              {{ name }}
            } @else if (node().parentId === null) {
              {{ 'groups.detail.noParent' | transloco }}
            } @else {
              {{ 'groups.detail.parentOutOfScope' | transloco }}
            }
          </dd>
        </div>
      </dl>
      @if (canWrite()) {
        <div class="app-group-detail__actions">
          <button mat-flat-button type="button" (click)="createChild.emit()">
            {{ 'groups.actions.newChild' | transloco }}
          </button>
          <button mat-button type="button" (click)="edit.emit()">
            {{ 'groups.actions.edit' | transloco }}
          </button>
          @if (!isRoot()) {
            <button mat-button type="button" (click)="move.emit()">
              {{ 'groups.actions.move' | transloco }}
            </button>
            <button mat-button type="button" color="warn" (click)="remove.emit()">
              {{ 'groups.actions.delete' | transloco }}
            </button>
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

    .app-group-detail {
      min-width: 0;
      padding: 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-group-detail__title {
      margin: 0 0 0.75rem;
      font-size: 1.125rem;
      font-weight: 600;
    }

    .app-group-detail__fields {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 0.75rem;
      margin: 0;
    }

    .app-group-detail__field {
      min-width: 0;
    }

    .app-group-detail__field dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-group-detail__field dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-group-detail__actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
      margin-top: 1rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GroupDetailComponent {
  readonly node = input.required<GroupNode>();
  readonly parentName = input<string | null>(null);
  readonly canWrite = input(false);
  readonly isRoot = input(false);
  readonly createChild = output<void>();
  readonly edit = output<void>();
  readonly move = output<void>();
  readonly remove = output<void>();
}
