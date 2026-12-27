import AxeBuilder from '@axe-core/playwright';
import {
  expect,
  test,
  type Locator,
  type Page,
  type Route,
  type TestInfo,
} from '@playwright/test';

import {
  ACTIVE_MODULES,
  TEST_USER,
  expectNoHorizontalOverflow,
  expectNoSessionInWebStorage,
} from './fixtures';

interface AccessLogRow {
  id: number;
  occurredAt: string;
  email: string | null;
  type: string;
  ip: string | null;
  userAgent: string | null;
}

interface AuditLogRow {
  id: number;
  occurredAt: string;
  actorId: number | null;
  action: string;
  entityType: string | null;
  entityId: number | null;
  previousValue: Record<string, unknown> | null;
  newValue: Record<string, unknown> | null;
}

interface RecordedRequest {
  method: string;
  url: string;
  pathname: string;
  searchParams: URLSearchParams;
}

interface LogsApiState {
  accessRows: AccessLogRow[];
  auditRows: AuditLogRow[];
  accessTotal: number | undefined;
  auditTotal: number | undefined;
  accessStatus: number | undefined;
  auditStatus: number | undefined;
  requests: RecordedRequest[];
}

interface SetupOptions {
  accessLogsRole?: 'READER' | 'NO_ACCESS';
  accessStatus?: number;
  auditStatus?: number;
  accessTotal?: number;
  auditTotal?: number;
}

const LONG_USER_AGENT =
  'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) ' +
  'Chrome/131.0.0.0 Safari/537.36 ' +
  'LongAgentSegment/'.concat('x'.repeat(90));

const ACCESS_DATE_TIME_FORMAT = {
  dateStyle: 'medium',
  timeStyle: 'medium',
} as const;

function createAccessRows(): AccessLogRow[] {
  return [
    {
      id: 3,
      occurredAt: '2026-02-10T14:45:30Z',
      email: 'nuevo@example.com',
      type: 'LOGIN_OK',
      ip: '203.0.113.10',
      userAgent: LONG_USER_AGENT,
    },
    {
      id: 2,
      occurredAt: '2026-02-09T08:15:00Z',
      email: 'ana.perez@example.com',
      type: 'LOGIN_FAILED',
      ip: '198.51.100.7',
      userAgent: 'EdgeAgent/1.0',
    },
    {
      id: 1,
      occurredAt: '2026-02-08T22:05:00Z',
      email: 'tercero@example.com',
      type: 'LOGOUT',
      ip: null,
      userAgent: null,
    },
  ];
}

function createAuditRows(): AuditLogRow[] {
  return [
    {
      id: 40,
      occurredAt: '2026-02-11T10:00:00Z',
      actorId: 7,
      action: 'MAIL_FILTER_RUN_MANUAL',
      entityType: 'MAIL_FILTER',
      entityId: 42,
      previousValue: null,
      newValue: null,
    },
    {
      id: 39,
      occurredAt: '2026-02-10T09:30:00Z',
      actorId: 1,
      action: 'USER_UPDATED',
      entityType: 'USER',
      entityId: 5,
      previousValue: { status: 'PENDING', firstName: 'Ana', groupId: 1 },
      newValue: {
        status: 'APPROVED',
        firstName: 'Ana',
        groupId: 1,
        approvedAt: '2026-02-10T09:30:00Z',
      },
    },
    {
      id: 38,
      occurredAt: '2026-02-09T12:00:00Z',
      actorId: 2,
      action: 'MAIL_ACCOUNT_CONNECTED',
      entityType: 'MAIL_ACCOUNT',
      entityId: 9,
      previousValue: null,
      newValue: null,
    },
    {
      id: 37,
      occurredAt: '2026-02-08T18:00:00Z',
      actorId: 3,
      action: 'FUTURE_ACTION',
      entityType: 'USER',
      entityId: 11,
      previousValue: { longField: 'a'.repeat(140) },
      newValue: { longField: 'b'.repeat(140) },
    },
  ];
}

function isMobile(testInfo: TestInfo): boolean {
  return testInfo.project.name === 'mobile-chromium';
}

function normalizeText(text: string): string {
  return text.replace(/\s+/g, ' ').trim();
}

