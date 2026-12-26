import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';

@Component({
  selector: 'app-module-placeholder',
  imports: [PageHeaderComponent, RouterOutlet, TranslocoPipe],
  template: `
    <section class="app-placeholder">
      @if (!childActive()) {
        <app-page-header [titleKey]="resolvedTitleKey()" />
        <p class="app-placeholder__description">
          {{ 'shared.placeholder.description' | transloco }}
        </p>
      }
      <router-outlet
        (activate)="childActive.set(true)"
        (deactivate)="childActive.set(false)"
      />
    </section>
  `,
  styles: `
    .app-placeholder__description {
      margin: 0;
      opacity: 0.85;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ModulePlaceholderComponent {
  readonly titleKey = input<string | undefined>('menu.title');
  protected readonly resolvedTitleKey = computed(() => this.titleKey() ?? 'menu.title');
  protected readonly childActive = signal(false);
}
