import AxeBuilder from '@axe-core/playwright';
import {
  expect,
  test,
  type BrowserContext,
  type Locator,
  type Page,
  type Route,
  type TestInfo,
} from '@playwright/test';

import {
  TEST_USER,
  expectNoHorizontalOverflow,
  expectNoSessionInWebStorage,
} from './fixtures';

const CSRF_TOKEN = 'e2e-mailbox-xsrf-token';

type MockRole = 'ADMIN' | 'READER' | 'NO_ACCESS';
type MailStatus = 'PENDING_AUTH' | 'CONNECTED' | 'ERROR' | 'DISABLED';
type GoogleResult = 'CONNECTED' | 'DENIED' | 'ERROR';

interface GroupTreeNode {
  id: number;
  name: string;
  description: string;
  parentId?: number | null;
  createdAt: string;
  version: number;
  children: GroupTreeNode[];
}

interface MockMailAccount {
  id: number;
  name: string;
  email: string | null;
  description: string | null;
  groupId: number | null;
  status: MailStatus;
  connectedAt: string | null;
  lastErrorAt: string | null;
  lastErrorMessage: string | null;
  createdAt: string;
  version: number;
  hasData?: boolean;
}

interface RecordedRequest {
  method: string;
  path: string;
  url: string;
  headers: Record<string, string>;
  body: Record<string, unknown> | null;
}

interface ForcedError {
  method: string;
  pathPattern: RegExp;
  status: number;
  code: string;
  fieldErrors?: readonly { field: string; code: string }[];
}

interface ApiState {
  accounts: MockMailAccount[];
  tree: GroupTreeNode[];
  role: MockRole;
  requests: RecordedRequest[];
  forcedError: ForcedError | null;
  googleResult: GoogleResult;
  googleErrorReason: string;
  lastAuthorizeAccountId: number | null;
}

function initialTree(): GroupTreeNode[] {
  return [
    {
      id: 1,
      name: 'Dirección',
      description: 'Grupo raíz visible',
      createdAt: '2026-01-01T09:00:00Z',
      version: 1,
      children: [
        {
          id: 2,
          name: 'Operaciones',
          description: 'Subgrupo de operaciones',
          parentId: 1,
          createdAt: '2026-01-02T09:00:00Z',
          version: 1,
          children: [],
        },
      ],
    },
  ];
}

function makeAccount(
  id: number,
  name: string,
  status: MailStatus,
  overrides: Partial<MockMailAccount> = {},
): MockMailAccount {
  return {
    id,
    name,
    email: null,
    description: null,
    groupId: 1,
    status,
    connectedAt: null,
    lastErrorAt: null,
    lastErrorMessage: null,
    createdAt: '2026-04-01T10:00:00Z',
    version: 1,
    ...overrides,
  };
}

function initialAccounts(): MockMailAccount[] {
  return [
    makeAccount(1, 'Soporte', 'CONNECTED', {
      email: 'soporte@example.com',
      description: 'Cuenta de soporte',
      groupId: 2,
      connectedAt: '2026-05-01T10:00:00Z',
      version: 2,
    }),
    makeAccount(2, 'Pendiente', 'PENDING_AUTH', { email: 'pendiente@example.com', groupId: 2 }),
    makeAccount(3, 'Borrable', 'CONNECTED', {
      email: 'borrable@example.com',
      description: 'Cuenta temporal',
      connectedAt: '2026-05-02T10:00:00Z',
    }),
    makeAccount(4, 'Error OAuth', 'ERROR', {
      email: 'error@example.com',
      lastErrorMessage: 'MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR',
      lastErrorAt: '2026-06-01T10:00:00Z',
      version: 4,
    }),
    makeAccount(5, 'Con datos', 'CONNECTED', {
      email: 'condatos@example.com',
      description: 'Cuenta con correos',
      groupId: 2,
      connectedAt: '2026-05-03T10:00:00Z',
      version: 2,
      hasData: true,
    }),
    makeAccount(6, 'Deshabilitada con datos', 'DISABLED', {
      email: 'deshabilitada@example.com',
      version: 2,
      hasData: true,
    }),
  ];
}