function formatSpanishDateTime(iso: string): string {
  return normalizeText(
    new Intl.DateTimeFormat('es-ES', ACCESS_DATE_TIME_FORMAT).format(new Date(iso)),
  );
}

function parseIntegerParam(value: string | null, fallback: number): number {
  if (value === null) {
    return fallback;
  }
  const parsed = Number(value);
  return Number.isSafeInteger(parsed) ? parsed : fallback;
}

function buildPageResponse<T>(
  rows: readonly T[],
  requestedTotal: number | undefined,
  params: URLSearchParams,
): {
  content: readonly T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
} {
  const page = parseIntegerParam(params.get('page'), 0);
  const size = parseIntegerParam(params.get('size'), 20);
  const totalElements = requestedTotal ?? rows.length;
  return {
    content: rows,
    page,
    size,
    totalElements,
    totalPages: size > 0 ? Math.ceil(totalElements / size) : 0,
  };
}

function errorPayload(status: number): { code: string; message: string } {
  return status === 404
    ? { code: 'RESOURCE_NOT_FOUND', message: 'Recurso no encontrado' }
    : { code: 'SERVER_ERROR', message: 'Error interno' };
}

async function setupLogsApi(page: Page, options: SetupOptions = {}): Promise<LogsApiState> {
  const state: LogsApiState = {
    accessRows: createAccessRows(),
    auditRows: createAuditRows(),
    accessTotal: options.accessTotal,
    auditTotal: options.auditTotal,
    accessStatus: options.accessStatus,
    auditStatus: options.auditStatus,
    requests: [],
  };

  page.on('request', (request) => {
    const url = new URL(request.url());
    if (url.pathname.startsWith('/api/v1/')) {
      state.requests.push({
        method: request.method(),
        url: request.url(),
        pathname: url.pathname,
        searchParams: url.searchParams,
      });
    }
  });

  const modules =
    options.accessLogsRole === 'NO_ACCESS'
      ? ACTIVE_MODULES.map((module) =>
          module.code === 'access-logs' ? { ...module, role: 'NO_ACCESS' } : module,
        )
      : ACTIVE_MODULES;

  await page.route(/\/api\/v1\/auth\/me$/, (route) =>
    route.fulfill({ status: 200, json: TEST_USER }),
  );
  await page.route(/\/api\/v1\/me\/modules$/, (route) =>
    route.fulfill({ status: 200, json: modules }),
  );
  await page.route(/\/api\/v1\/users\/pending-count$/, (route) =>
    route.fulfill({ status: 200, json: { count: 0 } }),
  );

  await page.route(/\/api\/v1\/access-logs(?:\?.*)?$/, (route) =>
    fulfillLogs(route, state, 'access'),
  );
  await page.route(/\/api\/v1\/audit-logs(?:\?.*)?$/, (route) =>
    fulfillLogs(route, state, 'audit'),
  );

  return state;
}

async function fulfillLogs(route: Route, state: LogsApiState, kind: 'access' | 'audit'): Promise<void> {
  const status = kind === 'access' ? state.accessStatus : state.auditStatus;
  if (status !== undefined) {
    await route.fulfill({ status, json: errorPayload(status) });
    return;
  }
  const params = new URL(route.request().url()).searchParams;
  const response =
    kind === 'access'
      ? buildPageResponse(state.accessRows, state.accessTotal, params)
      : buildPageResponse(state.auditRows, state.auditTotal, params);
  await route.fulfill({ status: 200, json: response });
}

function queryParam(page: Page, name: string): string | null {
  return new URL(page.url()).searchParams.get(name);
}

async function chooseOption(page: Page, select: Locator, optionName: string): Promise<void> {
  await select.focus();
  await page.keyboard.press('Enter');
  await page.getByRole('option', { name: optionName, exact: true }).click();
}

function requestsFor(state: LogsApiState, pathname: string): RecordedRequest[] {
  return state.requests.filter((request) => request.pathname === pathname);
}

function lastRequest(state: LogsApiState, pathname: string): RecordedRequest {
  const requests = requestsFor(state, pathname);
  const last = requests[requests.length - 1];
  if (last === undefined) {
    throw new Error(`No request recorded for ${pathname}`);
  }
  return last;
}

function expectRequestParams(request: RecordedRequest, expected: Record<string, string>): void {
  for (const [name, value] of Object.entries(expected)) {
    expect(request.searchParams.get(name), `${name} in ${request.url}`).toBe(value);
  }
}

