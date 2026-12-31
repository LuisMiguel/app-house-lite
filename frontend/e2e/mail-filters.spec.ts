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

const CSRF_TOKEN = 'e2e-mail-filters-xsrf-token';

type MockRole = 'ADMIN' | 'READER' | 'NO_ACCESS';

interface MockAccountOption {
  id: number;
  name: string;
  groupId?: number;
  groupName?: string;
}

type MockCriteria = Record<string, unknown>;

interface MockFilter {
  id: number;
  name: string;
  description?: string | null;
  accountId: number;
  groupId?: number | null;
  criteria: MockCriteria;
  processorCode: string;
  hasProcessorPassword: boolean;
  periodicityMinutes: number;
  active: boolean;
  createdAt: string;
  version: number;
}

interface MockMatch {
  id: number;
  accountId: number;
  sender: string;
  subject: string;
  receivedAt: string;
  hasAttachments: boolean;
  snippet?: string;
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
}

interface ApiState {
  role: MockRole;
  filters: MockFilter[];
  accounts: MockAccountOption[];
  processors: string[];
  limits: { minPeriodicityMinutes: number; regexMaxLength: number };
  matches: Record<number, MockMatch[]>;
  historyIds: Set<number>;
  requests: RecordedRequest[];
  forcedError: ForcedError | null;
}

function initialAccounts(): MockAccountOption[] {
  return [
    { id: 1, name: 'Soporte', groupId: 2, groupName: 'Operaciones' },
    { id: 2, name: 'Facturación', groupId: 3, groupName: 'Dirección' },
  ];
}

function initialFilters(): MockFilter[] {
  return [
    {
      id: 1,
      name: 'Facturas',
      description: 'Facturas recibidas',
      accountId: 1,
      groupId: 2,
      criteria: {
        sender: { mode: 'CONTAINS', value: 'factura' },
        subject: { mode: 'CONTAINS', value: 'factura' },
      },
      processorCode: 'INVOICE_LIGHT',
      hasProcessorPassword: true,
      periodicityMinutes: 60,
      active: true,
      createdAt: '2026-01-01T09:00:00Z',
      version: 3,
    },
    {
      id: 2,
      name: 'Boletines',
      accountId: 2,
      groupId: 3,
      criteria: { subject: { mode: 'EQUALS', value: 'boletin' } },
      processorCode: 'NOOP',
      hasProcessorPassword: false,
      periodicityMinutes: 1440,
      active: false,
      createdAt: '2026-01-02T09:00:00Z',
      version: 1,
    },
    {
      id: 3,
      name: 'Procesador antiguo',
      accountId: 1,
      groupId: 2,
      criteria: { sender: { mode: 'EQUALS', value: 'old@example.com' } },
      processorCode: 'OLD_PROCESSOR',
      hasProcessorPassword: false,
      periodicityMinutes: 15,
      active: true,
      createdAt: '2026-01-03T09:00:00Z',
      version: 2,
    },
    {
      id: 4,
      name: 'Con histórico',
      accountId: 1,
      groupId: 2,
      criteria: { hasAttachment: true },
      processorCode: 'NOOP',
      hasProcessorPassword: false,
      periodicityMinutes: 5,
      active: true,
      createdAt: '2026-01-04T09:00:00Z',
      version: 1,
    },
    {
      id: 5,
      name: 'Sin histórico',
      accountId: 2,
      groupId: 3,
      criteria: { hasAttachment: false },
      processorCode: 'NOOP',
      hasProcessorPassword: false,
      periodicityMinutes: 120,
      active: false,
      createdAt: '2026-01-05T09:00:00Z',
      version: 1,
    },
  ];
}

function initialMatches(): Record<number, MockMatch[]> {
  const messages: MockMatch[] = [];
  for (let index = 1; index <= 25; index += 1) {
    const day = String((index % 27) + 1).padStart(2, '0');
    messages.push({
      id: 100 + index,
      accountId: 1,
      sender: `remitente${index}@example.com`,
      subject: `Asunto ${index}`,
      receivedAt: `2026-12-${day}T10:00:00Z`,
      hasAttachments: index % 2 === 0,
      snippet: `SECRET_SNIPPET_${index}`,
    });
  }
  return {
    1: messages,
    2: [
      {
        id: 200,
        accountId: 2,
        sender: 'boletin@example.com',
        subject: 'Boletín semanal',
        receivedAt: '2026-12-10T08:30:00Z',
        hasAttachments: false,
        snippet: 'SECRET_SNIPPET_BOLETIN',
      },
    ],
  };
}

function ownModules(role: MockRole): Record<string, unknown>[] {
  if (role === 'NO_ACCESS') {
    return [];
  }
  return [
    {
      id: 6,
      code: 'mail-filters',
      name: 'Filtros de correo',
      description: 'Filtros de correo entrante',
      active: true,
      role,
    },
  ];
}

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null ? (value as Record<string, unknown>) : {};
}

function parseBody(raw: string | null): Record<string, unknown> | null {
  if (raw === null || raw === '') {
    return null;
  }
  try {
    return asRecord(JSON.parse(raw));
  } catch {
    return null;
  }
}

function errorPayload(
  status: number,
  code: string,
  path: string,
  fieldErrors?: readonly { field: string; code: string }[],
): Record<string, unknown> {
  return {
    timestamp: '2026-12-28T10:00:00Z',
    status,
    code,
    message: code,
    path,
    ...(fieldErrors ? { fieldErrors } : {}),
  };
}

function filterResponse(filter: MockFilter): Record<string, unknown> {
  return {
    id: filter.id,
    name: filter.name,
    description: filter.description ?? null,
    accountId: filter.accountId,
    groupId: filter.groupId ?? null,
    criteria: filter.criteria,
    processorCode: filter.processorCode,
    hasProcessorPassword: filter.hasProcessorPassword,
    periodicityMinutes: filter.periodicityMinutes,
    active: filter.active,
    createdAt: filter.createdAt,
    version: filter.version,
  };
}

function matchResponse(message: MockMatch): Record<string, unknown> {
  return {
    id: message.id,
    accountId: message.accountId,
    sender: message.sender,
    subject: message.subject,
    receivedAt: message.receivedAt,
    hasAttachments: message.hasAttachments,
    ...(message.snippet === undefined ? {} : { snippet: message.snippet }),
  };
}

