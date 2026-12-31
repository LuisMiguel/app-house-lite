import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page, type Route } from '@playwright/test';

import { ACTIVE_MODULES, MODULE_CATALOG, TEST_USER } from './fixtures';

const ADMIN_MODULES = ACTIVE_MODULES.map((module) => ({ ...module, role: 'ADMIN' }));

const GROUP_TREE = [
  {
    id: 1,
    name: 'Dirección',
    description: 'Grupo raíz visible',
    parentId: null,
    createdAt: '2026-01-15T10:00:00Z',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Operaciones',
        description: 'Operaciones internas',
        parentId: 1,
        createdAt: '2026-02-01T09:30:00Z',
        version: 1,
        children: [],
      },
    ],
  },
];

const USER_SUMMARY = {
  id: 1,
  email: TEST_USER.email,
  firstName: TEST_USER.firstName,
  lastName: TEST_USER.lastName,
  groupId: 1,
  status: 'APPROVED',
  version: 2,
  lastAccessAt: '2026-04-01T09:00:00Z',
  createdAt: '2026-01-05T10:00:00Z',
  approvedAt: '2026-01-06T10:00:00Z',
};

const USER_DETAIL = {
  ...USER_SUMMARY,
  modules: [
    { code: 'users', name: 'Usuarios', role: 'ADMIN' },
    { code: 'groups', name: 'Grupos', role: 'ADMIN' },
    { code: 'modules', name: 'Módulos', role: 'ADMIN' },
    { code: 'access-logs', name: 'Registro de accesos', role: 'ADMIN' },
    { code: 'mailbox', name: 'Correos', role: 'ADMIN' },
    { code: 'mail-filters', name: 'Filtros de correo', role: 'ADMIN' },
  ],
};

const MAIL_ACCOUNT = {
  id: 1,
  name: 'Soporte',
  email: 'soporte@example.com',
  groupId: 1,
  status: 'CONNECTED',
  connectedAt: '2026-05-01T10:00:00Z',
  lastErrorAt: null,
  lastErrorMessage: null,
  createdAt: '2026-04-01T10:00:00Z',
  version: 2,
};

const MAIL_FILTER = {
  id: 7,
  name: 'Facturas',
  description: 'Facturas recibidas',
  accountId: 1,
  groupId: 1,
  criteria: { subject: { mode: 'CONTAINS', value: 'factura' } },
  processorCode: 'NOOP',
  hasProcessorPassword: false,
  periodicityMinutes: 60,
  active: true,
  createdAt: '2026-01-01T09:00:00Z',
  version: 3,
};

const FILTER_SUMMARY = {
  lastRunAt: '2026-12-20T10:00:00Z',
  running: false,
  pending: 0,
  processed: 1,
  error: 0,
  failed: 0,
};

function pagePayload<T>(content: readonly T[]): Record<string, unknown> {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: content.length === 0 ? 0 : 1,
  };
}

function errorPayload(status: number, path: string): Record<string, unknown> {
  return {
    timestamp: '2026-12-28T10:00:00Z',
    status,
    code: status === 401 ? 'UNAUTHENTICATED' : 'RESOURCE_NOT_FOUND',
    message: status === 401 ? 'UNAUTHENTICATED' : 'RESOURCE_NOT_FOUND',
    path,
  };
}