async function expectReadOnly(state: LogsApiState): Promise<void> {
  const apiRequests = state.requests.filter((request) =>
    request.pathname.startsWith('/api/v1/'),
  );
  expect(apiRequests.length).toBeGreaterThan(0);
  expect(
    apiRequests
      .filter((request) => request.method !== 'GET')
      .map((request) => `${request.method} ${request.url}`),
  ).toEqual([]);
}

async function expectNoBlockingAxe(page: Page): Promise<void> {
  const results = await new AxeBuilder({ page }).analyze();
  const blocking = results.violations.filter(
    (violation) => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(
    blocking.map(
      (violation) =>
        `${violation.id}: ${violation.nodes.map((node) => node.target.join(' ')).join(' | ')}`,
    ),
  ).toEqual([]);
}

async function openFromMenu(page: Page, testInfo: TestInfo): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio', exact: true })).toBeVisible();
  if (isMobile(testInfo)) {
    await page.getByRole('button', { name: 'Abrir menú' }).click();
  }
  const navigation = page.getByRole('navigation', { name: 'Menú principal' });
  await expect(navigation).toBeVisible();
  await navigation.getByRole('link', { name: 'Registros', exact: true }).click();
  await expect(page).toHaveURL(/\/mantenimiento\/registros$/);
  await expect(page.getByRole('heading', { name: 'Registros', exact: true })).toBeVisible();
}

async function gotoLogs(page: Page, path = '/mantenimiento/registros'): Promise<void> {
  await page.goto(path);
  await expect(page.getByRole('heading', { name: 'Registros', exact: true })).toBeVisible();
}

async function expectAccessList(page: Page, testInfo: TestInfo): Promise<void> {
  if (isMobile(testInfo)) {
    await expect(page.getByRole('list', { name: 'Eventos de acceso' })).toBeVisible();
  } else {
    await expect(
      page.getByRole('table', { name: 'Lista de eventos de acceso' }),
    ).toBeVisible();
  }
}

async function expectAuditList(page: Page, testInfo: TestInfo): Promise<void> {
  if (isMobile(testInfo)) {
    await expect(page.getByRole('list', { name: 'Registros de auditoría' })).toBeVisible();
  } else {
    await expect(
      page.getByRole('table', { name: 'Lista de registros de auditoría' }),
    ).toBeVisible();
  }
}

function accessRowLocator(page: Page, testInfo: TestInfo) {
  return isMobile(testInfo)
    ? page.getByRole('list', { name: 'Eventos de acceso' }).locator('li.app-logs-page__card')
    : page
        .getByRole('table', { name: 'Lista de eventos de acceso' })
        .locator('tbody tr');
}

function auditRowLocator(page: Page, testInfo: TestInfo) {
  return isMobile(testInfo)
    ? page
        .getByRole('list', { name: 'Registros de auditoría' })
        .locator('li.app-logs-page__card')
    : page
        .getByRole('table', { name: 'Lista de registros de auditoría' })
        .locator('tbody tr');
}

async function ensureFiltersOpen(page: Page, testInfo: TestInfo): Promise<void> {
  if (!isMobile(testInfo)) {
    await expect(page.getByRole('form', { name: 'Filtros de registros' })).toBeVisible();
    return;
  }
  const form = page.getByRole('form', { name: 'Filtros de registros' });
  if (await form.isVisible().catch(() => false)) {
    return;
  }
  const toggle = page.getByRole('button', { name: 'Filtros', exact: true });
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'true');
  await expect(form).toBeVisible();
}

function localMinuteToIso(value: string, endOfMinute: boolean): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})$/.exec(value);
  if (match === null) {
    throw new Error(`Invalid local minute: ${value}`);
  }
  const [, year, month, day, hour, minute] = match;
  const date = new Date(
    Number(year),
    Number(month) - 1,
    Number(day),
    Number(hour),
    Number(minute),
    endOfMinute ? 59 : 0,
    endOfMinute ? 999 : 0,
  );
  return date.toISOString();
}