function ownModules(role: MockRole): Record<string, unknown>[] {
  if (role === 'NO_ACCESS') {
    return [];
  }
  return [
    {
      id: 5,
      code: 'mailbox',
      name: 'Correos',
      description: 'Cuentas de correo',
      active: true,
      role,
    },
  ];
}

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null ? (value as Record<string, unknown>) : {};
}

function errorPayload(
  status: number,
  code: string,
  path: string,
  fieldErrors?: readonly { field: string; code: string }[],
): Record<string, unknown> {
  return {
    timestamp: '2026-12-27T10:00:00Z',
    status,
    code,
    message: code,
    path,
    ...(fieldErrors ? { fieldErrors } : {}),
  };
}

function accountResponse(account: MockMailAccount): Record<string, unknown> {
  return {
    id: account.id,
    name: account.name,
    email: account.email,
    description: account.description,
    groupId: account.groupId,
    status: account.status,
    connectedAt: account.connectedAt,
    lastErrorAt: account.lastErrorAt,
    lastErrorMessage: account.lastErrorMessage,
    createdAt: account.createdAt,
    version: account.version,
  };
}

async function setupApi(
  page: Page,
  context: BrowserContext,
  baseURL: string | undefined,
  role: MockRole,
  customize?: (state: ApiState) => void,
): Promise<ApiState> {
  const base = baseURL ?? 'http://localhost:4200';
  await context.addCookies([{ name: 'XSRF-TOKEN', value: CSRF_TOKEN, url: base }]);

  const state: ApiState = {
    accounts: initialAccounts(),
    tree: initialTree(),
    role,
    requests: [],
    forcedError: null,
    googleResult: 'CONNECTED',
    googleErrorReason: 'MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR',
    lastAuthorizeAccountId: null,
  };
  customize?.(state);

  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({ status: 200, json: TEST_USER }),
  );
  await page.route('**/api/v1/me/modules', (route) =>
    route.fulfill({ status: 200, json: ownModules(role) }),
  );
  await page.route('**/api/v1/ping', (route) => route.fulfill({ status: 204, body: '' }));
  await page.route('**/api/v1/users/pending-count', (route) =>
    route.fulfill({ status: 200, json: { count: 0 } }),
  );
  await page.route('**/api/v1/groups/tree', (route) =>
    route.fulfill({ status: 200, json: state.tree }),
  );

  await page.route('https://accounts.google.com/**', (route) => {
    const account =
      state.lastAuthorizeAccountId === null ? '' : String(state.lastAuthorizeAccountId);
    const location = `${base}/mantenimiento/correo?result=${state.googleResult}&account=${account}`;
    return route.fulfill({ status: 302, headers: { location } });
  });

  const handleAccountsRoute = async (route: Route): Promise<void> => {
    const request = route.request();
    const method = request.method();
    const url = new URL(request.url());
    const path = url.pathname;
    const body =
      method === 'GET' || method === 'DELETE' ? null : asRecord(request.postDataJSON());
    state.requests.push({
      method,
      path,
      url: `${path}${url.search}`,
      headers: request.headers(),
      body,
    });

    if (
      state.forcedError &&
      state.forcedError.method === method &&
      state.forcedError.pathPattern.test(path)
    ) {
      const forced = state.forcedError;
      state.forcedError = null;
      await route.fulfill({
        status: forced.status,
        json: errorPayload(forced.status, forced.code, path, forced.fieldErrors),
      });
      return;
    }

    if (path === '/api/v1/mailbox/accounts' && method === 'GET') {
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const start = pageNumber * size;
      const content = state.accounts
        .slice(start, start + size)
        .map((account) => accountResponse(account));
      await route.fulfill({
        status: 200,
        json: {
          content,
          page: pageNumber,
          size,
          totalElements: state.accounts.length,
          totalPages: Math.ceil(state.accounts.length / size),
        },
      });
      return;
    }

    if (path === '/api/v1/mailbox/accounts' && method === 'POST') {
      const rawName = body?.['name'];
      const rawEmail = body?.['email'];
      const rawDescription = body?.['description'];
      const fieldErrors: { field: string; code: string }[] = [];
      if (typeof rawName !== 'string' || rawName.trim().length === 0) {
        fieldErrors.push({ field: 'name', code: 'REQUIRED' });
      } else if (rawName.trim().length > 120) {
        fieldErrors.push({ field: 'name', code: 'SIZE' });
      }
      const email = typeof rawEmail === 'string' ? rawEmail.trim().toLowerCase() : '';
      if (email.length === 0) {
        fieldErrors.push({ field: 'email', code: 'REQUIRED' });
      } else if (email.length > 320) {
        fieldErrors.push({ field: 'email', code: 'SIZE' });
      } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        fieldErrors.push({ field: 'email', code: 'PATTERN' });
      }
      if (typeof rawDescription === 'string' && rawDescription.trim().length > 500) {
        fieldErrors.push({ field: 'description', code: 'SIZE' });
      }
      if (typeof body?.['groupId'] !== 'number') {
        fieldErrors.push({ field: 'groupId', code: 'REQUIRED' });
      }
      if (fieldErrors.length > 0) {
        await route.fulfill({
          status: 400,
          json: errorPayload(400, 'VALIDATION_ERROR', path, fieldErrors),
        });
        return;
      }
      if (state.accounts.some((account) => (account.email ?? '').toLowerCase() === email)) {
        await route.fulfill({
          status: 409,
          json: errorPayload(409, 'MAIL_ACCOUNT_EMAIL_DUPLICATED', path),
        });
        return;
      }
      const nextId =
        state.accounts.reduce((max, account) => Math.max(max, account.id), 0) + 1;
      const description =
        typeof rawDescription === 'string' && rawDescription.trim().length > 0
          ? rawDescription.trim()
          : null;
      const created = makeAccount(nextId, (rawName as string).trim(), 'PENDING_AUTH', {
        email,
        description,
        groupId: body?.['groupId'] as number,
        createdAt: '2026-12-27T10:00:00Z',
      });
      state.accounts.push(created);
      await route.fulfill({ status: 201, json: accountResponse(created) });
      return;
    }

    const authorizeMatch = /^\/api\/v1\/mailbox\/accounts\/(\d+)\/authorize$/.exec(path);
    if (authorizeMatch && method === 'POST') {
      const id = Number(authorizeMatch[1]);
      const account = state.accounts.find((candidate) => candidate.id === id);
      if (!account) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (account.status === 'DISABLED') {
        await route.fulfill({
          status: 409,
          json: errorPayload(409, 'MAIL_ACCOUNT_INVALID_STATE_TRANSITION', path),
        });
        return;
      }
      state.lastAuthorizeAccountId = account.id;
      account.version += 1;
      if (state.googleResult === 'CONNECTED') {
        account.status = 'CONNECTED';
        account.email = account.email ?? `cuenta${account.id}@example.com`;
        account.description = account.description ?? null;
        account.connectedAt = '2026-12-27T10:00:00Z';
        account.lastErrorAt = null;
        account.lastErrorMessage = null;
      } else if (state.googleResult === 'ERROR') {
        account.status = 'ERROR';
        account.lastErrorAt = '2026-12-27T10:00:00Z';
        account.lastErrorMessage = state.googleErrorReason;
      }
      await route.fulfill({
        status: 200,
        json: {
          authorizationUrl: `https://accounts.google.com/o/oauth2/v2/auth?client_id=e2e&account=${account.id}`,
        },
      });
      return;
    }

    const detailMatch = /^\/api\/v1\/mailbox\/accounts\/(\d+)$/.exec(path);
    if (detailMatch) {
      const id = Number(detailMatch[1]);
      const account = state.accounts.find((candidate) => candidate.id === id);
      if (!account) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (method === 'GET') {
        await route.fulfill({ status: 200, json: accountResponse(account) });
        return;
      }
      if (method === 'DELETE') {
        if (account.hasData) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'MAIL_ACCOUNT_HAS_DATA', path),
          });
          return;
        }
        state.accounts = state.accounts.filter((candidate) => candidate.id !== id);
        await route.fulfill({ status: 204, body: '' });
        return;
      }
      if (method === 'PUT') {
        if (body?.['version'] !== account.version) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'OPTIMISTIC_LOCK_CONFLICT', path),
          });
          return;
        }
        if (typeof body['name'] === 'string') {
          account.name = body['name'];
        }
        account.description =
          typeof body['description'] === 'string' && body['description'].trim().length > 0
            ? body['description'].trim()
            : null;
        if (typeof body['status'] === 'string') {
          account.status = body['status'] as MailStatus;
        }
        account.version += 1;
        await route.fulfill({ status: 200, json: accountResponse(account) });
        return;
      }
    }

    await route.fulfill({
      status: 404,
      json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
    });
  };

  await page.route(/\/api\/v1\/mailbox\/accounts(?:\/|\?|$)/, handleAccountsRoute);

  return state;
}

