import { ChangeDetectionStrategy, Component, DestroyRef, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule, MatMenuTrigger } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterOutlet } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

import { SessionService } from '../auth-session/session.service';
import { AccessService } from '../access.service';
import { AppIconsService } from '../icons/app-icons.service';
import { MenuComponent } from '../menu/menu.component';
import { PendingUsersService } from '../users-pending/pending-users.service';
import { LanguageSelectorComponent } from '../../shared/ui/language-selector/language-selector.component';
import { ViewportService } from './viewport.service';

@Component({
  selector: 'app-main-layout',
  imports: [
    LanguageSelectorComponent,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatSidenavModule,
    MatToolbarModule,
    MenuComponent,
    RouterOutlet,
    TranslocoPipe,
  ],
  template: `
    <div class="app-layout">
      <mat-toolbar class="app-layout__toolbar">
        @if (!viewport.isDesktop()) {
          <button
            mat-icon-button
            type="button"
            [attr.aria-label]="'layout.openMenu' | transloco"
            (click)="toggleSidenav()"
          >
            <mat-icon svgIcon="menu" aria-hidden="true" />
          </button>
        }
        <span class="app-layout__title min-w-0 truncate">{{ 'layout.appName' | transloco }}</span>
        <span class="app-layout__spacer"></span>
        <button
          #userMenuTrigger="matMenuTrigger"
          mat-button
          type="button"
          class="app-layout__user-button"
          [matMenuTriggerFor]="userMenu"
          aria-haspopup="menu"
          [attr.aria-label]="'auth.menu.userMenu' | transloco"
        >
          <span class="app-layout__user-name truncate">{{ session.displayName() }}</span>
        </button>
        <mat-menu #userMenu="matMenu">
          <div class="app-layout__menu-language">
            <app-language-selector />
          </div>
          <button mat-menu-item type="button" (click)="onLogout(userMenuTrigger)">
            <span>{{ 'auth.menu.logout' | transloco }}</span>
          </button>
        </mat-menu>
      </mat-toolbar>

      <mat-sidenav-container class="app-layout__container">
        <mat-sidenav
          class="app-layout__sidenav"
          [mode]="viewport.isDesktop() ? 'side' : 'over'"
          [opened]="sidenavOpened()"
          (openedChange)="onSidenavOpenedChange($event)"
        >
          <app-menu (itemSelected)="onMenuSelected()" />
        </mat-sidenav>
        <mat-sidenav-content class="app-layout__content">
          <main class="app-layout__main min-w-0">
            <router-outlet />
          </main>
        </mat-sidenav-content>
      </mat-sidenav-container>
    </div>
  `,
  styles: `
    .app-layout {
      display: flex;
      flex-direction: column;
      min-height: 100dvh;
    }

    .app-layout__toolbar {
      gap: 0.5rem;
    }

    .app-layout__title {
      font-size: 1.125rem;
      font-weight: 600;
    }

    .app-layout__spacer {
      flex: 1 1 auto;
    }

    .app-layout__user-button {
      min-width: 0;
      max-width: 45vw;
    }

    .app-layout__user-name {
      display: inline-block;
      max-width: 100%;
      vertical-align: middle;
    }

    .app-layout__menu-language {
      display: flex;
      justify-content: center;
      padding: 0.5rem 1rem;
    }

    .app-layout__container {
      flex: 1 1 auto;
    }

    .app-layout__sidenav {
      width: 16rem;
      max-width: 80vw;
    }

    .app-layout__main {
      max-width: 100%;
      padding: 1rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MainLayoutComponent {
  protected readonly viewport = inject(ViewportService);
  protected readonly session = inject(SessionService);
  protected readonly sidenavOpened = signal(this.viewport.isDesktop());
  private readonly access = inject(AccessService);
  private readonly pendingUsers = inject(PendingUsersService);

  constructor() {
    inject(AppIconsService);
    const destroyRef = inject(DestroyRef);
    this.access
      .ensureLoaded()
      .pipe(takeUntilDestroyed(destroyRef))
      .subscribe({
        next: () => this.pendingUsers.start(),
        error: () => undefined,
      });
    destroyRef.onDestroy(() => {
      this.pendingUsers.stop();
      this.access.reset();
    });
    effect(() => {
      this.sidenavOpened.set(this.viewport.isDesktop());
    });
  }

  protected toggleSidenav(): void {
    this.sidenavOpened.update((opened) => !opened);
  }

  protected onSidenavOpenedChange(opened: boolean): void {
    if (!opened) {
      this.sidenavOpened.set(false);
    }
  }

  protected onMenuSelected(): void {
    if (!this.viewport.isDesktop()) {
      this.sidenavOpened.set(false);
    }
  }

  protected onLogout(trigger: MatMenuTrigger): void {
    this.session.logout();
    trigger.closeMenu();
  }
}