test('navigates from the menu to Registros and shows the access list in descending order', async ({
  page,
}, testInfo) => {
  const state = await setupLogsApi(page);
  await openFromMenu(page, testInfo);

  await expect(
    page.getByText('Consulta de solo lectura del registro de accesos y de auditoría.'),
  ).toBeVisible();
  await expect(page.getByRole('tab', { name: 'Accesos' })).toHaveAttribute(
    'aria-selected',
    'true',
  );
  await expect(page.getByRole('tab', { name: 'Auditoría' })).toBeVisible();
  await expect(page.locator('main')).not.toContainText('logs.');

  await expectAccessList(page, testInfo);

  const rows = accessRowLocator(page, testInfo);
  await expect(rows).toHaveCount(3);
  const rendered = (await rows.allInnerTexts()).map(normalizeText);

  expect(rendered[0]).toContain(formatSpanishDateTime('2026-02-10T14:45:30Z'));
  expect(rendered[0]).toContain('nuevo@example.com');
  expect(rendered[0]).toContain('Inicio de sesión correcto');
  expect(rendered[0]).not.toContain('LOGIN_OK');
  expect(rendered[0]).toContain('203.0.113.10');
  expect(rendered[0]).toContain(LONG_USER_AGENT);

  expect(rendered[1]).toContain(formatSpanishDateTime('2026-02-09T08:15:00Z'));
  expect(rendered[1]).toContain('ana.perez@example.com');
  expect(rendered[1]).toContain('Inicio de sesión fallido');
  expect(rendered[1]).toContain('198.51.100.7');
  expect(rendered[1]).toContain('EdgeAgent/1.0');

  expect(rendered[2]).toContain('tercero@example.com');
  expect(rendered[2]).toContain('Cierre de sesión');
  expect(rendered[2]).toContain('—');

  expect(rendered.findIndex((text) => text.includes('nuevo@example.com'))).toBeLessThan(
    rendered.findIndex((text) => text.includes('ana.perez@example.com')),
  );
  expect(rendered.findIndex((text) => text.includes('ana.perez@example.com'))).toBeLessThan(
    rendered.findIndex((text) => text.includes('tercero@example.com')),
  );

  if (isMobile(testInfo)) {
    for (const label of [
      'Fecha y hora',
      'Correo electrónico',
      'Tipo de evento',
      'IP',
      'Agente de usuario',
    ]) {
      expect(rendered[0]).toContain(label);
    }
  } else {
    const table = page.getByRole('table', { name: 'Lista de eventos de acceso' });
    for (const header of [
      'Fecha y hora',
      'Correo electrónico',
      'Tipo de evento',
      'IP',
      'Agente de usuario',
    ]) {
      await expect(
        table.getByRole('columnheader', { name: header, exact: true }),
      ).toBeVisible();
    }
  }

  const initialRequest = lastRequest(state, '/api/v1/access-logs');
  expect(initialRequest.method).toBe('GET');
  expectRequestParams(initialRequest, { page: '0', size: '20' });
  expect(initialRequest.searchParams.has('type')).toBe(false);
  expect(initialRequest.searchParams.has('userId')).toBe(false);

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
  await expectNoBlockingAxe(page);
});

test('shows audit logs with translated mail actions, entity data and neutral unknown codes', async ({
  page,
}, testInfo) => {
  const state = await setupLogsApi(page);
  await gotoLogs(page);
  await expectAccessList(page, testInfo);

  await page.getByRole('tab', { name: 'Auditoría' }).click();
  await expect.poll(() => queryParam(page, 'tab')).toBe('audit');
  await expectAuditList(page, testInfo);

  const rows = auditRowLocator(page, testInfo);
  await expect(rows).toHaveCount(4);
  const rendered = (await rows.allInnerTexts()).map(normalizeText);

  expect(rendered[0]).toMatch(/\b7\b/);
  expect(rendered[0]).toContain(
    'Lanzar una ejecución manual de un filtro de correo',
  );
  expect(rendered[0]).toContain('Filtro de correo');
  expect(rendered[0]).toMatch(/\b42\b/);

  expect(rendered[1]).toContain('Editar datos del usuario');
  expect(rendered[1]).toContain('Usuario');
  expect(rendered[1]).toMatch(/\b5\b/);

  expect(rendered[2]).toContain('Conectar o reconectar la cuenta por OAuth2');
  expect(rendered[2]).toContain('Cuenta de correo');
  expect(rendered[2]).toMatch(/\b9\b/);

  expect(rendered[3]).toContain('FUTURE_ACTION');
  expect(rendered[3]).not.toContain('logs.');

  const unknown = page.locator('.app-logs-page__unknown-action');
  await expect(unknown).toHaveText('FUTURE_ACTION');
  await expect(unknown).toHaveAttribute(
    'aria-label',
    'Acción no catalogada: FUTURE_ACTION',
  );
  await expect(unknown).toHaveCSS('border-style', 'solid');

  await expect(
    page.getByRole('button', {
      name: 'Ver detalle de la acción Lanzar una ejecución manual de un filtro de correo',
    }),
  ).toBeVisible();
  await expect(
    page.getByRole('button', { name: 'Ver detalle de la acción FUTURE_ACTION' }),
  ).toBeVisible();

  const auditRequest = lastRequest(state, '/api/v1/audit-logs');
  expect(auditRequest.method).toBe('GET');
  expectRequestParams(auditRequest, { page: '0', size: '20' });
  expect(auditRequest.searchParams.has('action')).toBe(false);

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
  await expectNoBlockingAxe(page);
});