async function setupApi(
  page: Page,
  context: BrowserContext,
  baseURL: string | undefined,
  role: MockRole,
): Promise<ApiState> {
  const base = baseURL ?? 'http://localhost:4200';
  await context.addCookies([{ name: 'XSRF-TOKEN', value: CSRF_TOKEN, url: base }]);

  const state: ApiState = {
    role,
    filters: initialFilters(),
    accounts: initialAccounts(),
    processors: ['NOOP', 'INVOICE_LIGHT'],
    limits: { minPeriodicityMinutes: 5, regexMaxLength: 20 },
    matches: initialMatches(),
    historyIds: new Set([4]),
    requests: [],
    forcedError: null,
  };

  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({ status: 200, json: TEST_USER }),
  );
  await page.route('**/api/v1/me/modules', (route) =>
    route.fulfill({ status: 200, json: ownModules(state.role) }),
  );
  await page.route('**/api/v1/ping', (route) => route.fulfill({ status: 204, body: '' }));
  await page.route('**/api/v1/users/pending-count', (route) =>
    route.fulfill({ status: 200, json: { count: 0 } }),
  );

  const handleMailFiltersRoute = async (route: Route): Promise<void> => {
    const request = route.request();
    const method = request.method();
    const url = new URL(request.url());
    const path = url.pathname;
    const body =
      method === 'GET' || method === 'DELETE' ? null : parseBody(request.postData());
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
        json: errorPayload(forced.status, forced.code, path),
      });
      return;
    }

    if (path === '/api/v1/mail-filters/accounts' && method === 'GET') {
      await route.fulfill({ status: 200, json: state.accounts });
      return;
    }

    if (path === '/api/v1/mail-filters/settings' && method === 'GET') {
      await route.fulfill({ status: 200, json: state.limits });
      return;
    }

    if (path === '/api/v1/mail-filters/processors' && method === 'GET') {
      await route.fulfill({
        status: 200,
        json: state.processors.map((code) => ({ code })),
      });
      return;
    }

    if (path === '/api/v1/mail-filters' && method === 'GET') {
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const accountParam = url.searchParams.get('accountId');
      const activeParam = url.searchParams.get('active');
      const filtered = state.filters.filter((filter) => {
        if (accountParam !== null && filter.accountId !== Number(accountParam)) {
          return false;
        }
        if (activeParam === 'true' && !filter.active) {
          return false;
        }
        if (activeParam === 'false' && filter.active) {
          return false;
        }
        return true;
      });
      const start = pageNumber * size;
      const content = filtered.slice(start, start + size).map((filter) => filterResponse(filter));
      await route.fulfill({
        status: 200,
        json: {
          content,
          page: pageNumber,
          size,
          totalElements: filtered.length,
          totalPages: Math.ceil(filtered.length / size),
        },
      });
      return;
    }

    if (path === '/api/v1/mail-filters' && method === 'POST') {
      const name = typeof body?.['name'] === 'string' ? body['name'].trim() : '';
      const accountId =
        typeof body?.['accountId'] === 'number' ? body['accountId'] : null;
      if (name.length === 0 || accountId === null) {
        await route.fulfill({
          status: 400,
          json: errorPayload(400, 'VALIDATION_ERROR', path, [
            { field: 'name', code: 'REQUIRED' },
          ]),
        });
        return;
      }
      if (state.filters.some((filter) => filter.accountId === accountId && filter.name === name)) {
        await route.fulfill({
          status: 409,
          json: errorPayload(409, 'MAIL_FILTER_NAME_DUPLICATED', path),
        });
        return;
      }
      const account = state.accounts.find((candidate) => candidate.id === accountId);
      const nextId = state.filters.reduce((max, filter) => Math.max(max, filter.id), 0) + 1;
      const created: MockFilter = {
        id: nextId,
        name,
        description: typeof body?.['description'] === 'string' ? body['description'] : null,
        accountId,
        groupId: account?.groupId ?? null,
        criteria: asRecord(body?.['criteria']),
        processorCode:
          typeof body?.['processorCode'] === 'string' ? body['processorCode'] : '',
        hasProcessorPassword:
          typeof body?.['processorPassword'] === 'string' &&
          body['processorPassword'].length > 0,
        periodicityMinutes:
          typeof body?.['periodicityMinutes'] === 'number' ? body['periodicityMinutes'] : 5,
        active: false,
        createdAt: '2026-12-28T10:00:00Z',
        version: 1,
      };
      state.filters.push(created);
      await route.fulfill({ status: 201, json: filterResponse(created) });
      return;
    }

    const activateMatch = /^\/api\/v1\/mail-filters\/(\d+)\/(activate|deactivate)$/.exec(path);
    if (activateMatch && method === 'POST') {
      const id = Number(activateMatch[1]);
      const filter = state.filters.find((candidate) => candidate.id === id);
      if (!filter) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      filter.active = activateMatch[2] === 'activate';
      filter.version += 1;
      await route.fulfill({ status: 200, json: filterResponse(filter) });
      return;
    }

    const summaryMatch = /^\/api\/v1\/mail-filters\/(\d+)\/summary$/.exec(path);
    if (summaryMatch && method === 'GET') {
      const id = Number(summaryMatch[1]);
      const filter = state.filters.find((candidate) => candidate.id === id);
      if (!filter) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        json: state.historyIds.has(id)
          ? {
              lastRunAt: '2026-12-20T10:00:00Z',
              running: false,
              pending: 0,
              processed: 12,
              error: 0,
              failed: 0,
            }
          : {
              lastRunAt: null,
              running: false,
              pending: 0,
              processed: 0,
              error: 0,
              failed: 0,
            },
      });
      return;
    }

    const matchesMatch = /^\/api\/v1\/mail-filters\/(\d+)\/matches$/.exec(path);
    if (matchesMatch && method === 'GET') {
      const id = Number(matchesMatch[1]);
      const filter = state.filters.find((candidate) => candidate.id === id);
      if (!filter) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const allMatches = state.matches[id] ?? [];
      const start = pageNumber * size;
      const content = allMatches
        .slice(start, start + size)
        .map((message) => matchResponse(message));
      await route.fulfill({
        status: 200,
        json: {
          content,
          page: pageNumber,
          size,
          totalElements: allMatches.length,
          totalPages: Math.ceil(allMatches.length / size),
        },
      });
      return;
    }

    const detailMatch = /^\/api\/v1\/mail-filters\/(\d+)$/.exec(path);
    if (detailMatch) {
      const id = Number(detailMatch[1]);
      const filter = state.filters.find((candidate) => candidate.id === id);
      if (!filter) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (method === 'GET') {
        await route.fulfill({ status: 200, json: filterResponse(filter) });
        return;
      }
      if (method === 'DELETE') {
        state.filters = state.filters.filter((candidate) => candidate.id !== id);
        delete state.matches[id];
        await route.fulfill({ status: 204, body: '' });
        return;
      }
      if (method === 'PUT') {
        if (body?.['version'] !== filter.version) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'OPTIMISTIC_LOCK_CONFLICT', path),
          });
          return;
        }
        const processorPassword =
          typeof body['processorPassword'] === 'string' ? body['processorPassword'] : '';
        const clearProcessorPassword = body['clearProcessorPassword'] === true;
        if (clearProcessorPassword && processorPassword.length > 0) {
          await route.fulfill({
            status: 400,
            json: errorPayload(400, 'VALIDATION_ERROR', path, [
              { field: 'processorPassword', code: 'CONFLICT' },
            ]),
          });
          return;
        }
        const accountId =
          typeof body['accountId'] === 'number' ? body['accountId'] : filter.accountId;
        const account = state.accounts.find((candidate) => candidate.id === accountId);
        const updated: MockFilter = {
          ...filter,
          name: typeof body['name'] === 'string' ? body['name'].trim() : filter.name,
          description:
            typeof body['description'] === 'string' ? body['description'] : null,
          accountId,
          groupId: account?.groupId ?? filter.groupId ?? null,
          criteria: asRecord(body['criteria']),
          processorCode:
            typeof body['processorCode'] === 'string'
              ? body['processorCode']
              : filter.processorCode,
          hasProcessorPassword: clearProcessorPassword
            ? false
            : processorPassword.length > 0
              ? true
              : filter.hasProcessorPassword,
          periodicityMinutes:
            typeof body['periodicityMinutes'] === 'number'
              ? body['periodicityMinutes']
              : filter.periodicityMinutes,
          version: filter.version + 1,
        };
        const index = state.filters.findIndex((candidate) => candidate.id === id);
        state.filters[index] = updated;
        await route.fulfill({ status: 200, json: filterResponse(updated) });
        return;
      }
    }

    await route.fulfill({
      status: 404,
      json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
    });
  };

  await page.route(/\/api\/v1\/mail-filters(?:\/|\?|$)/, handleMailFiltersRoute);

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