function isMobileProject(testInfo: TestInfo): boolean {
  return testInfo.project.name === 'mobile-chromium';
}

async function openMenuIfNeeded(page: Page, testInfo: TestInfo): Promise<void> {
  if (isMobileProject(testInfo)) {
    await page.getByRole('button', { name: 'Abrir menú' }).click();
    await expect(page.locator('mat-sidenav')).toHaveClass(/mat-drawer-opened/);
  }
}

async function openMailboxFromMenu(page: Page, testInfo: TestInfo): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await openMenuIfNeeded(page, testInfo);
  await page
    .getByRole('navigation', { name: 'Menú principal' })
    .locator('a[href="/mantenimiento/correo"]')
    .click();
  await expect(page).toHaveURL(/\/mantenimiento\/correo$/);
  await expect(page.getByRole('heading', { name: 'Cuentas de correo', exact: true })).toBeVisible();
}

function dialogByTitle(page: Page, title: string): Locator {
  return page
    .locator('mat-dialog-container')
    .filter({ has: page.getByRole('heading', { name: title, exact: true }) });
}

async function expectNoSeriousAxeViolations(page: Page): Promise<void> {
  const results = await new AxeBuilder({ page }).analyze();
  const seriousOrCritical = results.violations.filter(
    (violation) => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(
    seriousOrCritical.map((violation) => violation.id),
    JSON.stringify(seriousOrCritical, null, 2),
  ).toEqual([]);
}

async function markPage(page: Page): Promise<void> {
  await page.evaluate(() => {
    (window as Window & { __mailboxNoReload?: string }).__mailboxNoReload = 'yes';
  });
}

async function expectPageNotReloaded(page: Page): Promise<void> {
  const marker = await page.evaluate(
    () => (window as Window & { __mailboxNoReload?: string }).__mailboxNoReload ?? null,
  );
  expect(marker).toBe('yes');
}

function accountEntry(page: Page, name: string): Locator {
  return page
    .locator('table tr[mat-row], li.app-mail-accounts-page__card')
    .filter({ hasText: name })
    .first();
}

test('lists mail accounts from the menu with notice, actions, messages link and no credentials', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);

  await expect(page.locator('[role="note"]')).toContainText('caduca a los 7 días');
  await expect(page.getByRole('button', { name: 'Nueva cuenta', exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Conectar la cuenta Pendiente' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Reconectar la cuenta Soporte' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Editar la cuenta Soporte' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Eliminar la cuenta Soporte' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Eliminar la cuenta Deshabilitada con datos' }))
    .toBeVisible();
  await expect(
    page.locator('a[href="/mantenimiento/correo/mensajes?account=1"]'),
  ).toBeVisible();
  await expect(accountEntry(page, 'Soporte')).toContainText('Operaciones');
  await expect(accountEntry(page, 'Soporte')).toContainText('Conectada');
  await expect(accountEntry(page, 'Pendiente')).toContainText('Pendiente de conexión');
  await expect(accountEntry(page, 'Error OAuth')).toContainText(
    'Se produjo un error en la conexión con Google.',
  );
  await expect(accountEntry(page, 'Error OAuth')).toContainText('2026');
  await expect(accountEntry(page, 'Borrable')).toContainText('Dirección');
  await expect(page.locator('input[type="password"]')).toHaveCount(0);
  const bodyText = (await page.locator('body').textContent())?.toLowerCase() ?? '';
  expect(bodyText).not.toContain('contraseña');
  await expectNoSessionInWebStorage(page);
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('creates a mail account with validation, email and description, visible group selector and keyboard focus in the dialog', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);

  const createButton = page.getByRole('button', { name: 'Nueva cuenta', exact: true });
  await createButton.focus();
  await page.keyboard.press('Enter');
  const dialog = dialogByTitle(page, 'Nueva cuenta de correo');
  await expect(dialog).toBeVisible();
  await page.waitForTimeout(500);
  await expectNoSeriousAxeViolations(page);

  await page.keyboard.press('Tab');
  const nameInput = dialog.getByRole('textbox', { name: 'Nombre' });
  await expect(nameInput).toBeFocused();
  const focusVisible = await page.evaluate(() => {
    const active = document.activeElement;
    return active !== null && active.matches(':focus-visible');
  });
  expect(focusVisible).toBe(true);

  await dialog.getByRole('button', { name: 'Crear cuenta', exact: true }).click();
  await expect(dialog.getByText('Este campo es obligatorio.')).toHaveCount(3);

  const emailInput = dialog.getByRole('textbox', { name: 'Correo electrónico' });
  await emailInput.fill('correo-invalido');
  await expect(dialog.getByText('El formato del valor no es válido.')).toBeVisible();
  await expect(accountEntry(page, 'Nueva cuenta')).toHaveCount(0);

  await nameInput.fill('Nueva cuenta');
  await emailInput.fill('nueva@example.com');
  await dialog.getByRole('textbox', { name: 'Descripción' }).fill('Descripción de la cuenta');
  await dialog.getByRole('combobox', { name: 'Seleccionar grupo' }).click();
  await page.getByRole('option', { name: 'Operaciones', exact: true }).click();
  await dialog.getByRole('button', { name: 'Crear cuenta', exact: true }).click();

  await expect(dialog).toHaveCount(0);
  await expect(accountEntry(page, 'Nueva cuenta')).toContainText('Pendiente de conexión');
  await expect(accountEntry(page, 'Nueva cuenta')).toContainText('nueva@example.com');
  const createRequest = state.requests.find(
    (request) => request.method === 'POST' && request.path === '/api/v1/mailbox/accounts',
  );
  expect(createRequest?.body).toEqual({
    name: 'Nueva cuenta',
    email: 'nueva@example.com',
    description: 'Descripción de la cuenta',
    groupId: 2,
  });
  expect(createRequest?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);

  await createButton.focus();
  await page.keyboard.press('Enter');
  await expect(dialogByTitle(page, 'Nueva cuenta de correo')).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(dialogByTitle(page, 'Nueva cuenta de correo')).toHaveCount(0);
  await expect(createButton).toBeFocused();
});

test('shows server 400 field errors by field in the create dialog and keeps the values', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Nueva cuenta', exact: true }).click();
  const dialog = dialogByTitle(page, 'Nueva cuenta de correo');
  await expect(dialog).toBeVisible();
  await dialog.getByRole('textbox', { name: 'Nombre' }).fill('Cuenta servidor');
  await dialog.getByRole('textbox', { name: 'Correo electrónico' }).fill('servidor@example.com');
  await dialog.getByRole('textbox', { name: 'Descripción' }).fill('Descripción servidor');
  await dialog.getByRole('combobox', { name: 'Seleccionar grupo' }).click();
  await page.getByRole('option', { name: 'Operaciones', exact: true }).click();

  state.forcedError = {
    method: 'POST',
    pathPattern: /^\/api\/v1\/mailbox\/accounts$/,
    status: 400,
    code: 'VALIDATION_ERROR',
    fieldErrors: [
      { field: 'name', code: 'REQUIRED' },
      { field: 'email', code: 'PATTERN' },
      { field: 'description', code: 'SIZE' },
    ],
  };
  await dialog.getByRole('button', { name: 'Crear cuenta', exact: true }).click();

  await expect(dialog).toBeVisible();
  await expect(dialog.getByText('Este campo es obligatorio.')).toBeVisible();
  await expect(dialog.getByText('El formato del valor no es válido.')).toBeVisible();
  await expect(dialog.getByText('El valor está fuera de los límites permitidos.')).toBeVisible();
  await expect(dialog.getByRole('textbox', { name: 'Nombre' })).toHaveValue('Cuenta servidor');
  await expect(dialog.getByRole('textbox', { name: 'Correo electrónico' })).toHaveValue(
    'servidor@example.com',
  );
  await expect(dialog.getByRole('textbox', { name: 'Descripción' })).toHaveValue(
    'Descripción servidor',
  );
});

test('shows 409 duplicate email through the central notice and keeps the create dialog open', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Nueva cuenta', exact: true }).click();
  const dialog = dialogByTitle(page, 'Nueva cuenta de correo');
  await expect(dialog).toBeVisible();
  await dialog.getByRole('textbox', { name: 'Nombre' }).fill('Duplicada');
  await dialog.getByRole('textbox', { name: 'Correo electrónico' }).fill('SOPORTE@example.com');
  await dialog.getByRole('textbox', { name: 'Descripción' }).fill('Correo repetido');
  await dialog.getByRole('combobox', { name: 'Seleccionar grupo' }).click();
  await page.getByRole('option', { name: 'Operaciones', exact: true }).click();
  await dialog.getByRole('button', { name: 'Crear cuenta', exact: true }).click();

  await expect(
    page
      .locator('mat-snack-bar-container')
      .filter({ hasText: 'Ya existe otra cuenta de correo con ese correo electrónico.' }),
  ).toBeVisible();
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole('textbox', { name: 'Nombre' })).toHaveValue('Duplicada');
  await expect(dialog.getByRole('textbox', { name: 'Correo electrónico' })).toHaveValue(
    'SOPORTE@example.com',
  );
  await expect(dialog.getByRole('textbox', { name: 'Descripción' })).toHaveValue('Correo repetido');
});