async function mockApi(page: Page, authenticated: boolean): Promise<void> {
  await page.route(/^https?:\/\/(?!localhost:4200)/, (route) => route.abort());

  await page.route('**/api/v1/**', async (route: Route) => {
    const request = route.request();
    const method = request.method();
    const url = new URL(request.url());
    const path = url.pathname;

    if (path === '/api/v1/auth/me') {
      if (authenticated) {
        await route.fulfill({ status: 200, json: TEST_USER });
      } else {
        await route.fulfill({ status: 401, json: errorPayload(401, path) });
      }
      return;
    }

    if (!authenticated) {
      await route.fulfill({ status: 401, json: errorPayload(401, path) });
      return;
    }

    if (method === 'GET' && path === '/api/v1/me/modules') {
      await route.fulfill({ status: 200, json: ADMIN_MODULES });
      return;
    }
    if (path === '/api/v1/ping') {
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    if (method === 'GET' && path === '/api/v1/users/pending-count') {
      await route.fulfill({ status: 200, json: { count: 0 } });
      return;
    }
    if (method === 'GET' && path === '/api/v1/users') {
      await route.fulfill({ status: 200, json: pagePayload([USER_SUMMARY]) });
      return;
    }
    if (method === 'GET' && path === '/api/v1/users/1') {
      await route.fulfill({ status: 200, json: USER_DETAIL });
      return;
    }
    if (method === 'GET' && path === '/api/v1/groups/tree') {
      await route.fulfill({ status: 200, json: GROUP_TREE });
      return;
    }
    if (method === 'GET' && /^\/api\/v1\/groups\/\d+\/users$/.test(path)) {
      await route.fulfill({ status: 200, json: pagePayload([]) });
      return;
    }
    if (method === 'GET' && /^\/api\/v1\/groups\/\d+$/.test(path)) {
      await route.fulfill({ status: 200, json: { id: 1, name: 'Dirección', version: 1 } });
      return;
    }
    if (method === 'GET' && path === '/api/v1/modules') {
      await route.fulfill({ status: 200, json: MODULE_CATALOG });
      return;
    }
    if (method === 'GET' && path === '/api/v1/modules/users') {
      await route.fulfill({ status: 200, json: MODULE_CATALOG[0] });
      return;
    }
    if (method === 'GET' && path === '/api/v1/access-logs') {
      await route.fulfill({
        status: 200,
        json: pagePayload([
          {
            id: 1,
            occurredAt: '2026-02-10T14:45:30Z',
            email: TEST_USER.email,
            type: 'LOGIN_OK',
            ip: '203.0.113.10',
            userAgent: 'Mozilla/5.0',
          },
        ]),
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/audit-logs') {
      await route.fulfill({
        status: 200,
        json: pagePayload([
          {
            id: 40,
            occurredAt: '2026-02-11T10:00:00Z',
            actorId: 1,
            action: 'USER_UPDATED',
            entityType: 'USER',
            entityId: 1,
            previousValue: null,
            newValue: null,
          },
        ]),
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mailbox/accounts') {
      await route.fulfill({ status: 200, json: pagePayload([MAIL_ACCOUNT]) });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mailbox/accounts/1') {
      await route.fulfill({ status: 200, json: MAIL_ACCOUNT });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mailbox/accounts/1/messages') {
      await route.fulfill({
        status: 200,
        json: pagePayload([
          {
            id: 101,
            accountId: 1,
            threadId: 'thread-101',
            sender: 'alice@example.com',
            recipients: ['soporte@example.com'],
            subject: 'Factura 42',
            receivedAt: '2026-02-10T11:00:00Z',
            readAt: null,
            hasAttachments: false,
            snippet: 'Resumen del mensaje',
          },
        ]),
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mailbox/accounts/1/sync-state') {
      await route.fulfill({
        status: 200,
        json: {
          accountId: 1,
          inProgress: false,
          lastSyncAt: '2026-02-10T08:00:00Z',
          result: 'SUCCESS',
          newMessagesCount: 3,
          watermark: 'w-1',
        },
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/accounts') {
      await route.fulfill({
        status: 200,
        json: [{ id: 1, name: 'Soporte', groupId: 1, groupName: 'Dirección' }],
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/settings') {
      await route.fulfill({
        status: 200,
        json: { minPeriodicityMinutes: 5, regexMaxLength: 20 },
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/processors') {
      await route.fulfill({
        status: 200,
        json: [{ code: 'NOOP' }, { code: 'INVOICE_LIGHT' }],
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters') {
      await route.fulfill({ status: 200, json: pagePayload([MAIL_FILTER]) });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/7') {
      await route.fulfill({ status: 200, json: MAIL_FILTER });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/7/summary') {
      await route.fulfill({ status: 200, json: FILTER_SUMMARY });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/7/matches') {
      await route.fulfill({
        status: 200,
        json: pagePayload([
          {
            id: 101,
            accountId: 1,
            sender: 'billing@example.com',
            subject: 'Factura 101',
            receivedAt: '2026-12-27T08:00:00Z',
            hasAttachments: false,
            snippet: 'Resumen',
          },
        ]),
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/7/executions') {
      await route.fulfill({
        status: 200,
        json: pagePayload([
          {
            messageId: 101,
            filterId: 7,
            status: 'PROCESSED',
            attempts: 1,
            subject: 'Factura 101',
            sender: 'billing@example.com',
            lastError: null,
            receivedAt: '2026-12-27T08:00:00Z',
            processedAt: '2026-12-27T08:01:00Z',
            lastAttemptAt: '2026-12-27T08:01:00Z',
            nextAttemptAt: null,
          },
        ]),
      });
      return;
    }
    if (method === 'GET' && path === '/api/v1/mail-filters/7/runs') {
      await route.fulfill({
        status: 200,
        json: pagePayload([
          {
            id: 50,
            filterId: 7,
            trigger: 'MANUAL',
            result: 'SUCCESS',
            processedCount: 1,
            errorCount: 0,
            actorId: 1,
            startedAt: '2026-12-27T09:00:00Z',
            finishedAt: '2026-12-27T09:01:00Z',
          },
        ]),
      });
      return;
    }

    await route.fulfill({ status: 404, json: errorPayload(404, path) });
  });
}

async function expectNoSeriousAxeViolations(page: Page): Promise<void> {
  const results = await new AxeBuilder({ page }).analyze();
  const blocking = results.violations.filter(
    (violation) => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(
    blocking.map(
      (violation) =>
        `${violation.id} [${violation.impact}]: ${violation.nodes
          .map((node) => node.target.join(' '))
          .join(' | ')}`,
    ),
  ).toEqual([]);
}

interface Screen {
  name: string;
  path: string;
  heading: string;
  authenticated: boolean;
  readyText: string;
}

const SCREENS: readonly Screen[] = [
  {
    name: 'login',
    path: '/login',
    heading: 'Inicia sesión',
    authenticated: false,
    readyText: 'Entrar con Google',
  },
  {
    name: 'home',
    path: '/',
    heading: 'Inicio',
    authenticated: true,
    readyText: 'Hola, Ana Pérez',
  },
  {
    name: 'forbidden',
    path: '/forbidden',
    heading: 'Acceso denegado',
    authenticated: false,
    readyText: '403',
  },
  {
    name: 'not-found',
    path: '/not-found',
    heading: 'Página no encontrada',
    authenticated: false,
    readyText: '404',
  },
  {
    name: 'modules list',
    path: '/mantenimiento/modulos',
    heading: 'Módulos',
    authenticated: true,
    readyText: 'users',
  },
  {
    name: 'module detail',
    path: '/mantenimiento/modulos/users',
    heading: 'Detalle del módulo',
    authenticated: true,
    readyText: 'Descripción',
  },
  {
    name: 'groups',
    path: '/mantenimiento/grupos',
    heading: 'Grupos',
    authenticated: true,
    readyText: 'Dirección',
  },
  {
    name: 'users list',
    path: '/mantenimiento/usuarios',
    heading: 'Usuarios',
    authenticated: true,
    readyText: 'ana.perez@example.com',
  },
  {
    name: 'user detail',
    path: '/mantenimiento/usuarios/1',
    heading: 'Detalle del usuario',
    authenticated: true,
    readyText: 'ana.perez@example.com',
  },
  {
    name: 'access logs',
    path: '/mantenimiento/registros',
    heading: 'Registros',
    authenticated: true,
    readyText: 'ana.perez@example.com',
  },
  {
    name: 'mail accounts',
    path: '/mantenimiento/correo',
    heading: 'Cuentas de correo',
    authenticated: true,
    readyText: 'Soporte',
  },
  {
    name: 'mail messages',
    path: '/mantenimiento/correo/mensajes?account=1',
    heading: 'Correos sincronizados',
    authenticated: true,
    readyText: 'Factura 42',
  },
  {
    name: 'mail filters',
    path: '/mantenimiento/filtros',
    heading: 'Filtros de correo',
    authenticated: true,
    readyText: 'Facturas',
  },
  {
    name: 'filter executions',
    path: '/mantenimiento/filtros/7/ejecuciones',
    heading: 'Ejecuciones del filtro',
    authenticated: true,
    readyText: 'Factura 101',
  },
];

for (const screen of SCREENS) {
  test(`${screen.name} has no serious or critical axe violations`, async ({ page }) => {
    await mockApi(page, screen.authenticated);
    await page.goto(screen.path);
    await expect(
      page.getByRole('heading', { name: screen.heading, exact: true }),
    ).toBeVisible();
    await expect(page.getByText(screen.readyText).first()).toBeVisible();
    await expectNoSeriousAxeViolations(page);
  });
}
