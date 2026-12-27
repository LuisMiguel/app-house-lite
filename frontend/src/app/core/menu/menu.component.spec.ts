import { provideHttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, type WritableSignal, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { PendingUsersService } from '../users-pending/pending-users.service';
import type { MenuGroup } from './menu.service';
import { MenuComponent } from './menu.component';
import { MenuService } from './menu.service';

@Component({
  template: '',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
class EmptyRouteComponent {}

describe('MenuComponent', () => {
  let pendingCountState: WritableSignal<number | null>;

  function setup(groups: readonly MenuGroup[], pendingCount: number | null = null) {
    const groupsState = signal<readonly MenuGroup[]>(groups).asReadonly();
    pendingCountState = signal<number | null>(pendingCount);
    TestBed.configureTestingModule({
      imports: [MenuComponent],
      providers: [
        provideHttpClient(),
        provideRouter([{ path: 'users', component: EmptyRouteComponent }]),
        ...provideTranslocoTesting(),
        { provide: MenuService, useValue: { groups: groupsState } },
        {
          provide: PendingUsersService,
          useValue: { count: pendingCountState.asReadonly() },
        },
      ],
    });
  }

  it('renders the maintenance group, links, icons and translated labels', async () => {
    setup([
      {
        id: 'maintenance',
        labelKey: 'menu.maintenance',
        items: [
          {
            code: 'users',
            route: '/users',
            icon: 'group',
            labelKey: 'menu.users',
            group: 'maintenance',
          },
          {
            code: 'mail-filters',
            route: '/mail-filters',
            icon: 'filter_alt',
            labelKey: 'menu.mailFilters',
            group: 'maintenance',
          },
        ],
      },
    ]);

    const fixture = TestBed.createComponent(MenuComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('nav')?.getAttribute('aria-label')).toBe('Main menu');
    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Maintenance');
    const links = element.querySelectorAll('a');
    expect(links).toHaveLength(2);
    expect(links[0]?.getAttribute('href')).toBe('/users');
    expect(links[0]?.textContent).toContain('Users');
    expect(links[1]?.getAttribute('href')).toBe('/mail-filters');
    expect(links[1]?.textContent).toContain('Mail filters');
    expect(element.querySelectorAll('mat-icon')).toHaveLength(2);
  });

  it('notifies when a menu item is selected', async () => {
    setup([
      {
        id: 'maintenance',
        labelKey: 'menu.maintenance',
        items: [
          {
            code: 'users',
            route: '/users',
            icon: 'group',
            labelKey: 'menu.users',
            group: 'maintenance',
          },
        ],
      },
    ]);

    const fixture = TestBed.createComponent(MenuComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    const itemSelected = vi.fn();
    fixture.componentInstance.itemSelected.subscribe(itemSelected);

    (fixture.nativeElement as HTMLElement).querySelector('a')?.click();
    await fixture.whenStable();
    expect(itemSelected).toHaveBeenCalledTimes(1);
  });

  it('renders nothing when there are no groups', async () => {
    setup([]);

    const fixture = TestBed.createComponent(MenuComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('nav')).toBeNull();
  });

  it('shows an accessible pending badge only on the users item when the count is positive', async () => {
    setup(
      [
        {
          id: 'maintenance',
          labelKey: 'menu.maintenance',
          items: [
            {
              code: 'users',
              route: '/users',
              icon: 'group',
              labelKey: 'menu.users',
              group: 'maintenance',
            },
            {
              code: 'mail-filters',
              route: '/mail-filters',
              icon: 'filter_alt',
              labelKey: 'menu.mailFilters',
              group: 'maintenance',
            },
          ],
        },
      ],
      3,
    );

    const fixture = TestBed.createComponent(MenuComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    const badge = element.querySelector('a[href="/users"] .app-menu__badge');
    expect(badge?.getAttribute('aria-label')).toBe('3 users pending approval');
    const number = badge?.querySelector('[aria-hidden="true"]');
    expect(number?.textContent?.trim()).toBe('3');
    expect(element.querySelector('a[href="/mail-filters"] .app-menu__badge')).toBeNull();

    pendingCountState.set(7);
    fixture.detectChanges();
    expect(element.querySelector('a[href="/users"] .app-menu__badge')?.getAttribute('aria-label')).toBe(
      '7 users pending approval',
    );
  });

  it.each([null, 0])('hides the pending badge when the count is %s', async (count) => {
    setup(
      [
        {
          id: 'maintenance',
          labelKey: 'menu.maintenance',
          items: [
            {
              code: 'users',
              route: '/users',
              icon: 'group',
              labelKey: 'menu.users',
              group: 'maintenance',
            },
          ],
        },
      ],
      count,
    );

    const fixture = TestBed.createComponent(MenuComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('.app-menu__badge')).toBeNull();
    expect(element.querySelector('a[href="/users"]')?.textContent).toContain('Users');
  });
});
