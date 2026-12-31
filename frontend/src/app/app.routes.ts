import { Routes } from '@angular/router';

import { authGuard } from './core/auth-session/auth.guard';
import { moduleAccessGuard } from './core/module-access.guard';

function loadModulesList() {
  return import('./features/modules/modules-list-page.component').then(
    (module) => module.ModulesListPageComponent,
  );
}

function loadModuleDetail() {
  return import('./features/modules/module-detail-page.component').then(
    (module) => module.ModuleDetailPageComponent,
  );
}

function loadGroupsPage() {
  return import('./features/groups/groups-page.component').then(
    (module) => module.GroupsPageComponent,
  );
}

function loadUsersPage() {
  return import('./features/users/users-page.component').then(
    (module) => module.UsersPageComponent,
  );
}

function loadUserDetailPage() {
  return import('./features/users/user-detail-page.component').then(
    (module) => module.UserDetailPageComponent,
  );
}

function loadLogsPage() {
  return import('./features/logs/logs-page.component').then(
    (module) => module.LogsPageComponent,
  );
}

function loadMailAccountsPage() {
  return import('./features/mailbox/mail-accounts-page.component').then(
    (module) => module.MailAccountsPageComponent,
  );
}

function loadMailMessagesPage() {
  return import('./features/mailbox/mail-messages-page.component').then(
    (module) => module.MailMessagesPageComponent,
  );
}

function loadMailFiltersPage() {
  return import('./features/mail-filters/mail-filters-page.component').then(
    (module) => module.MailFiltersPageComponent,
  );
}

function loadFilterExecutionsPage() {
  return import('./features/mail-filters/filter-executions-page.component').then(
    (module) => module.FilterExecutionsPageComponent,
  );
}

function loadInvoicesPage() {
  return import('./features/invoices/invoices-page.component').then(
    (module) => module.InvoicesPageComponent,
  );
}

function loadInvoiceDetailPage() {
  return import('./features/invoices/invoice-detail-page.component').then(
    (module) => module.InvoiceDetailPageComponent,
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
        path: 'mantenimiento',
        children: [
          {
            path: 'modulos',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('modules')],
            loadComponent: loadModulesList,
          },
          {
            path: 'modulos/:code',
            canActivate: [moduleAccessGuard('modules')],
            loadComponent: loadModuleDetail,
          },
          {
            path: 'grupos',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('groups')],
            loadComponent: loadGroupsPage,
          },
          {
            path: 'usuarios',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('users')],
            loadComponent: loadUsersPage,
          },
          {
            path: 'usuarios/:id',
            canActivate: [moduleAccessGuard('users')],
            loadComponent: loadUserDetailPage,
          },
          {
            path: 'registros',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('access-logs')],
            loadComponent: loadLogsPage,
          },
          {
            path: 'correo',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('mailbox')],
            loadComponent: loadMailAccountsPage,
          },
          {
            path: 'correo/mensajes',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('mailbox')],
            loadComponent: loadMailMessagesPage,
          },
          {
            path: 'filtros',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('mail-filters')],
            loadComponent: loadMailFiltersPage,
          },
          {
            path: 'filtros/:id/ejecuciones',
            canActivate: [moduleAccessGuard('mail-filters')],
            loadComponent: loadFilterExecutionsPage,
          },
          {
            path: 'facturas',
            pathMatch: 'full',
            canActivate: [moduleAccessGuard('invoices')],
            loadComponent: loadInvoicesPage,
          },
          {
            path: 'facturas/:id',
            canActivate: [moduleAccessGuard('invoices')],
            loadComponent: loadInvoiceDetailPage,
          },
        ],
      },
    ],
  },
  {
    path: '**',
    redirectTo: '/not-found',
  },
];