test('validates access filters and restores them from the URL on reload', async ({
  page,
}, testInfo) => {
  const state = await setupLogsApi(page);
  await gotoLogs(page);
  await expectAccessList(page, testInfo);
  await ensureFiltersOpen(page, testInfo);

  const form = page.getByRole('form', { name: 'Filtros de registros' });
  const userId = form.getByLabel('ID de usuario');
  const typeSelect = form.getByRole('combobox', { name: 'Tipo de evento' });
  const from = form.getByLabel('Desde');
  const to = form.getByLabel('Hasta');
  const apply = form.getByRole('button', { name: 'Aplicar' });

  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(1);

  await userId.fill('0');
  await apply.click();
  await expect(
    form.getByText('Introduce un ID de usuario entero mayor o igual que 1.'),
  ).toBeVisible();
  expect(queryParam(page, 'userId')).toBeNull();
  expect(requestsFor(state, '/api/v1/access-logs').length).toBe(1);

  await userId.fill('3');
  await chooseOption(page, typeSelect, 'Inicio de sesión correcto');
  await from.fill('2026-02-10T10:00');
  await to.fill('2026-02-09T10:00');
  await apply.click();
  await expect(
    form.getByText('La fecha de inicio no puede ser posterior a la fecha de fin.'),
  ).toBeVisible();
  expect(queryParam(page, 'from')).toBeNull();
  expect(requestsFor(state, '/api/v1/access-logs').length).toBe(1);

  await from.fill('2026-02-09T10:00');
  await to.fill('2026-02-10T10:00');
  await apply.click();

  const expectedFrom = localMinuteToIso('2026-02-09T10:00', false);
  const expectedTo = localMinuteToIso('2026-02-10T10:00', true);

  await expect.poll(() => queryParam(page, 'userId')).toBe('3');
  expect(queryParam(page, 'type')).toBe('LOGIN_OK');
  expect(queryParam(page, 'from')).toBe(expectedFrom);
  expect(queryParam(page, 'to')).toBe(expectedTo);
  expect(queryParam(page, 'page')).toBeNull();
  expect(queryParam(page, 'size')).toBeNull();

  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(2);
  const filteredRequest = lastRequest(state, '/api/v1/access-logs');
  expect(filteredRequest.method).toBe('GET');
  expectRequestParams(filteredRequest, {
    userId: '3',
    type: 'LOGIN_OK',
    from: expectedFrom,
    to: expectedTo,
    page: '0',
    size: '20',
  });

  await page.reload();
  await expectAccessList(page, testInfo);
  await ensureFiltersOpen(page, testInfo);

  const reloadedForm = page.getByRole('form', { name: 'Filtros de registros' });
  await expect(reloadedForm.getByLabel('ID de usuario')).toHaveValue('3');
  await expect(
    reloadedForm.getByRole('combobox', { name: 'Tipo de evento' }),
  ).toContainText('Inicio de sesión correcto');
  await expect(reloadedForm.getByLabel('Desde')).toHaveValue('2026-02-09T10:00');
  await expect(reloadedForm.getByLabel('Hasta')).toHaveValue('2026-02-10T10:00');

  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(3);
  const reloadedRequest = lastRequest(state, '/api/v1/access-logs');
  expectRequestParams(reloadedRequest, {
    userId: '3',
    type: 'LOGIN_OK',
    from: expectedFrom,
    to: expectedTo,
    page: '0',
    size: '20',
  });

  await reloadedForm.getByRole('button', { name: 'Limpiar' }).click();
  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(4);
  await expect.poll(() => queryParam(page, 'userId')).toBeNull();
  expect(queryParam(page, 'type')).toBeNull();
  expect(queryParam(page, 'from')).toBeNull();
  expect(queryParam(page, 'to')).toBeNull();
  expect(queryParam(page, 'page')).toBeNull();
  expect(queryParam(page, 'size')).toBeNull();
  await expect(reloadedForm.getByLabel('ID de usuario')).toHaveValue('');
  await expect(reloadedForm.getByLabel('Desde')).toHaveValue('');
  await expect(reloadedForm.getByLabel('Hasta')).toHaveValue('');
  const clearedRequest = lastRequest(state, '/api/v1/access-logs');
  expectRequestParams(clearedRequest, { page: '0', size: '20' });

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
});

