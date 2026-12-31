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

const CSRF_TOKEN = 'e2e-mail-filters-executions-xsrf-token';
const FILTER_ID = 7;
const LONG_ERROR =
  'Fallo completo al archivar la factura: ' +
  'el servidor SMTP rechazó la entrega tras varios reintentos. '.repeat(6) +
  'FIN_ERROR_102';

type MockRole = 'ADMIN' | 'READER' | 'NO_ACCESS';

type ExecutionStatus = 'PENDING' | 'PROCESSED' | 'ERROR' | 'FAILED';

interface MockFilter {
  id: number;
  name: string;
  description: string;
  accountId: number;
  groupId: number;
  criteria: Record<string, unknown>;
  processorCode: string;
  periodicityMinutes: number;
  active: boolean;
  createdAt: string;
  version: number;
}

interface MockExecution {
  messageId: number;
  filterId: number;
  status: ExecutionStatus;
  attempts: number;
  subject: string | null;
  sender: string | null;
  lastError: string | null;
  receivedAt: string | null;
  processedAt: string | null;
  lastAttemptAt: string | null;
  nextAttemptAt: string | null;
}

interface MockRun {
  id: number;
  filterId: number;
  trigger: 'SCHEDULED' | 'MANUAL' | null;
  result: 'SUCCESS' | 'PARTIAL' | 'FAILED' | null;
  processedCount: number;
  errorCount: number;
  actorId: number | null;
  startedAt: string | null;
  finishedAt: string | null;
}

interface MockSummary {
  lastRunAt: string | null;
  running: boolean;
  pending: number;
  processed: number;
  error: number;
  failed: number;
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
  summary: MockSummary;
  executions: MockExecution[];
  runs: MockRun[];
  requests: RecordedRequest[];
  forcedError: ForcedError | null;
}

const FILTER: MockFilter = {
  id: FILTER_ID,
  name: 'Facturas',
  description: 'Facturas recibidas',
  accountId: 1,
  groupId: 2,
  criteria: { subject: { mode: 'CONTAINS', value: 'factura' } },
  processorCode: 'NOOP',
  hasProcessorPassword: false,
  periodicityMinutes: 60,
  active: true,
  createdAt: '2026-01-01T09:00:00Z',
  version: 3,
};

