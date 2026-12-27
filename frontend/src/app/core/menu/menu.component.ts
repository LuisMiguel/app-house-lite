import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  output,
} from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

import { AppIconsService } from '../icons/app-icons.service';
import { PendingUsersService } from '../users-pending/pending-users.service';
import { MenuService } from './menu.service';

@Component({
  selector: 'app-menu',
  imports: [MatIconModule, MatListModule, RouterLink, RouterLinkActive, TranslocoPipe],
  template: `
    @if (menu.groups().length > 0) {
      <nav class="app-menu" [attr.aria-label]="'menu.title' | transloco">
        @for (group of menu.groups(); track group.id) {
          <h2 class="app-menu__group-title">{{ group.labelKey | transloco }}</h2>
          <mat-nav-list class="app-menu__list">
            @for (item of group.items; track item.code) {
              <a
                mat-list-item
                class="app-menu__link"
                [routerLink]="item.route"
                routerLinkActive="app-menu__link--active"
                (click)="itemSelected.emit()"
              >
                <mat-icon matListItemIcon [svgIcon]="item.icon" aria-hidden="true" />
                <span matListItemTitle>{{ item.labelKey | transloco }}</span>
                @if (item.code === 'users' && pendingCount() > 0) {
                  <span
                    matListItemMeta
                    class="app-menu__badge"
                    [attr.aria-label]="
                      'menu.pendingUsers' | transloco: { count: pendingCount() }
                    "
                  >
                    <span aria-hidden="true">{{ pendingCount() }}</span>
                  </span>
                }
              </a>
            }
          </mat-nav-list>
        }
      </nav>
    }
  `,
  styles: `
    .app-menu {
      padding: 0.75rem 0.5rem;
    }

    .app-menu__group-title {
      margin: 0.5rem 1rem;
      font-size: 0.75rem;
      font-weight: 600;
      letter-spacing: 0.04em;
      text-transform: uppercase;
    }

    .app-menu__link--active {
      background-color: var(--mat-sys-secondary-container);
    }

    .app-menu__badge {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-width: 1.5rem;
      padding: 0 0.375rem;
      border-radius: 9999px;
      background-color: var(--mat-sys-primary);
      color: var(--mat-sys-on-primary);
      font-size: 0.75rem;
      font-weight: 600;
      line-height: 1.5rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MenuComponent {
  protected readonly menu = inject(MenuService);
  protected readonly pending = inject(PendingUsersService);
  protected readonly pendingCount = computed(() => this.pending.count() ?? 0);
  readonly itemSelected = output<void>();

  constructor() {
    inject(AppIconsService);
  }
}