test('connects an account through simulated Google and returns with CONNECTED, cleaned URL and refreshed list', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.googleResult = 'CONNECTED';
  await openMailboxFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Conectar la cuenta Pendiente' }).click();

  await expect(page).toHaveURL(/\/mantenimiento\/correo$/);
  await expect(
    page.locator('.app-mail-accounts-page__callback'),
  ).toContainText('La cuenta de correo se ha conectado correctamente.');
  await expect(page.locator('.app-mail-accounts-page__callback')).toHaveAttribute('role', 'status');
  await expect(accountEntry(page, 'Pendiente')).toContainText('Conectada');
  const authorizeRequest = state.requests.find(
    (request) =>
      request.method === 'POST' && request.path === '/api/v1/mailbox/accounts/2/authorize',
  );
  expect(authorizeRequest?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  await expectNoHorizontalOverflow(page);
});

test('shows the denied consent notice and keeps the URL clean', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.googleResult = 'DENIED';
  await openMailboxFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Conectar la cuenta Pendiente' }).click();

  await expect(page).toHaveURL(/\/mantenimiento\/correo$/);
  const notice = page.locator('.app-mail-accounts-page__callback');
  await expect(notice).toHaveAttribute('role', 'alert');
  await expect(notice).toContainText(
    'No se concedió permiso para conectar la cuenta de correo con Google.',
  );
  await expect(accountEntry(page, 'Pendiente')).toContainText('Pendiente de conexión');
});