async function openFiltersFromMenu(page: Page, testInfo: TestInfo): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await openMenuIfNeeded(page, testInfo);
  await page
    .getByRole('navigation', { name: 'Menú principal' })
    .locator('a[href="/mantenimiento/filtros"]')
    .click();
  await expect(page).toHaveURL(/\/mantenimiento\/filtros$/);
  await expect(
    page.getByRole('heading', { name: 'Filtros de correo', exact: true }),
  ).toBeVisible();
}

function dialogByTitle(page: Page, title: string): Locator {
  return page
    .locator('mat-dialog-container')
    .filter({ has: page.getByRole('heading', { name: title, exact: true }) });
}

async function chooseOption(page: Page, select: Locator, optionName: string): Promise<void> {
  await select.focus();
  await page.keyboard.press('Enter');
  await page.getByRole('option', { name: optionName, exact: true }).click();
  await waitForUiToSettle(page);
}

async function fillBeyondMaxLength(input: Locator, value: string): Promise<void> {
  await input.evaluate((element, next) => {
    const target = element as HTMLInputElement;
    const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set;
    setter?.call(target, next);
    target.dispatchEvent(new Event('input', { bubbles: true }));
  }, value);
}

async function waitForUiToSettle(page: Page): Promise<void> {
  await page.waitForFunction(
    () => {
      const runningAnimations = document
        .getAnimations()
        .filter((animation) => animation.playState === 'running');
      if (runningAnimations.length > 0) {
        return false;
      }
      if (document.querySelectorAll('.mat-ripple-element').length > 0) {
        return false;
      }
      const overlays = document.querySelectorAll<HTMLElement>(
        '.mat-mdc-dialog-container, .mat-snack-bar-container',
      );
      for (const overlay of overlays) {
        if (Number(getComputedStyle(overlay).opacity) < 1) {
          return false;
        }
      }
      return true;
    },
    undefined,
    { timeout: 5000 },
  );
}

