import { Routes } from '@angular/router';

import { authGuard } from './core/auth-session/auth.guard';

function loadPlaceholder() {
  return import('./features/placeholders/module-placeholder.component').then(
    (module) => module.ModulePlaceholderComponent,
  );
}

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./features/login/login.component').then((module) => module.LoginComponent),
  },
  {
    path: 'forbidden',
    loadComponent: () =>
      import('./features/errors/forbidden.component').then((module) => module.ForbiddenComponent),
  },
  {
    path: 'not-found',
    loadComponent: () =>
      import('./features/errors/not-found.component').then((module) => module.NotFoundComponent),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./core/layout/main-layout.component').then((module) => module.MainLayoutComponent),
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./features/home/home.component').then((module) => module.HomeComponent),
      },
      {
        path: 'users',
        loadComponent: loadPlaceholder,
        data: { titleKey: 'menu.users' },
      },
      {
        path: 'groups',
        loadComponent: loadPlaceholder,
        data: { titleKey: 'menu.groups' },
      },
      {
        path: 'modules',
        loadComponent: loadPlaceholder,
        data: { titleKey: 'menu.modules' },
      },
      {
        path: 'access-logs',
        loadComponent: loadPlaceholder,
        data: { titleKey: 'menu.accessLogs' },
      },
      {
        path: 'mailbox',
        loadComponent: loadPlaceholder,
        data: { titleKey: 'menu.mailbox' },
        children: [],
      },
      {
        path: 'mail-filters',
        loadComponent: loadPlaceholder,
        data: { titleKey: 'menu.mailFilters' },
        children: [],
      },
    ],
  },
  {
    path: '**',
    redirectTo: '/not-found',
  },
];
