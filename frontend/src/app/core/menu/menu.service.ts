import { computed, inject, Injectable } from '@angular/core';

import { AccessService } from '../access.service';
import {
  MENU_CONFIG_TOKEN,
  MENU_GROUPS,
  type MenuConfigEntry,
  type MenuGroupId,
} from './menu-config';

export interface MenuItem {
  readonly code: string;
  readonly route: string;
  readonly icon: string;
  readonly labelKey: string;
  readonly group: MenuGroupId;
}

export interface MenuGroup {
  readonly id: MenuGroupId;
  readonly labelKey: string;
  readonly items: readonly MenuItem[];
}

@Injectable({ providedIn: 'root' })
export class MenuService {
  private readonly access = inject(AccessService);
  private readonly config = inject(MENU_CONFIG_TOKEN);

  readonly items = computed<readonly MenuItem[]>(() => {
    const items: MenuItem[] = [];
    for (const [code, entry] of Object.entries(this.config)) {
      if (!this.isVisible(code, entry)) {
        continue;
      }
      const route = entry.route?.trim();
      if (route === undefined || route.length === 0) {
        continue;
      }
      items.push({
        code,
        route,
        icon: entry.icon,
        labelKey: entry.labelKey,
        group: entry.group,
      });
    }
    return items;
  });

  readonly groups = computed<readonly MenuGroup[]>(() => {
    const items = this.items();
    return MENU_GROUPS.map((group) => ({
      id: group.id,
      labelKey: group.labelKey,
      items: items.filter((item) => item.group === group.id),
    })).filter((group) => group.items.length > 0);
  });

  private isVisible(code: string, entry: MenuConfigEntry): boolean {
    return this.access.canRead(code) && typeof entry.route === 'string';
  }
}