async function expectNoSeriousAxeViolations(page: Page): Promise<void> {
  await waitForUiToSettle(page);
  const results = await new AxeBuilder({ page }).analyze();
  const seriousOrCritical = results.violations.filter(
    (violation) => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(
    seriousOrCritical.map((violation) => violation.id),
    JSON.stringify(seriousOrCritical, null, 2),
  ).toEqual([]);
}

async function expectFocusVisible(page: Page): Promise<void> {
  const focusVisible = await page.evaluate(() => {
    const active = document.activeElement;
    return active !== null && active.matches(':focus-visible');
  });
  expect(focusVisible).toBe(true);
}

function filterEntry(page: Page, name: string): Locator {
  return page
    .locator('table tr[mat-row], li.app-mail-filters-page__card')
    .filter({ has: page.getByText(name, { exact: true }) })
    .first();
}

function previewEntry(scope: Locator, sender: string): Locator {
  return scope
    .locator('table tr[mat-row], li.app-mail-filter-preview__card')
    .filter({ hasText: sender })
    .first();
}

function formSelect(scope: Locator, name: string, index = 0): Locator {
  return scope.getByRole('combobox', { name, exact: true }).nth(index);
}

function listRequests(state: ApiState): RecordedRequest[] {
  return state.requests.filter(
    (request) => request.method === 'GET' && request.path === '/api/v1/mail-filters',
  );
}

function lastListRequest(state: ApiState): RecordedRequest | undefined {
  return listRequests(state).at(-1);
}

function createRequests(state: ApiState): RecordedRequest[] {
  return state.requests.filter(
    (request) => request.method === 'POST' && request.path === '/api/v1/mail-filters',
  );
}

function putRequests(state: ApiState, id: number): RecordedRequest[] {
  return state.requests.filter(
    (request) => request.method === 'PUT' && request.path === `/api/v1/mail-filters/${id}`,
  );
}

function requestsFor(state: ApiState, method: string, path: string): RecordedRequest[] {
  return state.requests.filter(
    (request) => request.method === method && request.path === path,
  );
}

function searchParams(request: RecordedRequest | undefined): URLSearchParams {
  if (request === undefined) {
    return new URLSearchParams();
  }
  return new URL(request.url, 'http://localhost').searchParams;
}

test('lists mail filters from the menu with account and status filters and executions links', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await expect(page.getByRole('button', { name: 'Nuevo filtro', exact: true })).toBeVisible();

  if (isMobileProject(testInfo)) {
    await expect(page.getByRole('table')).toHaveCount(0);
    await expect(page.getByRole('list', { name: 'Filtros de correo' })).toBeVisible();
  } else {
    await expect(
      page.getByRole('table', { name: 'Listado de filtros de correo' }),
    ).toBeVisible();
  }

  const facturas = filterEntry(page, 'Facturas');
  await expect(facturas).toContainText('Soporte');
  await expect(facturas).toContainText('Operaciones');
  await expect(facturas).toContainText('INVOICE_LIGHT');
  await expect(facturas).toContainText('Cada hora');
  await expect(facturas).toContainText('Activo');

  const boletines = filterEntry(page, 'Boletines');
  await expect(boletines).toContainText('Facturación');
  await expect(boletines).toContainText('Dirección');
  await expect(boletines).toContainText('Cada día');
  await expect(boletines).toContainText('Inactivo');

  await expect(
    page.locator('a[href="/mantenimiento/filtros/1/ejecuciones"]'),
  ).toBeVisible();

  const filtersGroup = page.getByRole('group', { name: 'Filtros del listado' });
  const accountSelect = filtersGroup.getByRole('combobox', { name: 'Cuenta' });
  const statusSelect = filtersGroup.getByRole('combobox', { name: 'Estado' });

  await chooseOption(page, accountSelect, 'Facturación');
  await expect(filterEntry(page, 'Boletines')).toBeVisible();
  await expect(filterEntry(page, 'Facturas')).toHaveCount(0);
  await expect
    .poll(() => searchParams(lastListRequest(state)).get('accountId'))
    .toBe('2');
  expect(searchParams(lastListRequest(state)).get('page')).toBe('0');

  await chooseOption(page, statusSelect, 'Inactivos');
  await expect.poll(() => searchParams(lastListRequest(state)).get('active')).toBe('false');
  await expect(filterEntry(page, 'Boletines')).toBeVisible();

  await chooseOption(page, statusSelect, 'Activos');
  await expect.poll(() => searchParams(lastListRequest(state)).get('active')).toBe('true');
  await expect(
    page.getByText('No hay filtros que coincidan con los filtros seleccionados.'),
  ).toBeVisible();

  await chooseOption(page, accountSelect, 'Todas las cuentas');
  await expect(filterEntry(page, 'Facturas')).toBeVisible();
  await expect(filterEntry(page, 'Boletines')).toHaveCount(0);

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('shows translated processor labels and sends the original processor code', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.filters[0].processorCode = 'IBERDROLA_ELECTRICITY_BILL';
  state.processors.push('IBERDROLA_ELECTRICITY_BILL');
  await openFiltersFromMenu(page, testInfo);

  const facturas = filterEntry(page, 'Facturas');
  await expect(facturas).toContainText('Facturas de electricidad de Iberdrola');
  await expect(facturas).not.toContainText('IBERDROLA_ELECTRICITY_BILL');

  await page.getByRole('button', { name: 'Nuevo filtro', exact: true }).click();
  const dialog = dialogByTitle(page, 'Nuevo filtro de correo');
  await expect(dialog).toBeVisible();
  await dialog.locator('input[formcontrolname="name"]').fill('Facturas electricidad');
  await chooseOption(page, formSelect(dialog, 'Cuenta de correo'), 'Soporte');
  await chooseOption(
    page,
    formSelect(dialog, 'Procesador'),
    'Facturas de electricidad de Iberdrola',
  );
  await dialog.locator('input[formcontrolname="periodicityValue"]').fill('2');
  await chooseOption(page, formSelect(dialog, 'Unidad'), 'Horas');
  await chooseOption(page, formSelect(dialog, 'Coincidencia', 0), 'Contiene');
  await dialog.locator('input[formcontrolname="senderValue"]').fill('factura');
  await dialog.getByRole('button', { name: 'Crear filtro', exact: true }).click();
  await expect(dialog).toHaveCount(0);

  const createdEntry = filterEntry(page, 'Facturas electricidad');
  await expect(createdEntry).toContainText('Facturas de electricidad de Iberdrola');
  await expect(createdEntry).not.toContainText('IBERDROLA_ELECTRICITY_BILL');
  const create = createRequests(state).at(-1);
  expect(create?.body).toEqual({
    name: 'Facturas electricidad',
    accountId: 1,
    criteria: { sender: { mode: 'CONTAINS', value: 'factura' } },
    processorCode: 'IBERDROLA_ELECTRICITY_BILL',
    periodicityMinutes: 120,
  });
});

test('opens the create form from the keyboard with inactive notice, preview guide and visible focus', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  const createButton = page.getByRole('button', { name: 'Nuevo filtro', exact: true });
  await createButton.focus();
  await page.keyboard.press('Enter');

  const dialog = dialogByTitle(page, 'Nuevo filtro de correo');
  await expect(dialog).toBeVisible();
  const notice = dialog.locator('.app-mail-filter-form__notice');
  await expect(notice).toHaveAttribute('role', 'note');
  await expect(notice).toContainText('El filtro se creará inactivo.');
  const guide = dialog.locator('.app-mail-filter-form__guide');
  await expect(guide).toHaveAttribute('role', 'note');
  await expect(guide).toContainText(
    'Guarda el filtro para ver la vista previa; se crea inactivo.',
  );
  await expect(
    dialog.getByRole('button', { name: 'Ver vista previa del filtro', exact: true }),
  ).toBeDisabled();

  const nameInput = dialog.locator('input[formcontrolname="name"]');
  await expect(nameInput).toBeVisible();
  await waitForUiToSettle(page);
  let nameFocused = false;
  for (let attempt = 0; attempt < 8; attempt += 1) {
    await page.keyboard.press('Tab');
    nameFocused = await nameInput.evaluate((element) => element === document.activeElement);
    if (nameFocused) {
      break;
    }
  }
  expect(nameFocused).toBe(true);
  await expectFocusVisible(page);

  await chooseOption(page, formSelect(dialog, 'Cuenta de correo'), 'Soporte');
  await expect(dialog.locator('.app-mail-filter-form__group')).toContainText('Operaciones');
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);

  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
  await expect(createButton).toBeFocused();
});

