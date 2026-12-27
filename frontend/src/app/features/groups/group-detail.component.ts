import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslocoPipe } from '@jsverse/transloco';

import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import type { GroupNode } from './group-tree';

@Component({
  selector: 'app-group-detail',
  imports: [LocalizedDatePipe, TranslocoPipe],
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
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GroupDetailComponent {
  readonly node = input.required<GroupNode>();
  readonly parentName = input<string | null>(null);
}
