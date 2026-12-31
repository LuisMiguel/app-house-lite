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

type MockRole = 'ADMIN' | 'READER' | 'NO_ACCESS' | 'ANONYMOUS';

interface MockLine {
  id: number;
  lineType: string;
  concept: string;
  quantity: number | null;
  unit: string | null;
  unitPrice: number | null;
  discountPercent: number | null;
  amount: number;
  periodEndDate: string | null;
  sortOrder: number;
}

interface MockInvoice {
  id: number;
  supplierCode: string;
  invoiceType: string;
  invoiceNumber: string;
  issueDate: string;
  billingPeriodStart: string;
  billingPeriodEnd: string;
  totalAmount: number;
  currency: string;
  lines: MockLine[];
}

interface RecordedRequest {
  method: string;
  path: string;
  url: string;
}

interface ForcedError {
  method: string;
  pathPattern: RegExp;
  status: number;
  code: string;
}

interface ApiState {
  role: MockRole;
  invoices: MockInvoice[];
  requests: RecordedRequest[];
  forcedError: ForcedError | null;
  holdList: boolean;
  releaseList: (() => void) | null;
}

const DETAIL_LINES: readonly MockLine[] = [
  {
    id: 1,
    lineType: 'POWER_PEAK',
    concept: 'Potencia punta',
    quantity: 3.45,
    unit: 'kW',
    unitPrice: 2.5,
    discountPercent: null,
    amount: 8.63,
    periodEndDate: '2026-01-31',
    sortOrder: 0,
  },
  {
    id: 2,
    lineType: 'ENERGY_CONSUMPTION',
    concept: 'Energía consumida',
    quantity: 120.5,
    unit: 'kWh',
    unitPrice: 0.15,
    discountPercent: 10,
    amount: 16.27,
    periodEndDate: '2026-01-31',
    sortOrder: 1,
  },
  {
    id: 3,
    lineType: 'SERVICE_METER_RENTAL',
    concept: 'Alquiler de equipos',
    quantity: 30,
    unit: 'días',
    unitPrice: 0.03,
    discountPercent: null,
    amount: 0.81,
    periodEndDate: '2026-01-31',
    sortOrder: 2,
  },
  {
    id: 4,
    lineType: 'SUBTOTAL',
    concept: 'Subtotal',
    quantity: null,
    unit: null,
    unitPrice: null,
    discountPercent: null,
    amount: 89,
    periodEndDate: null,
    sortOrder: 3,
  },
  {
    id: 5,
    lineType: 'VAT',
    concept: 'IVA',
    quantity: null,
    unit: null,
    unitPrice: null,
    discountPercent: null,
    amount: 12,
    periodEndDate: null,
    sortOrder: 4,
  },
  {
    id: 6,
    lineType: 'INVOICE_TOTAL',
    concept: 'Total factura',
    quantity: null,
    unit: null,
    unitPrice: null,
    discountPercent: null,
    amount: 101,
    periodEndDate: null,
    sortOrder: 5,
  },
];

function isoDay(offsetDays: number): string {
  return new Date(Date.UTC(2026, 0, 1 + offsetDays)).toISOString().slice(0, 10);
}

function initialInvoices(): MockInvoice[] {
  return Array.from({ length: 25 }, (_, index) => {
    const id = index + 1;
    return {
      id,
      supplierCode: 'IBERDROLA',
      invoiceType: 'ELECTRICITY',
      invoiceNumber: `2026-${String(id).padStart(4, '0')}`,
      issueDate: isoDay(id - 1),
      billingPeriodStart: isoDay(id - 1),
      billingPeriodEnd: isoDay(id + 29),
      totalAmount: 100 + id,
      currency: 'EUR',
      lines: id === 1 ? [...DETAIL_LINES] : [],
    };
  });
}