function initialExecutions(): MockExecution[] {
  return [
    {
      messageId: 101,
      filterId: FILTER_ID,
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
    {
      messageId: 102,
      filterId: FILTER_ID,
      status: 'ERROR',
      attempts: 3,
      subject: 'Factura 102',
      sender: 'errores@example.com',
      lastError: LONG_ERROR,
      receivedAt: '2026-12-27T08:05:00Z',
      processedAt: null,
      lastAttemptAt: '2026-12-27T08:06:00Z',
      nextAttemptAt: '2026-12-28T10:00:00Z',
    },
    {
      messageId: 103,
      filterId: FILTER_ID,
      status: 'FAILED',
      attempts: 5,
      subject: 'Factura 103',
      sender: 'fallos@example.com',
      lastError: 'Error definitivo 103',
      receivedAt: '2026-12-27T08:10:00Z',
      processedAt: null,
      lastAttemptAt: '2026-12-27T08:11:00Z',
      nextAttemptAt: null,
    },
    {
      messageId: 104,
      filterId: FILTER_ID,
      status: 'PENDING',
      attempts: 0,
      subject: 'Factura 104',
      sender: 'pendientes@example.com',
      lastError: null,
      receivedAt: null,
      processedAt: null,
      lastAttemptAt: null,
      nextAttemptAt: '2026-12-28T11:00:00Z',
    },
  ];
}

function initialRuns(): MockRun[] {
  return [
    {
      id: 50,
      filterId: FILTER_ID,
      trigger: 'MANUAL',
      result: 'SUCCESS',
      processedCount: 12,
      errorCount: 1,
      actorId: 3,
      startedAt: '2026-12-27T09:00:00Z',
      finishedAt: '2026-12-27T09:01:00Z',
    },
    {
      id: 51,
      filterId: FILTER_ID,
      trigger: 'SCHEDULED',
      result: null,
      processedCount: 0,
      errorCount: 0,
      actorId: null,
      startedAt: '2026-12-27T10:00:00Z',
      finishedAt: null,
    },
    {
      id: 52,
      filterId: FILTER_ID,
      trigger: 'SCHEDULED',
      result: 'PARTIAL',
      processedCount: 5,
      errorCount: 2,
      actorId: null,
      startedAt: '2026-12-26T10:00:00Z',
      finishedAt: '2026-12-26T10:05:00Z',
    },
  ];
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

function errorPayload(status: number, code: string, path: string): Record<string, unknown> {
  return {
    timestamp: '2026-12-28T10:00:00Z',
    status,
    code,
    message: code,
    path,
  };
}

function filterResponse(): Record<string, unknown> {
  return { ...FILTER };
}

function executionResponse(execution: MockExecution): Record<string, unknown> {
  return { ...execution };
}

function runResponse(run: MockRun): Record<string, unknown> {
  return { ...run };
}

function summaryResponse(summary: MockSummary): Record<string, unknown> {
  return { ...summary };
}

function pagePayload<T>(
  items: readonly T[],
  page: number,
  size: number,
): Record<string, unknown> {
  const start = page * size;
  return {
    content: items.slice(start, start + size),
    page,
    size,
    totalElements: items.length,
    totalPages: size > 0 ? Math.ceil(items.length / size) : 0,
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
    summary: {
      lastRunAt: '2026-12-27T09:00:00Z',
      running: false,
      pending: 1,
      processed: 2,
      error: 1,
      failed: 1,
    },
    executions: initialExecutions(),
    runs: initialRuns(),
    requests: [],
    forcedError: null,
  };

  await page.route('**/api/v1/auth/me', (route) => route.fulfill({ status: 200, json: TEST_USER }));
  await page.route('**/api/v1/me/modules', (route) =>
    route.fulfill({ status: 200, json: ownModules(state.role) }),
  );
  await page.route('**/api/v1/ping', (route) => route.fulfill({ status: 204, body: '' }));
  await page.route('**/api/v1/users/pending-count', (route) =>
    route.fulfill({ status: 200, json: { count: 0 } }),
  );

  const handleRoute = async (route: Route): Promise<void> => {
    const request = route.request();
    const method = request.method();
    const url = new URL(request.url());
    const path = url.pathname;
    const body = method === 'GET' || method === 'DELETE' ? null : parseBody(request.postData());
    state.requests.push({
      method,
      path,
      url: `${path}${url.search}`,
      headers: request.headers(),
      body,
    });

    if (
      state.forcedError !== null &&
      state.forcedError.method === method &&
      state.forcedError.pathPattern.test(path)
    ) {
      const forced = state.forcedError;
      state.forcedError = null;
      if (forced.code === 'FILTER_RUN_IN_PROGRESS') {
        state.summary.running = true;
      }
      await route.fulfill({
        status: forced.status,
        json: errorPayload(forced.status, forced.code, path),
      });
      return;
    }

    if (path === '/api/v1/mail-filters/accounts' && method === 'GET') {
      await route.fulfill({
        status: 200,
        json: [{ id: 1, name: 'Soporte', groupId: 2, groupName: 'Operaciones' }],
      });
      return;
    }

    if (path === '/api/v1/mail-filters' && method === 'GET') {
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      await route.fulfill({
        status: 200,
        json: {
          ...pagePayload([filterResponse()], pageNumber, size),
        },
      });
      return;
    }

    if (path === `/api/v1/mail-filters/${FILTER_ID}` && method === 'GET') {
      await route.fulfill({ status: 200, json: filterResponse() });
      return;
    }

    if (path === `/api/v1/mail-filters/${FILTER_ID}/summary` && method === 'GET') {
      await route.fulfill({ status: 200, json: summaryResponse(state.summary) });
      return;
    }

    if (path === `/api/v1/mail-filters/${FILTER_ID}/executions` && method === 'GET') {
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const status = url.searchParams.get('status');
      const filtered = state.executions.filter(
        (execution) => status === null || execution.status === status,
      );
      await route.fulfill({
        status: 200,
        json: pagePayload(filtered.map(executionResponse), pageNumber, size),
      });
      return;
    }

    if (path === `/api/v1/mail-filters/${FILTER_ID}/runs` && method === 'GET') {
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      await route.fulfill({
        status: 200,
        json: pagePayload(state.runs.map(runResponse), pageNumber, size),
      });
      return;
    }

    if (path === `/api/v1/mail-filters/${FILTER_ID}/run` && method === 'POST') {
      state.summary = {
        ...state.summary,
        running: true,
        lastRunAt: '2026-12-28T10:00:00Z',
      };
      await route.fulfill({
        status: 200,
        json: runResponse({
          id: 90,
          filterId: FILTER_ID,
          trigger: 'MANUAL',
          result: null,
          processedCount: 0,
          errorCount: 0,
          actorId: 3,
          startedAt: '2026-12-28T10:00:00Z',
          finishedAt: null,
        }),
      });
      return;
    }

    if (path === `/api/v1/mail-filters/${FILTER_ID}/reprocess` && method === 'POST') {
      state.summary = {
        ...state.summary,
        running: false,
        lastRunAt: '2026-12-28T10:00:00Z',
      };
      await route.fulfill({
        status: 200,
        json: runResponse({
          id: 91,
          filterId: FILTER_ID,
          trigger: 'MANUAL',
          result: null,
          processedCount: 0,
          errorCount: 0,
          actorId: 3,
          startedAt: '2026-12-28T10:00:00Z',
          finishedAt: null,
        }),
      });
      return;
    }

    const messageMatch = new RegExp(
      `^/api/v1/mail-filters/${FILTER_ID}/executions/(\\d+)/reprocess$`,
    ).exec(path);
    if (messageMatch !== null && method === 'POST') {
      state.summary = {
        ...state.summary,
        running: false,
        lastRunAt: '2026-12-28T10:00:00Z',
      };
      await route.fulfill({
        status: 200,
        json: runResponse({
          id: 92,
          filterId: FILTER_ID,
          trigger: 'MANUAL',
          result: null,
          processedCount: 0,
          errorCount: 0,
          actorId: 3,
          startedAt: '2026-12-28T10:00:00Z',
          finishedAt: null,
        }),
      });
      return;
    }

    await route.fulfill({ status: 404, json: errorPayload(404, 'RESOURCE_NOT_FOUND', path) });
  };

  await page.route(/\/api\/v1\/mail-filters(?:\/|\?|$)/, handleRoute);
  return state;
}

function isMobileProject(testInfo: TestInfo): boolean {
  return testInfo.project.name === 'mobile-chromium';
}

async function openExecutionsFromList(page: Page): Promise<void> {
  await page.goto('/mantenimiento/filtros');
  await expect(page.getByRole('heading', { name: 'Filtros de correo', exact: true })).toBeVisible();
  await page.getByRole('link', { name: 'Ver ejecuciones del filtro Facturas' }).click();
  await expect(page).toHaveURL(/\/mantenimiento\/filtros\/7\/ejecuciones$/);
  await expect(
    page.getByRole('heading', { name: 'Ejecuciones del filtro', exact: true }),
  ).toBeVisible();
}

function dialogByTitle(page: Page, title: string): Locator {
  return page
    .locator('mat-dialog-container')
    .filter({ has: page.getByRole('heading', { name: title, exact: true }) });
}

async function chooseOption(page: Page, select: Locator, optionName: string): Promise<void> {
  await select.click();
  await page.getByRole('option', { name: optionName, exact: true }).click();
  await waitForUiToSettle(page);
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

function requestsFor(state: ApiState, method: string, path: string): RecordedRequest[] {
  return state.requests.filter(
    (request) => request.method === method && request.path === path,
  );
}

test('shows the filter summary, executions by status, full error and accessible layout', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openExecutionsFromList(page);

  const summary = page.locator('.app-filter-executions-page__summary');
  await expect(summary).toContainText('Facturas');
  await expect(summary).toContainText('Cada hora');
  await expect(summary).toContainText('Sin ejecución en curso');
  await expect(page.locator('.app-filter-executions-page__running')).toHaveAttribute(
    'role',
    'status',
  );
  const counters = page.locator('.app-filter-executions-page__counter');
  await expect(counters.filter({ hasText: 'Pendientes' })).toContainText('1');
  await expect(counters.filter({ hasText: 'Procesados' })).toContainText('2');
  await expect(counters.filter({ hasText: 'Con error' })).toContainText('1');
  await expect(counters.filter({ hasText: 'Fallidos' })).toContainText('1');

  if (isMobileProject(testInfo)) {
    await expect(page.locator('table[mat-table]')).toHaveCount(0);
    await expect(page.locator('li.app-filter-executions-page__card').first()).toBeVisible();
  } else {
    await expect(page.locator('table[mat-table]')).toBeVisible();
    await expect(page.locator('li.app-filter-executions-page__card')).toHaveCount(0);
  }

  await expect(page.getByText(LONG_ERROR)).toBeVisible();
  await expect(page.getByText('Factura 102')).toBeVisible();
  await expect(page.getByText('Factura 103')).toBeVisible();
  await expect(page.getByText('Próximo intento').first()).toBeVisible();

  const statusSelect = page.getByRole('combobox', { name: 'Estado', exact: true });
  await chooseOption(page, statusSelect, 'Error');

  await expect(page.getByText('Factura 102')).toBeVisible();
  await expect(page.getByText('Factura 101')).toHaveCount(0);
  const filteredRequest = requestsFor(
    state,
    'GET',
    `/api/v1/mail-filters/${FILTER_ID}/executions`,
  ).at(-1);
  expect(filteredRequest?.url).toContain('status=ERROR');
  expect(filteredRequest?.url).toContain('page=0');

  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
  await expectNoSessionInWebStorage(page);

  await page
    .getByRole('link', { name: 'Volver al listado de filtros de correo' })
    .focus();
  await page.keyboard.press('Tab');
  await expectFocusVisible(page);
});

test('loads the history tab lazily with an empty end date for an in-progress run', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openExecutionsFromList(page);

  expect(requestsFor(state, 'GET', `/api/v1/mail-filters/${FILTER_ID}/runs`)).toHaveLength(0);

  await page.getByRole('tab', { name: 'Histórico' }).click();
  await waitForUiToSettle(page);

  expect(requestsFor(state, 'GET', `/api/v1/mail-filters/${FILTER_ID}/runs`)).toHaveLength(1);
  await expect(page.getByText('Manual').first()).toBeVisible();
  await expect(page.getByText('Programada').first()).toBeVisible();
  await expect(page.getByText('Correcta').first()).toBeVisible();
  await expect(page.getByText('Parcial').first()).toBeVisible();

  const entries = page.locator(
    isMobileProject(testInfo)
      ? 'li.app-filter-executions-page__card'
      : 'table[mat-table] tbody tr',
  );
  const inProgressEntry = entries.filter({ hasText: 'Programada' }).filter({ hasText: '—' });
  await expect(inProgressEntry.first()).toBeVisible();

  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('runs the filter manually with confirmation and shows the in-progress state', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openExecutionsFromList(page);

  const runButton = page.getByRole('button', {
    name: 'Lanzar una ejecución manual del filtro',
  });
  await expect(runButton).toBeEnabled();

  await runButton.click();
  let dialog = dialogByTitle(page, 'Ejecutar filtro');
  await expect(dialog).toBeVisible();
  await expect(dialog).toContainText(
    'Se pondrá en marcha una ejecución manual del filtro, aunque esté inactivo.',
  );
  await dialog.getByRole('button', { name: 'Cancelar', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  expect(requestsFor(state, 'POST', `/api/v1/mail-filters/${FILTER_ID}/run`)).toHaveLength(0);

  await runButton.click();
  dialog = dialogByTitle(page, 'Ejecutar filtro');
  await dialog.getByRole('button', { name: 'Ejecutar ahora', exact: true }).click();
  await expect(dialog).toHaveCount(0);

  await expect(
    page.locator('mat-snack-bar-container').filter({ hasText: 'Ejecución manual puesta en marcha.' }),
  ).toBeVisible();
  const posts = requestsFor(state, 'POST', `/api/v1/mail-filters/${FILTER_ID}/run`);
  expect(posts).toHaveLength(1);
  expect(posts[0]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);

  await expect(page.locator('.app-filter-executions-page__running')).toContainText(
    'Ejecución en curso',
  );
  await expect(page.locator('.app-filter-executions-page__running-note')).toContainText(
    'Hay una ejecución en curso.',
  );
  await expect(runButton).toBeDisabled();
  await expect(
    page.getByRole('button', { name: 'Reprocesar todos los correos del filtro' }),
  ).toBeDisabled();
});

test('shows FILTER_RUN_IN_PROGRESS and refreshes the summary on conflict', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openExecutionsFromList(page);
  state.forcedError = {
    method: 'POST',
    pathPattern: new RegExp(`^/api/v1/mail-filters/${FILTER_ID}/run$`),
    status: 409,
    code: 'FILTER_RUN_IN_PROGRESS',
  };

  await page
    .getByRole('button', { name: 'Lanzar una ejecución manual del filtro' })
    .click();
  const dialog = dialogByTitle(page, 'Ejecutar filtro');
  await dialog.getByRole('button', { name: 'Ejecutar ahora', exact: true }).click();
  await expect(dialog).toHaveCount(0);

  await expect(
    page
      .locator('mat-snack-bar-container')
      .filter({
        hasText: 'Ya hay una ejecución en curso para este filtro. Espera a que termine.',
      }),
  ).toBeVisible();
  await expect(
    page.locator('mat-snack-bar-container').filter({ hasText: 'Ejecución manual puesta en marcha.' }),
  ).toHaveCount(0);
  await expect(page.locator('.app-filter-executions-page__running')).toContainText(
    'Ejecución en curso',
  );
  await expect(
    page.getByRole('button', { name: 'Lanzar una ejecución manual del filtro' }),
  ).toBeDisabled();
});

test('reprocesses errors and all emails with scope confirmations and CSRF', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openExecutionsFromList(page);

  await page
    .getByRole('button', { name: 'Reprocesar los correos en estado de error del filtro' })
    .click();
  let dialog = dialogByTitle(page, 'Reprocesar errores');
  await expect(dialog).toContainText(
    'Se reprocesarán los correos en estado ERROR o FAILED del filtro.',
  );
  await dialog.getByRole('button', { name: 'Reprocesar errores', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  await expect(
    page.locator('mat-snack-bar-container').filter({ hasText: 'Reproceso puesto en marcha.' }),
  ).toBeVisible();
  const errorPost = requestsFor(state, 'POST', `/api/v1/mail-filters/${FILTER_ID}/reprocess`)[0];
  expect(errorPost?.url).toContain('all=false');
  expect(errorPost?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);

  await waitForUiToSettle(page);
  await page.getByRole('button', { name: 'Reprocesar todos los correos del filtro' }).click();
  dialog = dialogByTitle(page, 'Reprocesar todos');
  await expect(dialog).toContainText(
    'Se reprocesarán todos los correos del filtro, incluidos los ya procesados y pendientes.',
  );
  await dialog.getByRole('button', { name: 'Reprocesar todos', exact: true }).click();
  await expect(dialog).toHaveCount(0);
  await expect(
    page
      .locator('mat-snack-bar-container')
      .filter({ hasText: 'Reproceso total puesto en marcha.' }),
  ).toBeVisible();
  const allPost = requestsFor(state, 'POST', `/api/v1/mail-filters/${FILTER_ID}/reprocess`)[1];
  expect(allPost?.url).toContain('all=true');
  expect(allPost?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
});

test('reprocesses a single error email from its row with a targeted confirmation', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openExecutionsFromList(page);

  await page.getByRole('button', { name: 'Reprocesar el correo Factura 102' }).click();
  const dialog = dialogByTitle(page, 'Reprocesar correo');
  await expect(dialog).toContainText('Se reprocesará solo el correo «Factura 102» en este filtro.');
  await dialog.getByRole('button', { name: 'Reprocesar correo', exact: true }).click();
  await expect(dialog).toHaveCount(0);

  await expect(
    page
      .locator('mat-snack-bar-container')
      .filter({ hasText: 'Reproceso del correo puesto en marcha.' }),
  ).toBeVisible();
  const posts = requestsFor(
    state,
    'POST',
    `/api/v1/mail-filters/${FILTER_ID}/executions/102/reprocess`,
  );
  expect(posts).toHaveLength(1);
  expect(posts[0]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
});

test('READER sees a read-only view without write actions and only GET requests', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'READER');
  await openExecutionsFromList(page);

  const readOnly = page.locator('.app-filter-executions-page__readonly');
  await expect(readOnly).toHaveAttribute('role', 'status');
  await expect(readOnly).toContainText(
    'Tienes acceso de solo lectura a las ejecuciones del filtro.',
  );
  await expect(
    page.getByRole('button', { name: 'Lanzar una ejecución manual del filtro' }),
  ).toHaveCount(0);
  await expect(
    page.getByRole('button', { name: 'Reprocesar los correos en estado de error del filtro' }),
  ).toHaveCount(0);
  await expect(
    page.getByRole('button', { name: 'Reprocesar todos los correos del filtro' }),
  ).toHaveCount(0);
  await expect(page.getByRole('button', { name: /Reprocesar el correo/ })).toHaveCount(0);
  await expect(
    page.getByRole('button', { name: 'Refrescar resumen y listado' }),
  ).toBeVisible();
  await expect(
    page.getByRole('switch', { name: 'Actualizar automáticamente' }),
  ).toBeVisible();

  expect(state.requests.every((request) => request.method === 'GET')).toBe(true);
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('hides the route from users without mail-filters role and redirects to forbidden', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'NO_ACCESS');
  await page.goto('/mantenimiento/filtros/7/ejecuciones');

  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByRole('heading', { name: 'Acceso denegado', exact: true })).toBeVisible();
  expect(state.requests.some((request) => request.path.startsWith('/api/v1/mail-filters'))).toBe(
    false,
  );
});

test('navigates to not-found when the filter executions API returns 404', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.forcedError = {
    method: 'GET',
    pathPattern: new RegExp(`^/api/v1/mail-filters/${FILTER_ID}$`),
    status: 404,
    code: 'RESOURCE_NOT_FOUND',
  };

  await page.goto('/mantenimiento/filtros/7/ejecuciones');

  await expect(page).toHaveURL(/\/not-found$/);
  await expect(
    page.getByRole('heading', { name: 'Página no encontrada', exact: true }),
  ).toBeVisible();
  await expectNoHorizontalOverflow(page);
});
