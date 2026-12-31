import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ApiConfiguration } from '../api/generated/api-configuration';
import type { MeModuleResponse } from '../api/generated/models';
import { AccessService } from '../access.service';
import {
  MENU_CONFIG,
  MENU_CONFIG_TOKEN,
  type MenuConfig,
} from './menu-config';
import { MenuService } from './menu.service';

describe('MenuService', () => {
  let httpMock: HttpTestingController;

  function setup(config?: MenuConfig): void {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ApiConfiguration, useValue: { rootUrl: '' } },
        ...(config ? [{ provide: MENU_CONFIG_TOKEN, useValue: config }] : []),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  }

  function loadModules(modules: readonly MeModuleResponse[]): void {
    TestBed.inject(AccessService)
      .ensureLoaded()
      .subscribe();
    httpMock.expectOne('/api/v1/me/modules').flush(modules);
  }

  afterEach(() => {
    httpMock?.verify();
  });

  it('configures the known modules with route, icon and maintenance group', () => {
    expect(Object.keys(MENU_CONFIG)).toEqual([
      'users',
      'groups',
      'modules',
      'access-logs',
      'mailbox',
      'mail-filters',
      'invoices',
    ]);
    expect(MENU_CONFIG['users']).toMatchObject({
      route: '/mantenimiento/usuarios',
      icon: 'group',
      labelKey: 'menu.users',
      group: 'maintenance',
    });
    expect(MENU_CONFIG['groups']).toMatchObject({
      route: '/mantenimiento/grupos',
      group: 'maintenance',
    });
    expect(MENU_CONFIG['modules']).toMatchObject({
      route: '/mantenimiento/modulos',
      group: 'maintenance',
    });
    expect(MENU_CONFIG['access-logs']).toMatchObject({
      route: '/mantenimiento/registros',
      labelKey: 'menu.accessLogs',
      group: 'maintenance',
    });
    expect(MENU_CONFIG['mailbox']).toMatchObject({
      route: '/mantenimiento/correo',
      labelKey: 'menu.mailbox',
      group: 'maintenance',
    });
    expect(MENU_CONFIG['mail-filters']).toMatchObject({
      route: '/mantenimiento/filtros',
      icon: 'filter_alt',
      labelKey: 'menu.mailFilters',
      group: 'maintenance',
    });
    expect(MENU_CONFIG['invoices']).toMatchObject({
      route: '/mantenimiento/facturas',
      icon: 'receipt_long',
      labelKey: 'menu.invoices',
      group: 'maintenance',
    });
  });

  it('builds the maintenance group only with active modules readable by the user', () => {
    setup();
    loadModules([
      { code: 'users', active: true, role: 'ADMIN' },
      { code: 'groups', active: true, role: 'READER' },
      { code: 'modules', active: true, role: 'NO_ACCESS' },
      { code: 'access-logs', active: false, role: 'ADMIN' },
      { code: 'mail-filters', active: true, role: 'ADMIN' },
      { code: 'not-configured', active: true, role: 'ADMIN' },
    ]);

    const menu = TestBed.inject(MenuService);
    expect(menu.items().map((item) => item.code)).toEqual(['users', 'groups', 'mail-filters']);
    expect(menu.groups()).toHaveLength(1);
    expect(menu.groups()[0]).toMatchObject({
      id: 'maintenance',
      labelKey: 'menu.maintenance',
    });
    expect(menu.groups()[0]?.items.map((item) => item.route)).toEqual([
      '/mantenimiento/usuarios',
      '/mantenimiento/grupos',
      '/mantenimiento/filtros',
    ]);
  });

  it('hides the maintenance group when the user has no visible module', () => {
    setup();
    loadModules([
      { code: 'users', active: true, role: 'NO_ACCESS' },
      { code: 'mailbox', active: false, role: 'ADMIN' },
    ]);

    const menu = TestBed.inject(MenuService);
    expect(menu.items()).toEqual([]);
    expect(menu.groups()).toEqual([]);
  });

  it('updates the menu when the access roles are reloaded', () => {
    setup();
    loadModules([{ code: 'users', active: true, role: 'ADMIN' }]);
    const menu = TestBed.inject(MenuService);
    expect(menu.items().map((item) => item.code)).toEqual(['users']);

    TestBed.inject(AccessService)
      .reload()
      .subscribe();
    httpMock
      .expectOne('/api/v1/me/modules')
      .flush([
        { code: 'users', active: true, role: 'NO_ACCESS' },
        { code: 'groups', active: true, role: 'READER' },
      ]);

    expect(menu.items().map((item) => item.code)).toEqual(['groups']);
  });

  it('excludes configured modules without a route and keeps only readable ones', () => {
    const config: MenuConfig = {
      users: {
        route: '/mantenimiento/usuarios',
        icon: 'group',
        labelKey: 'menu.users',
        group: 'maintenance',
      },
      groups: { icon: 'folder', labelKey: 'menu.groups', group: 'maintenance' },
      modules: { route: '   ', icon: 'extension', labelKey: 'menu.modules', group: 'maintenance' },
      mailbox: {
        route: ' /mantenimiento/correo ',
        icon: 'mail',
        labelKey: 'menu.mailbox',
        group: 'maintenance',
      },
    };
    setup(config);
    loadModules([
      { code: 'users', active: true, role: 'READER' },
      { code: 'groups', active: true, role: 'ADMIN' },
      { code: 'modules', active: true, role: 'ADMIN' },
      { code: 'mailbox', active: true, role: 'READER' },
    ]);

    const menu = TestBed.inject(MenuService);
    expect(menu.items()).toEqual([
      {
        code: 'users',
        route: '/mantenimiento/usuarios',
        icon: 'group',
        labelKey: 'menu.users',
        group: 'maintenance',
      },
      {
        code: 'mailbox',
        route: '/mantenimiento/correo',
        icon: 'mail',
        labelKey: 'menu.mailbox',
        group: 'maintenance',
      },
    ]);
  });
});