test('filters audit logs by action and restores known and unknown actions from the URL', async ({
  page,
}, testInfo) => {
  const state = await setupLogsApi(page);
  await gotoLogs(page, '/mantenimiento/registros?tab=audit');
  await expectAuditList(page, testInfo);
  await ensureFiltersOpen(page, testInfo);

  await expect.poll(() => requestsFor(state, '/api/v1/audit-logs').length).toBe(1);

  const form = page.getByRole('form', { name: 'Filtros de registros' });
  const actionSelect = form.getByRole('combobox', { name: 'Acción' });
  await chooseOption(
    page,
    actionSelect,
    'Conectar o reconectar la cuenta por OAuth2',
  );
  await form.getByRole('button', { name: 'Aplicar' }).click();

  await expect.poll(() => queryParam(page, 'action')).toBe('MAIL_ACCOUNT_CONNECTED');
  expect(queryParam(page, 'tab')).toBe('audit');
  await expect.poll(() => requestsFor(state, '/api/v1/audit-logs').length).toBe(2);
  const filteredRequest = lastRequest(state, '/api/v1/audit-logs');
  expect(filteredRequest.method).toBe('GET');
  expectRequestParams(filteredRequest, {
    action: 'MAIL_ACCOUNT_CONNECTED',
    page: '0',
    size: '20',
  });

  await page.reload();
  await expectAuditList(page, testInfo);
  await ensureFiltersOpen(page, testInfo);
  const reloadedForm = page.getByRole('form', { name: 'Filtros de registros' });
  await expect(
    reloadedForm.getByRole('combobox', { name: 'Acción' }),
  ).toContainText('Conectar o reconectar la cuenta por OAuth2');
  await expect.poll(() => requestsFor(state, '/api/v1/audit-logs').length).toBe(3);
  expectRequestParams(lastRequest(state, '/api/v1/audit-logs'), {
    action: 'MAIL_ACCOUNT_CONNECTED',
    page: '0',
    size: '20',
  });

  await gotoLogs(page, '/mantenimiento/registros?tab=audit&action=FUTURE_AUDIT_EVENT');
  await expectAuditList(page, testInfo);
  await ensureFiltersOpen(page, testInfo);
  const unknownForm = page.getByRole('form', { name: 'Filtros de registros' });
  const unknownActionSelect = unknownForm.getByRole('combobox', { name: 'Acción' });
  await expect(unknownActionSelect).toContainText('FUTURE_AUDIT_EVENT');
  await expect.poll(() => requestsFor(state, '/api/v1/audit-logs').length).toBe(4);
  expectRequestParams(lastRequest(state, '/api/v1/audit-logs'), {
    action: 'FUTURE_AUDIT_EVENT',
    page: '0',
    size: '20',
  });

  await unknownActionSelect.focus();
  await page.keyboard.press('Enter');
  await expect(
    page.getByRole('option', { name: 'FUTURE_AUDIT_EVENT', exact: true }),
  ).toBeVisible();
  await page.keyboard.press('Escape');

  await unknownForm.getByRole('button', { name: 'Limpiar' }).click();
  await expect.poll(() => requestsFor(state, '/api/v1/audit-logs').length).toBe(5);
  await expect.poll(() => queryParam(page, 'action')).toBeNull();
  expect(queryParam(page, 'tab')).toBe('audit');
  const clearedRequest = lastRequest(state, '/api/v1/audit-logs');
  expect(clearedRequest.searchParams.has('action')).toBe(false);
  expectRequestParams(clearedRequest, { page: '0', size: '20' });

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
});