test('validates criteria, lengths, regex pattern and periodicity minimum before creating', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Nuevo filtro', exact: true }).click();
  const dialog = dialogByTitle(page, 'Nuevo filtro de correo');
  await expect(dialog).toBeVisible();

  await dialog.locator('input[formcontrolname="name"]').fill('Validaciones');
  await chooseOption(page, formSelect(dialog, 'Cuenta de correo'), 'Soporte');
  await chooseOption(page, formSelect(dialog, 'Procesador'), 'NOOP');
  await dialog.locator('input[formcontrolname="periodicityValue"]').fill('4');

  const submit = dialog.getByRole('button', { name: 'Crear filtro', exact: true });
  await submit.click();
  await expect(dialog.getByRole('alert').filter({ hasText: 'Indica al menos un criterio.' }))
    .toBeVisible();
  await expect(
    dialog.getByRole('alert').filter({ hasText: 'La periodicidad mínima es de 5 minutos.' }),
  ).toBeVisible();
  expect(createRequests(state)).toHaveLength(0);

  const senderInput = dialog.locator('input[formcontrolname="senderValue"]');
  await expect(senderInput).toHaveAttribute('maxlength', '1000');
  await fillBeyondMaxLength(senderInput, 'a'.repeat(1001));
  await submit.click();
  await expect(
    dialog.getByRole('alert').filter({
      hasText: 'El remitente no puede superar los 1000 caracteres.',
    }),
  ).toBeVisible();
  expect(createRequests(state)).toHaveLength(0);
  await senderInput.fill('');

  const filenameInput = dialog.locator('input[formcontrolname="attachmentFilenameValue"]');
  const mimeInput = dialog.locator('input[formcontrolname="attachmentMimeTypeValue"]');
  await expect(filenameInput).toHaveAttribute('maxlength', '500');
  await expect(mimeInput).toHaveAttribute('maxlength', '255');
  await fillBeyondMaxLength(filenameInput, 'b'.repeat(501));
  await fillBeyondMaxLength(mimeInput, 'c'.repeat(256));
  await submit.click();
  await expect(
    dialog.getByRole('alert').filter({
      hasText: 'El nombre del adjunto no puede superar los 500 caracteres.',
    }),
  ).toBeVisible();
  await expect(
    dialog.getByRole('alert').filter({
      hasText: 'El tipo MIME no puede superar los 255 caracteres.',
    }),
  ).toBeVisible();
  expect(createRequests(state)).toHaveLength(0);
  await filenameInput.fill('');
  await mimeInput.fill('');

  const subjectInput = dialog.locator('input[formcontrolname="subjectValue"]');
  await chooseOption(page, formSelect(dialog, 'Coincidencia', 1), 'Expresión regular');
  await subjectInput.fill('(');
  await submit.click();
  await expect(
    dialog.getByText(
      'El patrón de la expresión regular no es válido o es demasiado largo.',
    ),
  ).toBeVisible();
  expect(createRequests(state)).toHaveLength(0);

  await subjectInput.fill('a'.repeat(21));
  await submit.click();
  await expect(
    dialog.getByText(
      'El patrón de la expresión regular no es válido o es demasiado largo.',
    ),
  ).toBeVisible();
  expect(createRequests(state)).toHaveLength(0);

  await expectNoHorizontalOverflow(page);
  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
});