test('explains duplicate email and mismatch reasons after callback errors', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.googleResult = 'ERROR';
  state.googleErrorReason = 'MAIL_ACCOUNT_EMAIL_DUPLICATED';
  await openMailboxFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Reconectar la cuenta Error OAuth' }).click();
  await expect(page).toHaveURL(/\/mantenimiento\/correo$/);
  const notice = page.locator('.app-mail-accounts-page__callback');
  await expect(notice).toHaveAttribute('role', 'alert');
  await expect(notice).toContainText('El correo de Gmail ya está asociado a otra cuenta.');
  await expect(notice).toContainText(
    'Revisa si ya existe otra cuenta con ese correo antes de volver a conectar.',
  );
  await expect(accountEntry(page, 'Error OAuth')).toContainText(
    'El correo de Gmail ya está asociado a otra cuenta.',
  );
  await expect(accountEntry(page, 'Error OAuth')).toContainText('2026');

  state.googleResult = 'ERROR';
  state.googleErrorReason = 'MAIL_ACCOUNT_EMAIL_MISMATCH';
  await page.getByRole('button', { name: 'Reconectar la cuenta Error OAuth' }).click();
  await expect(page).toHaveURL(/\/mantenimiento\/correo$/);
  const secondNotice = page.locator('.app-mail-accounts-page__callback');
  await expect(secondNotice).toContainText(
    'El correo devuelto por Gmail no coincide con el registrado para la cuenta.',
  );
  await expect(secondNotice).toContainText(
    'La cuenta de Gmail elegida debe coincidir con la cuenta registrada.',
  );
});

