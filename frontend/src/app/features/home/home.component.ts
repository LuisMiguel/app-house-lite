import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

import { SessionService } from '../../core/auth-session/session.service';
import { AppIconsService } from '../../core/icons/app-icons.service';
import { MenuService } from '../../core/menu/menu.service';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';

@Component({
  selector: 'app-home',
  imports: [MatIconModule, MatListModule, PageHeaderComponent, RouterLink, TranslocoPipe],
  template: `
    <section class="app-home">
      <app-page-header titleKey="layout.home.title" subtitleKey="layout.home.welcome" />
      <p class="app-home__description">{{ 'layout.home.description' | transloco }}</p>

      <p class="app-home__greeting">
        @if (session.user()) {
          {{ 'auth.user.greeting' | transloco: { name: session.displayName() } }}
        } @else {
          {{ 'layout.home.greeting' | transloco }}
        }
      </p>

      <section class="app-home__modules" aria-labelledby="app-home-modules-title">
        <h2 id="app-home-modules-title" class="app-home__modules-title">
          {{ 'layout.home.modulesTitle' | transloco }}
        </h2>
        @if (menu.items().length > 0) {
          <mat-nav-list class="app-home__modules-list">
            @for (item of menu.items(); track item.code) {
              <a mat-list-item [routerLink]="item.route">
                <mat-icon matListItemIcon [svgIcon]="item.icon" aria-hidden="true" />
                <span matListItemTitle>{{ item.labelKey | transloco }}</span>
              </a>
            }
          </mat-nav-list>
        } @else {
          <p class="app-home__no-modules">{{ 'layout.home.noModules' | transloco }}</p>
        }
      </section>
    </section>
  `,
  styles: `
    .app-home__description,
    .app-home__no-modules {
      margin: 0;
    }

    .app-home__greeting {
      margin: 1rem 0 0;
      font-size: 1.125rem;
      font-weight: 600;
    }

    .app-home__modules {
      margin-top: 1.5rem;
    }

    .app-home__modules-title {
      margin: 0 0 0.5rem;
      font-size: 1rem;
      font-weight: 600;
    }

    .app-home__modules-list {
      padding: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class HomeComponent {
  protected readonly session = inject(SessionService);
  protected readonly menu = inject(MenuService);

  constructor() {
    inject(AppIconsService);
  }
}
