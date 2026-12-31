import { InjectionToken } from '@angular/core';

export type MenuGroupId = 'maintenance';

export interface MenuConfigEntry {
  readonly route?: string;
  readonly icon: string;
  readonly labelKey: string;
  readonly group: MenuGroupId;
}

export type MenuConfig = Readonly<Record<string, MenuConfigEntry>>;

export interface MenuGroupDefinition {
  readonly id: MenuGroupId;
  readonly labelKey: string;
}

export const MENU_GROUPS: readonly MenuGroupDefinition[] = [
  { id: 'maintenance', labelKey: 'menu.maintenance' },
];

export const MENU_CONFIG: MenuConfig = {
  users: {
    route: '/mantenimiento/usuarios',
    icon: 'group',
    labelKey: 'menu.users',
    group: 'maintenance',
  },
  groups: {
    route: '/mantenimiento/grupos',
    icon: 'folder',
    labelKey: 'menu.groups',
    group: 'maintenance',
  },
  modules: {
    route: '/mantenimiento/modulos',
    icon: 'extension',
    labelKey: 'menu.modules',
    group: 'maintenance',
  },
  'access-logs': {
    route: '/mantenimiento/registros',
    icon: 'history',
    labelKey: 'menu.accessLogs',
    group: 'maintenance',
  },
  mailbox: {
    route: '/mantenimiento/correo',
    icon: 'mail',
    labelKey: 'menu.mailbox',
    group: 'maintenance',
  },
  'mail-filters': {
    route: '/mantenimiento/filtros',
    icon: 'filter_alt',
    labelKey: 'menu.mailFilters',
    group: 'maintenance',
  },
  invoices: {
    route: '/mantenimiento/facturas',
    icon: 'receipt_long',
    labelKey: 'menu.invoices',
    group: 'maintenance',
  },
};

export const MENU_CONFIG_TOKEN = new InjectionToken<MenuConfig>('MENU_CONFIG', {
  providedIn: 'root',
  factory: () => MENU_CONFIG,
});