test('shows ERROR reasons and dates in the list with a reconnect action', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);

  const errored = accountEntry(page, 'Error OAuth');
  await expect(errored).toContainText('Se produjo un error en la conexión con Google.');
  await expect(errored).toContainText('2026');
  await expect(page.getByRole('button', { name: 'Reconectar la cuenta Error OAuth' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Editar la cuenta Error OAuth' })).toBeVisible();
});

test('shows account detail with email, description, group and status', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Ver detalle de la cuenta Soporte' }).click();
  const dialog = dialogByTitle(page, 'Detalle de la cuenta de correo');
  await expect(dialog).toBeVisible();
  await expect(dialog).toContainText('soporte@example.com');
  await expect(dialog).toContainText('Cuenta de soporte');
  await expect(dialog).toContainText('Operaciones');
  await expect(dialog).toContainText('Conectada');
  await expect(
    dialog.getByRole('link', { name: 'Ver correos de la cuenta Soporte' }),
  ).toHaveAttribute('href', '/mantenimiento/correo/mensajes?account=1');
  await expect(dialog.getByText('Descripción')).toBeVisible();
  await expectNoHorizontalOverflow(page);
});

test('edits an account with version and reloads on optimistic conflict without losing values', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);
  await markPage(page);

  await page.getByRole('button', { name: 'Editar la cuenta Soporte' }).click();
  const dialog = dialogByTitle(page, 'Editar cuenta de correo');
  await expect(dialog).toBeVisible();
  const nameInput = dialog.getByRole('textbox', { name: 'Nombre' });
  await expect(nameInput).toHaveValue('Soporte');
  const emailInput = dialog.getByRole('textbox', { name: 'Correo electrónico' });
  await expect(emailInput).toHaveValue('soporte@example.com');
  await expect(emailInput).not.toBeEditable();
  const descriptionInput = dialog.getByRole('textbox', { name: 'Descripción' });
  await expect(descriptionInput).toHaveValue('Cuenta de soporte');
  await nameInput.fill('Soporte editado');
  await descriptionInput.fill('Descripción editada');
  await dialog.getByRole('combobox', { name: 'Estado' }).click();
  await page.getByRole('option', { name: 'Deshabilitada', exact: true }).click();

  const serverAccount = state.accounts.find((account) => account.id === 1);
  if (!serverAccount) {
    throw new Error('Missing conflict fixture account');
  }
  serverAccount.version = 5;
  serverAccount.name = 'Nombre en servidor';

  await dialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  const conflictDialog = dialogByTitle(page, 'Datos desactualizados');
  await expect(conflictDialog).toBeVisible();
  await conflictDialog.getByRole('button', { name: 'Recargar', exact: true }).click();
  await expect(conflictDialog).toHaveCount(0);
  await expect(dialog).toBeVisible();
  await expect(nameInput).toHaveValue('Soporte editado');

  await dialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  await expect(accountEntry(page, 'Soporte editado')).toContainText('Deshabilitada');

  const putRequests = state.requests.filter(
    (request) => request.method === 'PUT' && request.path === '/api/v1/mailbox/accounts/1',
  );
  expect(putRequests).toHaveLength(2);
  expect(putRequests[0]?.body).toEqual({
    name: 'Soporte editado',
    description: 'Descripción editada',
    status: 'DISABLED',
    version: 2,
  });
  expect(putRequests[1]?.body).toEqual({
    name: 'Soporte editado',
    description: 'Descripción editada',
    status: 'DISABLED',
    version: 5,
  });
  for (const request of putRequests) {
    expect(request.body).not.toHaveProperty('email');
  }
  await expectPageNotReloaded(page);
});