test('creates an inactive filter with duplicate name feedback and accepts identical criteria with another name', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Nuevo filtro', exact: true }).click();
  const dialog = dialogByTitle(page, 'Nuevo filtro de correo');
  await expect(dialog).toBeVisible();

  const nameInput = dialog.locator('input[formcontrolname="name"]');
  await nameInput.fill('Facturas');
  await chooseOption(page, formSelect(dialog, 'Cuenta de correo'), 'Soporte');
  await chooseOption(page, formSelect(dialog, 'Procesador'), 'NOOP');
  await dialog.locator('input[formcontrolname="periodicityValue"]').fill('2');
  await chooseOption(page, formSelect(dialog, 'Unidad'), 'Horas');
  await chooseOption(page, formSelect(dialog, 'Coincidencia', 0), 'Contiene');
  await dialog.locator('input[formcontrolname="senderValue"]').fill('factura');
  await chooseOption(page, formSelect(dialog, 'Coincidencia', 1), 'Contiene');
  await dialog.locator('input[formcontrolname="subjectValue"]').fill('factura');

  const submit = dialog.getByRole('button', { name: 'Crear filtro', exact: true });
  await submit.click();
  await expect(
    dialog.getByRole('alert').filter({
      hasText: 'Ya existe un filtro con ese nombre en esta cuenta.',
    }),
  ).toBeVisible();
  await expect(dialog).toBeVisible();
  expect(createRequests(state)).toHaveLength(1);
  const firstCreate = createRequests(state)[0];
  expect(firstCreate?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  expect(firstCreate?.body).toEqual({
    name: 'Facturas',
    accountId: 1,
    criteria: {
      sender: { mode: 'CONTAINS', value: 'factura' },
      subject: { mode: 'CONTAINS', value: 'factura' },
    },
    processorCode: 'NOOP',
    periodicityMinutes: 120,
  });
  expect(state.filters).toHaveLength(5);

  await nameInput.fill('Facturas copia');
  await submit.click();
  await expect(dialog).toHaveCount(0);

  const createdEntry = filterEntry(page, 'Facturas copia');
  await expect(createdEntry).toContainText('Soporte');
  await expect(createdEntry).toContainText('Operaciones');
  await expect(createdEntry).toContainText('NOOP');
  await expect(createdEntry).toContainText('Cada 2 horas');
  await expect(createdEntry).toContainText('Inactivo');

  expect(createRequests(state)).toHaveLength(2);
  expect(createRequests(state)[1]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  expect(createRequests(state)[1]?.body).toEqual({
    name: 'Facturas copia',
    accountId: 1,
    criteria: {
      sender: { mode: 'CONTAINS', value: 'factura' },
      subject: { mode: 'CONTAINS', value: 'factura' },
    },
    processorCode: 'NOOP',
    periodicityMinutes: 120,
  });
  const original = state.filters.find((filter) => filter.id === 1);
  const copy = state.filters.find((filter) => filter.name === 'Facturas copia');
  expect(copy?.criteria).toEqual(original?.criteria);
  expect(copy?.active).toBe(false);
  await expect(page.locator('mat-snack-bar-container')).toContainText('Filtro creado inactivo.');
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('edits a filter with a missing processor warning, blocks save until valid and sends version', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Editar el filtro Procesador antiguo' }).click();
  const dialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(dialog).toBeVisible();
  await expect(
    dialog.getByRole('alert').filter({
      hasText: 'El procesador actual ya no está disponible. Elige uno vigente para guardar.',
    }),
  ).toBeVisible();
  await expect(
    dialog.getByRole('alert').filter({ hasText: 'El procesador seleccionado no existe.' }),
  ).toBeVisible();

  const save = dialog.getByRole('button', { name: 'Guardar cambios', exact: true });
  await save.click();
  expect(putRequests(state, 3)).toHaveLength(0);

  await chooseOption(page, formSelect(dialog, 'Procesador'), 'NOOP');
  await dialog.locator('input[formcontrolname="name"]').fill('Procesador corregido');
  await save.click();
  await expect(dialog).toHaveCount(0);

  const updatedEntry = filterEntry(page, 'Procesador corregido');
  await expect(updatedEntry).toContainText('NOOP');
  expect(putRequests(state, 3)).toHaveLength(1);
  const update = putRequests(state, 3)[0];
  expect(update?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  expect(update?.body).toMatchObject({
    name: 'Procesador corregido',
    accountId: 1,
    criteria: { sender: { mode: 'EQUALS', value: 'old@example.com' } },
    processorCode: 'NOOP',
    periodicityMinutes: 15,
    version: 2,
  });
  expect(update?.body).not.toHaveProperty('active');
  const stored = state.filters.find((filter) => filter.id === 3);
  expect(stored?.processorCode).toBe('NOOP');
  expect(stored?.version).toBe(3);
  await expectNoHorizontalOverflow(page);
});

test('creates a filter with an optional processor password without exposing the secret in responses', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Nuevo filtro', exact: true }).click();
  const dialog = dialogByTitle(page, 'Nuevo filtro de correo');
  await expect(dialog).toBeVisible();

  const passwordInput = dialog.locator('input[formcontrolname="processorPassword"]');
  await expect(passwordInput).toHaveAttribute('type', 'password');
  await expect(passwordInput).toHaveAttribute('maxlength', '500');
  await expect(passwordInput).toHaveAttribute('aria-label', 'Contraseña del PDF opcional');
  await expect(dialog).toContainText('Opcional. Se guarda cifrada y no se vuelve a mostrar.');
  await expect(dialog.getByRole('checkbox')).toHaveCount(0);

  const secret = 'secret-pdf-pass-123';
  await dialog.locator('input[formcontrolname="name"]').fill('Facturas con contraseña');
  await chooseOption(page, formSelect(dialog, 'Cuenta de correo'), 'Soporte');
  await chooseOption(page, formSelect(dialog, 'Procesador'), 'NOOP');
  await dialog.locator('input[formcontrolname="periodicityValue"]').fill('2');
  await chooseOption(page, formSelect(dialog, 'Unidad'), 'Horas');
  await chooseOption(page, formSelect(dialog, 'Coincidencia', 0), 'Contiene');
  await dialog.locator('input[formcontrolname="senderValue"]').fill('factura');
  await passwordInput.fill(secret);

  await dialog.getByRole('button', { name: 'Crear filtro', exact: true }).click();
  await expect(dialog).toHaveCount(0);

  expect(createRequests(state)).toHaveLength(1);
  const create = createRequests(state)[0];
  expect(create?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  expect(create?.body).toEqual({
    name: 'Facturas con contraseña',
    accountId: 1,
    criteria: { sender: { mode: 'CONTAINS', value: 'factura' } },
    processorCode: 'NOOP',
    periodicityMinutes: 120,
    processorPassword: secret,
  });
  const stored = state.filters.find((filter) => filter.name === 'Facturas con contraseña');
  expect(stored?.hasProcessorPassword).toBe(true);
  expect(JSON.stringify(state.filters)).not.toContain(secret);
  await expect(filterEntry(page, 'Facturas con contraseña')).toBeVisible();
  await expect(page.locator('body')).not.toContainText(secret);

  await page.getByRole('button', { name: 'Editar el filtro Facturas con contraseña' }).click();
  const editDialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(editDialog).toBeVisible();
  await expect(editDialog).toContainText('Contraseña del PDF');
  await expect(editDialog).toContainText('Configurada');
  await expect(editDialog.locator('input[formcontrolname="processorPassword"]')).toHaveValue('');
  await editDialog.getByRole('button', { name: 'Cerrar', exact: true }).click();
  await expect(editDialog).toHaveCount(0);

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('edits a filter processor password: keeps, replaces, blocks conflict and clears without secret', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Editar el filtro Facturas' }).click();
  let dialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(dialog).toBeVisible();
  await expect(dialog).toContainText('Configurada');
  await expect(dialog).toContainText(
    'Déjala vacía para conservar la contraseña actual. Si escribes una nueva, se sustituirá.',
  );
  const keepPasswordInput = dialog.locator('input[formcontrolname="processorPassword"]');
  await expect(keepPasswordInput).toHaveValue('');
  await expect(keepPasswordInput).toHaveAttribute('type', 'password');
  const clearCheckbox = dialog.getByRole('checkbox', {
    name: 'Eliminar la contraseña guardada',
  });
  await expect(clearCheckbox).toBeVisible();
  await expect(clearCheckbox).not.toBeChecked();

  await dialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  expect(putRequests(state, 1)).toHaveLength(1);
  expect(putRequests(state, 1)[0]?.body).not.toHaveProperty('processorPassword');
  expect(putRequests(state, 1)[0]?.body).not.toHaveProperty('clearProcessorPassword');
  expect(state.filters.find((filter) => filter.id === 1)?.hasProcessorPassword).toBe(true);

  await page.getByRole('button', { name: 'Editar el filtro Facturas' }).click();
  dialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(dialog).toBeVisible();
  await expect(dialog).toContainText('Configurada');
  const firstSecret = 'secret-new-pass-456';
  await dialog.locator('input[formcontrolname="processorPassword"]').fill(firstSecret);
  await dialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  expect(putRequests(state, 1)).toHaveLength(2);
  expect(putRequests(state, 1)[1]?.body).toMatchObject({
    processorPassword: firstSecret,
    version: 4,
  });
  expect(putRequests(state, 1)[1]?.body).not.toHaveProperty('clearProcessorPassword');
  expect(state.filters.find((filter) => filter.id === 1)?.hasProcessorPassword).toBe(true);
  await expect(page.locator('body')).not.toContainText(firstSecret);

  await page.getByRole('button', { name: 'Editar el filtro Facturas' }).click();
  dialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(dialog).toBeVisible();
  await expect(dialog).toContainText('Configurada');
  await dialog.locator('input[formcontrolname="processorPassword"]').fill('secret-conflict-789');
  const conflictCheckbox = dialog.getByRole('checkbox', {
    name: 'Eliminar la contraseña guardada',
  });
  await conflictCheckbox.check();
  await dialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  await expect(
    dialog.getByRole('alert').filter({
      hasText: 'No puedes introducir una contraseña nueva y marcar eliminar la contraseña a la vez.',
    }),
  ).toBeVisible();
  expect(putRequests(state, 1)).toHaveLength(2);
  expect(state.filters.find((filter) => filter.id === 1)?.hasProcessorPassword).toBe(true);

  await dialog.locator('input[formcontrolname="processorPassword"]').fill('');
  await dialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  expect(putRequests(state, 1)).toHaveLength(3);
  expect(putRequests(state, 1)[2]?.body).toMatchObject({
    clearProcessorPassword: true,
    version: 5,
  });
  expect(putRequests(state, 1)[2]?.body).not.toHaveProperty('processorPassword');
  const cleared = state.filters.find((filter) => filter.id === 1);
  expect(cleared?.hasProcessorPassword).toBe(false);
  expect(JSON.stringify(state.filters)).not.toContain(firstSecret);

  await page.getByRole('button', { name: 'Editar el filtro Facturas' }).click();
  dialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(dialog).toBeVisible();
  await expect(dialog).toContainText('Sin configurar');
  await expect(dialog.getByRole('checkbox')).toHaveCount(0);
  await expect(dialog.locator('input[formcontrolname="processorPassword"]')).toHaveValue('');

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('adds a processor password to a filter without configured password', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Editar el filtro Boletines' }).click();
  const dialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(dialog).toBeVisible();
  await expect(dialog).toContainText('Sin configurar');
  await expect(dialog).toContainText('Opcional. Se guarda cifrada y no se vuelve a mostrar.');
  await expect(dialog.getByRole('checkbox')).toHaveCount(0);

  const secret = 'first-secret-pass-123';
  await dialog.locator('input[formcontrolname="processorPassword"]').fill(secret);
  await dialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  expect(putRequests(state, 2)).toHaveLength(1);
  expect(putRequests(state, 2)[0]?.body).toMatchObject({
    processorPassword: secret,
    version: 1,
  });
  expect(putRequests(state, 2)[0]?.body).not.toHaveProperty('clearProcessorPassword');
  expect(state.filters.find((filter) => filter.id === 2)?.hasProcessorPassword).toBe(true);
  await expect(page.locator('body')).not.toContainText(secret);

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('shows page preview with server pagination from the list and from the edit dialog without snippet', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Ver vista previa del filtro Facturas' }).click();
  const preview = dialogByTitle(page, 'Vista previa de coincidencias');
  await expect(preview).toBeVisible();
  await expect(preview.locator('.app-mail-filter-preview__name')).toContainText('Facturas');

  if (isMobileProject(testInfo)) {
    await expect(preview.getByRole('table')).toHaveCount(0);
    await expect(preview.getByRole('list', { name: 'Correos coincidentes' })).toBeVisible();
  } else {
    await expect(preview.getByRole('table', { name: 'Correos coincidentes' })).toBeVisible();
  }

  const firstMessage = previewEntry(preview, 'remitente1@example.com');
  await expect(firstMessage).toContainText('Asunto 1');
  await expect(firstMessage).toContainText('Sin adjunto');
  const secondMessage = previewEntry(preview, 'remitente2@example.com');
  await expect(secondMessage).toContainText('Con adjunto');
  await expect(preview).not.toContainText('SECRET_SNIPPET');

  const paginator = preview.locator('mat-paginator');
  await expect(paginator).toHaveAttribute('aria-label', 'Paginación de correos coincidentes');
  await paginator.locator('button.mat-mdc-paginator-navigation-next').click();
  await expect(preview.getByText('remitente21@example.com', { exact: true })).toBeVisible();
  const matchRequests = requestsFor(state, 'GET', '/api/v1/mail-filters/1/matches');
  expect(searchParams(matchRequests.at(-1)).get('page')).toBe('1');
  expect(searchParams(matchRequests.at(-1)).get('size')).toBe('20');

  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);

  await preview.getByRole('button', { name: 'Cerrar', exact: true }).click();
  await expect(preview).toHaveCount(0);

  await page.getByRole('button', { name: 'Editar el filtro Facturas' }).click();
  const editDialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(editDialog).toBeVisible();
  await editDialog
    .getByRole('button', { name: 'Ver vista previa del filtro', exact: true })
    .click();
  const previewFromEdit = dialogByTitle(page, 'Vista previa de coincidencias');
  await expect(previewFromEdit).toBeVisible();
  await expect(previewFromEdit.getByText('remitente1@example.com', { exact: true })).toBeVisible();
  expect(requestsFor(state, 'GET', '/api/v1/mail-filters/1/matches').length).toBeGreaterThanOrEqual(
    3,
  );
  await previewFromEdit.getByRole('button', { name: 'Cerrar', exact: true }).click();
  await expect(previewFromEdit).toHaveCount(0);
  await editDialog.getByRole('button', { name: 'Cerrar', exact: true }).click();
  await expect(editDialog).toHaveCount(0);
});

test('activates and deactivates a filter from the list with CSRF', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  const toggle = page.getByRole('switch', {
    name: 'Activar o desactivar el filtro Boletines',
  });
  await expect(toggle).toHaveAttribute('aria-checked', 'false');
  await toggle.click();
  await expect(filterEntry(page, 'Boletines')).toContainText('Activo');
  await expect(toggle).toHaveAttribute('aria-checked', 'true');

  const activateRequests = requestsFor(state, 'POST', '/api/v1/mail-filters/2/activate');
  expect(activateRequests).toHaveLength(1);
  expect(activateRequests[0]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  await expect(page.locator('mat-snack-bar-container').last()).toContainText(
    'Filtro activado.',
  );

  await toggle.click();
  await expect(filterEntry(page, 'Boletines')).toContainText('Inactivo');
  await expect(toggle).toHaveAttribute('aria-checked', 'false');
  const deactivateRequests = requestsFor(state, 'POST', '/api/v1/mail-filters/2/deactivate');
  expect(deactivateRequests).toHaveLength(1);
  expect(deactivateRequests[0]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  await expect(page.locator('mat-snack-bar-container').last()).toContainText(
    'Filtro desactivado.',
  );
  const stored = state.filters.find((filter) => filter.id === 2);
  expect(stored?.active).toBe(false);
});

test('reloads the latest filter data on optimistic lock conflict and saves again with the new version', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Editar el filtro Facturas' }).click();
  const editDialog = dialogByTitle(page, 'Editar filtro de correo');
  await expect(editDialog).toBeVisible();
  const nameInput = editDialog.locator('input[formcontrolname="name"]');
  const descriptionInput = editDialog.locator('textarea[formcontrolname="description"]');
  await nameInput.fill('Facturas locales');

  const serverFilter = state.filters.find((filter) => filter.id === 1);
  if (!serverFilter) {
    throw new Error('Missing filter fixture');
  }
  serverFilter.name = 'Facturas servidor';
  serverFilter.description = 'Cambio concurrente';
  serverFilter.version = 4;

  await editDialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  const conflict = dialogByTitle(page, 'Datos desactualizados');
  await expect(conflict).toBeVisible();
  await expect(conflict).toContainText(
    'Otro usuario ha modificado estos datos. Recarga antes de volver a intentarlo.',
  );
  expect(putRequests(state, 1)).toHaveLength(1);
  expect(putRequests(state, 1)[0]?.body).toMatchObject({
    name: 'Facturas locales',
    version: 3,
  });

  await conflict.getByRole('button', { name: 'Recargar', exact: true }).click();
  await expect(nameInput).toHaveValue('Facturas servidor');
  await expect(descriptionInput).toHaveValue('Cambio concurrente');
  await expect(editDialog).toBeVisible();
  await expect(conflict).toHaveCount(0);
  expect(requestsFor(state, 'GET', '/api/v1/mail-filters/1')).toHaveLength(1);

  await editDialog.getByRole('button', { name: 'Guardar cambios', exact: true }).click();
  await expect(editDialog).toHaveCount(0);
  expect(putRequests(state, 1)).toHaveLength(2);
  expect(putRequests(state, 1)[1]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  expect(putRequests(state, 1)[1]?.body).toMatchObject({
    name: 'Facturas servidor',
    description: 'Cambio concurrente',
    version: 4,
  });
  await expect(filterEntry(page, 'Facturas servidor')).toBeVisible();
  await expect(page.locator('mat-snack-bar-container').last()).toContainText(
    'Filtro actualizado.',
  );
});

test('deletes filters with and without history using the adapted confirmation', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openFiltersFromMenu(page, testInfo);

  await page.getByRole('button', { name: 'Eliminar el filtro Con histórico' }).click();
  let confirm = dialogByTitle(page, 'Eliminar filtro de correo');
  await expect(confirm).toBeVisible();
  await expect(confirm).toContainText(
    'El filtro tiene histórico de procesado: se desactivará y se conservará el histórico, y el nombre quedará libre.',
  );
  expect(requestsFor(state, 'GET', '/api/v1/mail-filters/4/summary')).toHaveLength(1);
  await confirm.getByRole('button', { name: 'Cancelar', exact: true }).click();
  await expect(confirm).toHaveCount(0);
  await expect(filterEntry(page, 'Con histórico')).toBeVisible();
  expect(requestsFor(state, 'DELETE', '/api/v1/mail-filters/4')).toHaveLength(0);

  await page.getByRole('button', { name: 'Eliminar el filtro Con histórico' }).click();
  confirm = dialogByTitle(page, 'Eliminar filtro de correo');
  await expect(confirm).toBeVisible();
  await confirm.getByRole('button', { name: 'Eliminar', exact: true }).click();
  await expect(confirm).toHaveCount(0);
  await expect(filterEntry(page, 'Con histórico')).toHaveCount(0);
  expect(requestsFor(state, 'DELETE', '/api/v1/mail-filters/4')).toHaveLength(1);
  expect(requestsFor(state, 'DELETE', '/api/v1/mail-filters/4')[0]?.headers['x-xsrf-token']).toBe(
    CSRF_TOKEN,
  );

  await page.getByRole('button', { name: 'Eliminar el filtro Sin histórico' }).click();
  confirm = dialogByTitle(page, 'Eliminar filtro de correo');
  await expect(confirm).toBeVisible();
  await expect(confirm).toContainText(
    '¿Seguro que quieres eliminar el filtro? Esta acción no se puede deshacer.',
  );
  expect(requestsFor(state, 'GET', '/api/v1/mail-filters/5/summary')).toHaveLength(1);
  await confirm.getByRole('button', { name: 'Eliminar', exact: true }).click();
  await expect(confirm).toHaveCount(0);
  await expect(filterEntry(page, 'Sin histórico')).toHaveCount(0);
  expect(requestsFor(state, 'DELETE', '/api/v1/mail-filters/5')).toHaveLength(1);
  expect(requestsFor(state, 'DELETE', '/api/v1/mail-filters/5')[0]?.headers['x-xsrf-token']).toBe(
    CSRF_TOKEN,
  );
  expect(state.filters.map((filter) => filter.id)).not.toContain(4);
  expect(state.filters.map((filter) => filter.id)).not.toContain(5);
});

test('READER sees a read-only view without mutation actions and keeps preview and executions', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'READER');
  await openFiltersFromMenu(page, testInfo);

  const readOnly = page.locator('.app-mail-filters-page__readonly');
  await expect(readOnly).toHaveAttribute('role', 'status');
  await expect(readOnly).toContainText(
    'Tienes acceso de solo lectura a los filtros de correo.',
  );
  await expect(page.getByRole('button', { name: 'Nuevo filtro', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Editar el filtro Facturas' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Eliminar el filtro Facturas' })).toHaveCount(0);
  await expect(page.getByRole('switch')).toHaveCount(0);
  await expect(
    page.getByRole('button', { name: 'Ver vista previa del filtro Facturas' }),
  ).toBeVisible();
  await expect(
    page.locator('a[href="/mantenimiento/filtros/1/ejecuciones"]'),
  ).toBeVisible();
  expect(state.requests.every((request) => request.method === 'GET')).toBe(true);
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('hides the menu entry and redirects to forbidden without mail-filters role', async ({
  page,
  context,
  baseURL,
}) => {
  await setupApi(page, context, baseURL, 'NO_ACCESS');
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await expect(
    page
      .getByRole('navigation', { name: 'Menú principal' })
      .locator('a[href="/mantenimiento/filtros"]'),
  ).toHaveCount(0);

  await page.goto('/mantenimiento/filtros');
  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByRole('heading', { name: 'Acceso denegado', exact: true })).toBeVisible();
});

test('navigates to not-found when the filters API returns 404', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.forcedError = {
    method: 'GET',
    pathPattern: /^\/api\/v1\/mail-filters$/,
    status: 404,
    code: 'RESOURCE_NOT_FOUND',
  };

  await page.goto('/mantenimiento/filtros');
  await expect(page).toHaveURL(/\/not-found$/);
  await expect(
    page.getByRole('heading', { name: 'Página no encontrada', exact: true }),
  ).toBeVisible();
  await expectNoHorizontalOverflow(page);
});