test('paginates access logs on the server and keeps page and size in the URL', async ({
  page,
}, testInfo) => {
  const state = await setupLogsApi(page, { accessTotal: 45 });
  await gotoLogs(page);
  await expectAccessList(page, testInfo);

  const paginator = page.locator('mat-paginator').first();
  await expect(paginator).toBeVisible();
  await expect(paginator).toHaveAttribute('aria-label', 'Paginación de registros');

  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(1);
  expectRequestParams(lastRequest(state, '/api/v1/access-logs'), {
    page: '0',
    size: '20',
  });
  expect(queryParam(page, 'page')).toBeNull();
  expect(queryParam(page, 'size')).toBeNull();

  await chooseOption(page, paginator.locator('mat-select'), '10');
  await expect.poll(() => queryParam(page, 'size')).toBe('10');
  expect(queryParam(page, 'page')).toBeNull();
  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(2);
  expectRequestParams(lastRequest(state, '/api/v1/access-logs'), {
    page: '0',
    size: '10',
  });

  await paginator.locator('button.mat-mdc-paginator-navigation-next').click();
  await expect.poll(() => queryParam(page, 'page')).toBe('1');
  expect(queryParam(page, 'size')).toBe('10');
  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(3);
  expectRequestParams(lastRequest(state, '/api/v1/access-logs'), {
    page: '1',
    size: '10',
  });

  await page.reload();
  await expectAccessList(page, testInfo);
  await expect.poll(() => queryParam(page, 'page')).toBe('1');
  expect(queryParam(page, 'size')).toBe('10');
  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(4);
  expectRequestParams(lastRequest(state, '/api/v1/access-logs'), {
    page: '1',
    size: '10',
  });

  const reloadedPaginator = page.locator('mat-paginator').first();
  await chooseOption(page, reloadedPaginator.locator('mat-select'), '20');
  await expect.poll(() => requestsFor(state, '/api/v1/access-logs').length).toBe(5);
  await expect.poll(() => queryParam(page, 'size')).toBeNull();
  expect(queryParam(page, 'page')).toBeNull();
  expectRequestParams(lastRequest(state, '/api/v1/access-logs'), {
    page: '0',
    size: '20',
  });

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
});

test('opens audit detail with previous and new values and highlights changed fields', async ({
  page,
}, testInfo) => {
  const state = await setupLogsApi(page);
  await gotoLogs(page, '/mantenimiento/registros?tab=audit');
  await expectAuditList(page, testInfo);

  await page
    .getByRole('button', { name: 'Ver detalle de la acción Editar datos del usuario' })
    .click();

  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole('heading', { name: 'Detalle de auditoría' })).toBeVisible();
  await expect(dialog).toContainText('Editar datos del usuario');
  await expect(dialog).toContainText('Usuario');

  const changeSelector = isMobile(testInfo)
    ? 'li.app-audit-detail-dialog__block'
    : 'tbody tr';

  if (isMobile(testInfo)) {
    await expect(
      dialog.getByRole('list', { name: 'Cambios de la entrada de auditoría' }),
    ).toBeVisible();
  } else {
    const table = dialog.getByRole('table', {
      name: 'Cambios de la entrada de auditoría',
    });
    await expect(table).toBeVisible();
    for (const header of ['Campo', 'Anterior', 'Nuevo']) {
      await expect(
        table.getByRole('columnheader', { name: header, exact: true }),
      ).toBeVisible();
    }
  }

  const items = dialog.locator(changeSelector);
  await expect(items).toHaveCount(4);

  const statusItem = items.filter({ hasText: 'status' });
  await expect(statusItem).toHaveClass(/changed/);
  await expect(statusItem).toContainText('Modificado');
  await expect(statusItem).toContainText('"PENDING"');
  await expect(statusItem).toContainText('"APPROVED"');
  await expect(statusItem.locator('.app-audit-detail-dialog__change')).toHaveAttribute(
    'aria-label',
    'Cambio: Modificado',
  );

  const addedItem = items.filter({ hasText: 'approvedAt' });
  await expect(addedItem).toHaveClass(/changed/);
  await expect(addedItem).toContainText('Añadido');
  await expect(addedItem).toContainText('—');
  await expect(addedItem).toContainText('2026-02-10T09:30:00Z');

  const unchangedItem = items.filter({ hasText: 'firstName' });
  await expect(unchangedItem).not.toHaveClass(/changed/);
  await expect(unchangedItem).not.toContainText('Modificado');
  await expect(unchangedItem).not.toContainText('Añadido');

  await expectNoBlockingAxe(page);

  await dialog.getByRole('button', { name: 'Cerrar' }).click();
  await expect(dialog).toBeHidden();

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
});