test('deletes with confirmation, offers disabling when the account has data and warns when already disabled', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openMailboxFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Eliminar la cuenta Borrable' }).click();
  const confirmDelete = dialogByTitle(page, 'Eliminar cuenta de correo');
  await expect(confirmDelete).toBeVisible();
  await expect(confirmDelete).toContainText(
    '¿Seguro que quieres eliminar esta cuenta de correo? Esta acción no se puede deshacer.',
  );
  await confirmDelete.getByRole('button', { name: 'Eliminar', exact: true }).click();
  await expect(confirmDelete).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Eliminar la cuenta Borrable' })).toHaveCount(0);

  await page.getByRole('button', { name: 'Eliminar la cuenta Con datos' }).click();
  const firstConfirm = dialogByTitle(page, 'Eliminar cuenta de correo');
  await firstConfirm.getByRole('button', { name: 'Eliminar', exact: true }).click();
  const hasDataDialog = dialogByTitle(page, 'La cuenta tiene datos');
  await expect(hasDataDialog).toBeVisible();
  await expect(hasDataDialog).toContainText(
    'La cuenta tiene correos o filtros asociados y no se puede eliminar. Puedes deshabilitarla para conservar los datos.',
  );
  await expect(
    page
      .locator('mat-snack-bar-container')
      .filter({ hasText: 'La cuenta tiene correos o filtros; deshabilítala en lugar de eliminarla.' }),
  ).toHaveCount(0);
  await hasDataDialog.getByRole('button', { name: 'Deshabilitar', exact: true }).click();
  await expect(hasDataDialog).toHaveCount(0);
  await expect(accountEntry(page, 'Con datos')).toContainText('Deshabilitada');
  const disableRequest = state.requests.find(
    (request) => request.method === 'PUT' && request.path === '/api/v1/mailbox/accounts/5',
  );
  expect(disableRequest?.body).toEqual({
    name: 'Con datos',
    status: 'DISABLED',
    version: 2,
  });

  await page.getByRole('button', { name: 'Eliminar la cuenta Deshabilitada con datos' }).click();
  const secondConfirm = dialogByTitle(page, 'Eliminar cuenta de correo');
  await secondConfirm.getByRole('button', { name: 'Eliminar', exact: true }).click();
  await expect(page.locator('mat-snack-bar-container')).toContainText(
    'La cuenta tiene correos o filtros y ya está deshabilitada; no se puede eliminar.',
  );
  await expect(dialogByTitle(page, 'La cuenta tiene datos')).toHaveCount(0);
  await expect(
    page.getByRole('button', { name: 'Eliminar la cuenta Deshabilitada con datos' }),
  ).toBeVisible();
});