function ownModules(role: MockRole): Record<string, unknown>[] {
  if (role === 'NO_ACCESS' || role === 'ANONYMOUS') {
    return [];
  }
  return [
    {
      id: 7,
      code: 'invoices',
      name: 'Facturas',
      description: 'Facturas de electricidad',
      active: true,
      role,
    },
  ];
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

function summaryResponse(invoice: MockInvoice): Record<string, unknown> {
  return {
    id: invoice.id,
    supplierCode: invoice.supplierCode,
    invoiceType: invoice.invoiceType,
    invoiceNumber: invoice.invoiceNumber,
    issueDate: invoice.issueDate,
    billingPeriodStart: invoice.billingPeriodStart,
    billingPeriodEnd: invoice.billingPeriodEnd,
    totalAmount: invoice.totalAmount,
    currency: invoice.currency,
  };
}

function detailResponse(invoice: MockInvoice): Record<string, unknown> {
  const isFirst = invoice.id === 1;
  return {
    ...summaryResponse(invoice),
    holderName: isFirst ? 'Ana Pérez' : null,
    supplyAddress: isFirst ? 'Calle Mayor 1, Madrid' : null,
    contractedPlan: isFirst ? 'Plan Hogar' : null,
    contractNumber: isFirst ? 'C-123456' : null,
    peakPowerKw: isFirst ? 3.45 : null,
    valleyPowerKw: isFirst ? 3.45 : null,
    billedDays: isFirst ? 30 : null,
    expectedPaymentDate: isFirst ? '2026-02-10' : null,
    energyAmount: isFirst ? 55.5 : null,
    energyDiscountAmount: isFirst ? -5.5 : null,
    regulatedChargesAmount: isFirst ? 10.25 : null,
    servicesOtherAmount: isFirst ? 3.75 : null,
    vatAmount: isFirst ? 12.34 : null,
    ownerGroupId: 1,
    createdAt: '2026-01-02T08:00:00Z',
    lines: invoice.lines,
  };
}

async function setupApi(
  page: Page,
  context: BrowserContext,
  baseURL: string | undefined,
  role: MockRole,
): Promise<ApiState> {
  const base = baseURL ?? 'http://localhost:4200';
  await context.addCookies([{ name: 'XSRF-TOKEN', value: 'e2e-invoices-xsrf-token', url: base }]);

  const state: ApiState = {
    role,
    invoices: initialInvoices(),
    requests: [],
    forcedError: null,
    holdList: false,
    releaseList: null,
  };

  await page.route('**/api/v1/auth/me', (route) =>
    role === 'ANONYMOUS'
      ? route.fulfill({ status: 401, json: { code: 'UNAUTHORIZED' } })
      : route.fulfill({ status: 200, json: TEST_USER }),
  );
  await page.route('**/api/v1/me/modules', (route) =>
    role === 'ANONYMOUS'
      ? route.fulfill({ status: 401, json: { code: 'UNAUTHORIZED' } })
      : route.fulfill({ status: 200, json: ownModules(role) }),
  );
  await page.route('**/api/v1/ping', (route) => route.fulfill({ status: 204, body: '' }));
  await page.route('**/api/v1/users/pending-count', (route) =>
    route.fulfill({ status: 200, json: { count: 0 } }),
  );

  const handleInvoicesRoute = async (route: Route): Promise<void> => {
    const request = route.request();
    const method = request.method();
    const url = new URL(request.url());
    const path = url.pathname;
    state.requests.push({ method, path, url: `${path}${url.search}` });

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

    if (path === '/api/v1/invoices' && method === 'GET') {
      if (state.holdList) {
        state.holdList = false;
        await new Promise<void>((resolve) => {
          state.releaseList = resolve;
        });
        state.releaseList = null;
      }
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const supplier = url.searchParams.get('supplier');
      const invoiceNumber = url.searchParams.get('invoiceNumber')?.toLowerCase() ?? null;
      const from = url.searchParams.get('from');
      const to = url.searchParams.get('to');
      const filtered = [...state.invoices]
        .filter((invoice) => {
          if (supplier !== null && invoice.supplierCode !== supplier) {
            return false;
          }
          if (
            invoiceNumber !== null &&
            !invoice.invoiceNumber.toLowerCase().includes(invoiceNumber)
          ) {
            return false;
          }
          if (from !== null && invoice.issueDate < from) {
            return false;
          }
          if (to !== null && invoice.issueDate > to) {
            return false;
          }
          return true;
        })
        .sort((left, right) => {
          if (left.issueDate !== right.issueDate) {
            return left.issueDate < right.issueDate ? 1 : -1;
          }
          return right.id - left.id;
        });
      const start = pageNumber * size;
      await route.fulfill({
        status: 200,
        json: {
          content: filtered.slice(start, start + size).map((invoice) => summaryResponse(invoice)),
          page: pageNumber,
          size,
          totalElements: filtered.length,
          totalPages: size > 0 ? Math.ceil(filtered.length / size) : 0,
        },
      });
      return;
    }

    const detailMatch = /^\/api\/v1\/invoices\/(\d+)$/.exec(path);
    if (detailMatch && method === 'GET') {
      const id = Number(detailMatch[1]);
      const invoice = state.invoices.find((candidate) => candidate.id === id);
      if (!invoice) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      await route.fulfill({ status: 200, json: detailResponse(invoice) });
      return;
    }

    await route.fulfill({ status: 404, json: errorPayload(404, 'RESOURCE_NOT_FOUND', path) });
  };

  await page.route(/\/api\/v1\/invoices(?:\/|\?|$)/, handleInvoicesRoute);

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

async function openInvoicesFromMenu(page: Page, testInfo: TestInfo): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await openMenuIfNeeded(page, testInfo);
  await page
    .getByRole('navigation', { name: 'Menú principal' })
    .locator('a[href="/mantenimiento/facturas"]')
    .click();
  await expect(page).toHaveURL(/\/mantenimiento\/facturas$/);
  await expect(page.getByRole('heading', { name: 'Facturas', exact: true })).toBeVisible();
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

function invoiceEntry(page: Page, number: string): Locator {
  return page
    .locator('table tr[mat-row], li.app-invoices-page__card')
    .filter({ has: page.getByText(number, { exact: true }) })
    .first();
}

function listRequests(state: ApiState): RecordedRequest[] {
  return state.requests.filter(
    (request) => request.method === 'GET' && request.path === '/api/v1/invoices',
  );
}

function lastListRequest(state: ApiState): RecordedRequest | undefined {
  return listRequests(state).at(-1);
}

function searchParams(request: RecordedRequest | undefined): URLSearchParams {
  if (request === undefined) {
    return new URLSearchParams();
  }
  return new URL(request.url, 'http://localhost').searchParams;
}

async function chooseSupplier(page: Page, optionName: string): Promise<void> {
  const select = page.getByRole('combobox', { name: 'Proveedor', exact: true });
  await select.focus();
  await page.keyboard.press('Enter');
  await page.getByRole('option', { name: optionName, exact: true }).click();
  await waitForUiToSettle(page);
}

test('lists invoices from the menu with server pagination, detail link and responsive layout', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openInvoicesFromMenu(page, testInfo);

  await expect(invoiceEntry(page, '2026-0025')).toBeVisible();
  await expect(invoiceEntry(page, '2026-0006')).toBeVisible();
  await expect(page.getByText('2026-0005', { exact: true })).toHaveCount(0);

  if (isMobileProject(testInfo)) {
    await expect(page.getByRole('table')).toHaveCount(0);
    await expect(page.getByRole('list', { name: 'Facturas' })).toBeVisible();
  } else {
    await expect(page.getByRole('table', { name: 'Listado de facturas' })).toBeVisible();
  }
  const firstEntry = invoiceEntry(page, '2026-0025');
  await expect(firstEntry).toContainText('Iberdrola');
  await expect(firstEntry).toContainText('125,00');

  expect(listRequests(state)).toHaveLength(1);
  expect(searchParams(lastListRequest(state)).get('page')).toBe('0');
  expect(searchParams(lastListRequest(state)).get('size')).toBe('20');

  const paginator = page.locator('mat-paginator');
  await expect(paginator).toHaveAttribute('aria-label', 'Paginación de facturas');
  await paginator.locator('button.mat-mdc-paginator-navigation-next').click();
  await expect(invoiceEntry(page, '2026-0001')).toBeVisible();
  await expect(page.getByText('2026-0025', { exact: true })).toHaveCount(0);
  expect(listRequests(state)).toHaveLength(2);
  expect(searchParams(lastListRequest(state)).get('page')).toBe('1');
  expect(searchParams(lastListRequest(state)).get('size')).toBe('20');

  await page.getByRole('link', { name: 'Ver detalle de la factura 2026-0001' }).click();
  await expect(page).toHaveURL(/\/mantenimiento\/facturas\/1$/);
  await expect(page.getByRole('heading', { name: 'Detalle de factura', exact: true })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Cabecera de la factura' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Desglose de líneas' })).toBeVisible();

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('filters invoices by supplier, number and date range with validation and empty result state', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openInvoicesFromMenu(page, testInfo);
  await expect(invoiceEntry(page, '2026-0025')).toBeVisible();
  expect(listRequests(state)).toHaveLength(1);

  await chooseSupplier(page, 'Iberdrola');
  await page.locator('input[formcontrolname="invoiceNumber"]').fill('0005');
  await page.locator('input[formcontrolname="from"]').fill('2026-01-05');
  await page.locator('input[formcontrolname="to"]').fill('2026-01-05');
  await page.getByRole('button', { name: 'Aplicar', exact: true }).click();

  await expect(invoiceEntry(page, '2026-0005')).toBeVisible();
  await expect(
    page.locator('table tr[mat-row], li.app-invoices-page__card'),
  ).toHaveCount(1);
  expect(listRequests(state)).toHaveLength(2);
  const filtered = searchParams(lastListRequest(state));
  expect(filtered.get('page')).toBe('0');
  expect(filtered.get('size')).toBe('20');
  expect(filtered.get('supplier')).toBe('IBERDROLA');
  expect(filtered.get('invoiceNumber')).toBe('0005');
  expect(filtered.get('from')).toBe('2026-01-05');
  expect(filtered.get('to')).toBe('2026-01-05');

  await page.locator('input[formcontrolname="invoiceNumber"]').fill('ZZZ-NO-EXISTE');
  await page.getByRole('button', { name: 'Aplicar', exact: true }).click();
  await expect(
    page.getByText('No hay facturas que coincidan con los filtros seleccionados.'),
  ).toBeVisible();
  expect(listRequests(state)).toHaveLength(3);

  await page.getByRole('button', { name: 'Limpiar', exact: true }).click();
  await expect(invoiceEntry(page, '2026-0025')).toBeVisible();
  await expect(page.locator('input[formcontrolname="invoiceNumber"]')).toHaveValue('');
  await expect(page.locator('input[formcontrolname="from"]')).toHaveValue('');
  await expect(page.locator('input[formcontrolname="to"]')).toHaveValue('');
  expect(listRequests(state)).toHaveLength(4);
  const cleared = searchParams(lastListRequest(state));
  expect(cleared.has('supplier')).toBe(false);
  expect(cleared.has('invoiceNumber')).toBe(false);
  expect(cleared.has('from')).toBe(false);
  expect(cleared.has('to')).toBe(false);

  await page.locator('input[formcontrolname="from"]').fill('2026-02-10');
  await page.locator('input[formcontrolname="to"]').fill('2026-01-01');
  await page.getByRole('button', { name: 'Aplicar', exact: true }).click();
  await expect(
    page.getByRole('alert').filter({
      hasText: 'La fecha inicial no puede ser posterior a la fecha final.',
    }),
  ).toBeVisible();
  expect(listRequests(state)).toHaveLength(4);

  await page.getByRole('button', { name: 'Limpiar', exact: true }).click();
  await expect(invoiceEntry(page, '2026-0025')).toBeVisible();

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('shows loading, empty, error and retry states on the invoice list', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.holdList = true;

  await page.goto('/mantenimiento/facturas');
  await expect(page.getByRole('heading', { name: 'Facturas', exact: true })).toBeVisible();
  await expect(page.getByText('Cargando facturas…', { exact: true })).toBeVisible();
  await expect.poll(() => state.releaseList !== null).toBe(true);
  state.releaseList?.();
  await expect(invoiceEntry(page, '2026-0025')).toBeVisible();

  state.invoices = [];
  await page.getByRole('button', { name: 'Aplicar', exact: true }).click();
  await expect(page.getByText('No hay facturas que mostrar.', { exact: true })).toBeVisible();

  state.invoices = initialInvoices();
  state.forcedError = {
    method: 'GET',
    pathPattern: /^\/api\/v1\/invoices$/,
    status: 500,
    code: 'INTERNAL_ERROR',
  };
  await page.getByRole('button', { name: 'Aplicar', exact: true }).click();
  await expect(page.getByText('No se pudieron cargar las facturas.', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Reintentar', exact: true }).click();
  await expect(invoiceEntry(page, '2026-0025')).toBeVisible();

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('shows invoice detail header, grouped lines, empty lines, not found and error states', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'READER');

  await page.goto('/mantenimiento/facturas/1');
  await expect(page.getByRole('heading', { name: 'Detalle de factura', exact: true })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Volver al listado de facturas' })).toBeVisible();
  const header = page.locator('.app-invoice-detail-page__grid');
  await expect(header).toContainText('2026-0001');
  await expect(header).toContainText('Iberdrola');
  await expect(header).toContainText('Electricidad');
  await expect(header).toContainText('Ana Pérez');
  await expect(header).toContainText('Calle Mayor 1, Madrid');
  await expect(header).toContainText('Plan Hogar');
  await expect(header).toContainText('C-123456');
  await expect(header).toContainText('30');

  for (const groupName of ['Potencia', 'Energía', 'Servicios', 'Totales']) {
    await expect(page.getByRole('heading', { name: groupName, exact: true })).toBeVisible();
  }
  await expect(page.getByRole('table', { name: 'Líneas de la factura' })).toHaveCount(4);
  const energyGroup = page
    .locator('section.app-invoice-detail-page__group')
    .filter({ has: page.getByRole('heading', { name: 'Energía', exact: true }) });
  await expect(energyGroup).toContainText('Energía consumida');
  await expect(energyGroup).toContainText('Consumo de energía');
  await expect(energyGroup).toContainText('16,27');
  const totalsGroup = page
    .locator('section.app-invoice-detail-page__group')
    .filter({ has: page.getByRole('heading', { name: 'Totales', exact: true }) });
  await expect(totalsGroup).toContainText('Total factura');

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);

  await page.goto('/mantenimiento/facturas/2');
  await expect(
    page.getByText('Esta factura no tiene líneas de detalle.', { exact: true }),
  ).toBeVisible();

  await page.goto('/mantenimiento/facturas/999');
  const notFound = page.locator('.app-invoice-detail-page__not-found');
  await expect(notFound).toBeVisible();
  await expect(notFound).toHaveAttribute('role', 'status');
  await expect(notFound).toContainText('Factura no encontrada');
  await expect(notFound).toContainText('La factura no existe o no está disponible para tu grupo.');
  await expect(notFound.getByRole('link', { name: 'Volver a facturas' })).toBeVisible();
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);

  await page.goto('/mantenimiento/facturas/abc');
  await expect(page.locator('.app-invoice-detail-page__not-found')).toContainText(
    'Factura no encontrada',
  );

  state.forcedError = {
    method: 'GET',
    pathPattern: /^\/api\/v1\/invoices\/1$/,
    status: 500,
    code: 'INTERNAL_ERROR',
  };
  await page.goto('/mantenimiento/facturas/1');
  await expect(page.getByText('No se pudo cargar la factura.', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Reintentar', exact: true }).click();
  await expect(page.locator('.app-invoice-detail-page__grid')).toContainText('Ana Pérez');
});

test('allows READER role to browse the list and open invoice detail without mutations', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'READER');
  await openInvoicesFromMenu(page, testInfo);
  await expect(invoiceEntry(page, '2026-0025')).toBeVisible();
  const detailLink = page.getByRole('link', { name: 'Ver detalle de la factura 2026-0025' });
  await expect(detailLink).toBeVisible();
  await expect(page.getByRole('button', { name: /Eliminar|Editar|Nuevo/ })).toHaveCount(0);
  await detailLink.click();
  await expect(page).toHaveURL(/\/mantenimiento\/facturas\/25$/);
  await expect(page.getByRole('heading', { name: 'Detalle de factura', exact: true })).toBeVisible();
  expect(state.requests.every((request) => request.method === 'GET')).toBe(true);
  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

test('hides menu entry and redirects to forbidden without invoices module', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'NO_ACCESS');
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await expect(
    page
      .getByRole('navigation', { name: 'Menú principal' })
      .locator('a[href="/mantenimiento/facturas"]'),
  ).toHaveCount(0);
  await page.goto('/mantenimiento/facturas');
  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByRole('heading', { name: 'Acceso denegado', exact: true })).toBeVisible();
  await page.goto('/mantenimiento/facturas/1');
  await expect(page).toHaveURL(/\/forbidden$/);
  expect(state.requests.some((request) => request.path.startsWith('/api/v1/invoices'))).toBe(false);
  await expectNoHorizontalOverflow(page);
});

test('redirects anonymous users to login without requesting invoices', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ANONYMOUS');
  await page.goto('/mantenimiento/facturas');
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole('heading', { name: 'Inicia sesión', exact: true })).toBeVisible();
  expect(state.requests.some((request) => request.path.startsWith('/api/v1/invoices'))).toBe(false);
  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

test('navigates to not found when the invoices list API returns 404', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.forcedError = {
    method: 'GET',
    pathPattern: /^\/api\/v1\/invoices$/,
    status: 404,
    code: 'RESOURCE_NOT_FOUND',
  };

  await page.goto('/mantenimiento/facturas');
  await expect(page).toHaveURL(/\/not-found$/);
  await expect(
    page.getByRole('heading', { name: 'Página no encontrada', exact: true }),
  ).toBeVisible();
  await expectNoHorizontalOverflow(page);
});