test('uses cards and collapsible filters on mobile without horizontal overflow', async ({
  page,
}, testInfo) => {
  test.skip(!isMobile(testInfo), 'mobile layout only');

  const state = await setupLogsApi(page);
  await gotoLogs(page);
  await expectAccessList(page, testInfo);

  await expect(page.getByRole('table')).toHaveCount(0);
  await expect(page.getByRole('list', { name: 'Eventos de acceso' })).toBeVisible();

  const toggle = page.getByRole('button', { name: 'Filtros', exact: true });
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
  await expect(page.getByRole('form', { name: 'Filtros de registros' })).toHaveCount(0);
  await expectNoHorizontalOverflow(page);

  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'true');
  await expect(page.getByRole('form', { name: 'Filtros de registros' })).toBeVisible();
  await expectNoHorizontalOverflow(page);

  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
  await expect(page.getByRole('form', { name: 'Filtros de registros' })).toHaveCount(0);
  await expectNoHorizontalOverflow(page);

  await page.getByRole('tab', { name: 'Auditoría' }).click();
  await expectAuditList(page, testInfo);
  await expect(page.getByRole('table')).toHaveCount(0);
  await expectNoHorizontalOverflow(page);

  await page
    .getByRole('button', { name: 'Ver detalle de la acción FUTURE_ACTION' })
    .click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await expectNoHorizontalOverflow(page);

  const box = await dialog.boundingBox();
  expect(box).not.toBeNull();
  const viewportWidth = page.viewportSize()?.width ?? 360;
  if (box !== null) {
    expect(box.x).toBeGreaterThanOrEqual(0);
    expect(box.x + box.width).toBeLessThanOrEqual(viewportWidth + 1);
  }

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
});

test('redirects to forbidden when the user has no access-logs role', async ({
  page,
}, testInfo) => {
  const state = await setupLogsApi(page, { accessLogsRole: 'NO_ACCESS' });
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio', exact: true })).toBeVisible();

  if (isMobile(testInfo)) {
    await page.getByRole('button', { name: 'Abrir menú' }).click();
  }
  const navigation = page.getByRole('navigation', { name: 'Menú principal' });
  await expect(navigation).toBeVisible();
  await expect(navigation.getByRole('link', { name: 'Registros', exact: true })).toHaveCount(0);

  await page.goto('/mantenimiento/registros');
  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(
    page.getByRole('heading', { name: 'Acceso denegado', exact: true }),
  ).toBeVisible();

  expect(requestsFor(state, '/api/v1/access-logs')).toEqual([]);
  expect(requestsFor(state, '/api/v1/audit-logs')).toEqual([]);

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
});

test('redirects to not-found when the logs endpoints respond 404', async ({ page }) => {
  const state = await setupLogsApi(page, { accessStatus: 404, auditStatus: 404 });

  await page.goto('/mantenimiento/registros');
  await expect(page).toHaveURL(/\/not-found$/);
  await expect(
    page.getByRole('heading', { name: 'Página no encontrada', exact: true }),
  ).toBeVisible();
  expect(requestsFor(state, '/api/v1/access-logs').length).toBeGreaterThan(0);

  await page.goto('/mantenimiento/registros?tab=audit');
  await expect(page).toHaveURL(/\/not-found$/);
  await expect(
    page.getByRole('heading', { name: 'Página no encontrada', exact: true }),
  ).toBeVisible();
  expect(requestsFor(state, '/api/v1/audit-logs').length).toBeGreaterThan(0);

  await expectReadOnly(state);
  await expectNoSessionInWebStorage(page);
});