test('READER sees a read-only view without mutation actions and keeps the messages link', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'READER');
  await openMailboxFromMenu(page, testInfo);

  await expect(page.locator('.app-mail-accounts-page__readonly')).toHaveAttribute('role', 'status');
  await expect(page.locator('.app-mail-accounts-page__readonly')).toContainText(
    'Tienes acceso de solo lectura a las cuentas de correo.',
  );
  await expect(page.getByRole('button', { name: 'Nueva cuenta', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Conectar la cuenta Pendiente' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Reconectar la cuenta Soporte' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Editar la cuenta Soporte' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Eliminar la cuenta Soporte' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Ver detalle de la cuenta Soporte' })).toBeVisible();
  await expect(
    page.locator('a[href="/mantenimiento/correo/mensajes?account=1"]'),
  ).toBeVisible();
  expect(state.requests.every((request) => request.method === 'GET')).toBe(true);
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('hides the menu entry and redirects to forbidden without mailbox role', async ({
  page,
  context,
  baseURL,
}) => {
  await setupApi(page, context, baseURL, 'NO_ACCESS');
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await expect(page.locator('a[href="/mantenimiento/correo"]')).toHaveCount(0);

  await page.goto('/mantenimiento/correo');
  await expect(page).toHaveURL(/\/forbidden$/);
});

test('navigates to not-found when the accounts API returns 404', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.forcedError = {
    method: 'GET',
    pathPattern: /^\/api\/v1\/mailbox\/accounts$/,
    status: 404,
    code: 'RESOURCE_NOT_FOUND',
  };

  await page.goto('/mantenimiento/correo');
  await expect(page).toHaveURL(/\/not-found$/);
});
