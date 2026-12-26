import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TranslocoPipe } from '@jsverse/transloco';

import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';

@Component({
  selector: 'app-home',
  imports: [PageHeaderComponent, TranslocoPipe],
  template: `
    <section class="app-home">
      <app-page-header titleKey="layout.home.title" subtitleKey="layout.home.welcome" />
      <p class="app-home__description">{{ 'layout.home.description' | transloco }}</p>
    </section>
  `,
  styles: `
    .app-home__description {
      margin: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class HomeComponent {}
