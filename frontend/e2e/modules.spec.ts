import AxeBuilder from '@axe-core/playwright';
import {
  expect,
  test,
  type BrowserContext,
  type Page,
  type TestInfo,
} from '@playwright/test';

import {
  MODULE_CATALOG,
  TEST_USER,
  type ModuleCatalogEntry,
  expectNoHorizontalOverflow,
} from './fixtures';

const CSRF_TOKEN = 'e2e-xsrf-token';

interface RecordedRequest {
  method: string;
  url: string;
  headers: Record<string, string>;
  body: unknown;
}

interface ApiState {
  catalog: ModuleCatalogEntry[];
  requests: RecordedRequest[];
  meModulesCalls: number;
  nextPutError: { status: number; body: unknown } | null;
}

type MockRole = 'READER' | 'ADMIN';

async function setupApi(page: Page, role: MockRole): Promise<ApiState> {
  const state: ApiState = {
    catalog: MODULE_CATALOG.map((entry) => ({ ...entry })),
    requests: [],
    meModulesCalls: 0,
    nextPutError: null,
  };

  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({ status: 200, json: TEST_USER }),
  );

  await page.route('**/api/v1/me/modules', async (route) => {
    state.meModulesCalls += 1;
    const modules = state.catalog
      .filter((entry) => entry.active)
      .map((entry) => ({
        id: entry.id,
        code: entry.code,
        name: entry.name,
        description: entry.description,
        active: entry.active,
        role: entry.code === 'modules' ? role : role === 'ADMIN' ? 'ADMIN' : 'READER',
      }));
    await route.fulfill({ status: 200, json: modules });
  });

  await page.route('**/api/v1/modules', async (route) => {
    if (route.request().method() !== 'GET') {
      await route.fallback();
      return;
    }
    await route.fulfill({ status: 200, json: state.catalog });
  });

  await page.route('**/api/v1/modules/*', async (route) => {
    const request = route.request();
    const url = new URL(request.url());
    const code = decodeURIComponent(url.pathname.split('/').pop() ?? '');
    const entry = state.catalog.find((candidate) => candidate.code === code);

    if (request.method() === 'GET') {
      state.requests.push({
        method: 'GET',
        url: url.pathname,
        headers: request.headers(),
        body: null,
      });
      if (!entry) {
        await route.fulfill({
          status: 404,
          json: {
            status: 404,
            code: 'RESOURCE_NOT_FOUND',
            message: 'Not found',
            details: [],
            fieldErrors: [],
            path: url.pathname,
          },
        });
        return;
      }
      await route.fulfill({ status: 200, json: entry });
      return;
    }

    if (request.method() === 'PUT') {
      const body = request.postDataJSON() as Record<string, unknown>;
      state.requests.push({
        method: 'PUT',
        url: url.pathname,
        headers: request.headers(),
        body,
      });
      if (state.nextPutError) {
        const error = state.nextPutError;
        state.nextPutError = null;
        await route.fulfill({ status: error.status, json: error.body });
        return;
      }
      if (!entry) {
        await route.fulfill({ status: 404, json: { code: 'RESOURCE_NOT_FOUND' } });
        return;
      }
      if (body['version'] !== entry.version) {
        await route.fulfill({ status: 409, json: { code: 'OPTIMISTIC_LOCK_CONFLICT' } });
        return;
      }
      entry.name = String(body['name'] ?? entry.name);
      entry.description = String(body['description'] ?? '');
      entry.active = body['active'] === true;
      entry.version += 1;
      await route.fulfill({ status: 200, json: entry });
      return;
    }

    await route.fallback();
  });

  return state;
}

async function setupPage(
  page: Page,
  context: BrowserContext,
  role: MockRole,
  baseURL: string | undefined,
): Promise<ApiState> {
  await context.addCookies([
    { name: 'XSRF-TOKEN', value: CSRF_TOKEN, url: baseURL ?? 'http://localhost:4200' },
  ]);
  return setupApi(page, role);
}

function isMobileProject(testInfo: TestInfo): boolean {
  return testInfo.project.name === 'mobile-chromium';
}

async function openMenuOnMobile(page: Page, testInfo: TestInfo): Promise<void> {
  if (!isMobileProject(testInfo)) {
    return;
  }
  await page.getByRole('button', { name: 'Abrir menú' }).click();
  await expect(page.locator('mat-sidenav')).toHaveClass(/mat-drawer-opened/);
}

async function expectNoCreateOrDeleteButtons(page: Page): Promise<void> {
  await expect(
    page.getByRole('button', { name: /crear|nuevo|añadir|eliminar|borrar/i }),
  ).toHaveCount(0);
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
    (window as Window & { __modulesNoReload?: string }).__modulesNoReload = 'yes';
  });
}

async function expectPageNotReloaded(page: Page): Promise<void> {
  const marker = await page.evaluate(
    () => (window as Window & { __modulesNoReload?: string }).__modulesNoReload ?? null,
  );
  expect(marker).toBe('yes');
}

function putRequests(state: ApiState): RecordedRequest[] {
  return state.requests.filter((request) => request.method === 'PUT');
}

test('READER browses the modules list, cards on mobile and the read-only detail', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupPage(page, context, 'READER', baseURL);
  const mobile = isMobileProject(testInfo);

  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await openMenuOnMobile(page, testInfo);
  await page
    .getByRole('navigation', { name: 'Menú principal' })
    .getByRole('link', { name: 'Módulos', exact: true })
    .click();

  await expect(page).toHaveURL(/\/mantenimiento\/modulos$/);
  await expect(page.getByRole('heading', { name: 'Módulos', exact: true })).toBeVisible();
  await expectNoCreateOrDeleteButtons(page);
  await expectNoHorizontalOverflow(page);

  if (mobile) {
    await expect(page.locator('.app-data-table__cards')).toBeVisible();
    await expect(page.locator('table')).toHaveCount(0);
    const card = page.locator('.app-data-table__card').filter({ hasText: 'mailbox' });
    await expect(card).toContainText('Correos');
    await expect(card).toContainText('Cuentas de correo');
    await expect(card).toContainText('Activo');
    await card.getByRole('button', { name: 'Ver detalle' }).click();
  } else {
    await expect(page.locator('table')).toBeVisible();
    const headers = await page.locator('th').allTextContents();
    expect(headers.map((header) => header.trim())).toEqual([
      'Código',
      'Nombre',
      'Descripción',
      'Estado',
      'Acciones',
    ]);
    const row = page.locator('tbody tr').filter({ hasText: 'mailbox' });
    await expect(row).toContainText('Correos');
    await expect(row).toContainText('Cuentas de correo');
    await expect(row).toContainText('Activo');
    await row.getByRole('button', { name: 'Ver detalle' }).click();
  }

  await expect(page).toHaveURL(/\/mantenimiento\/modulos\/mailbox$/);
  await expect(page.getByRole('heading', { name: 'Detalle del módulo' })).toBeVisible();
  await expect(page.locator('.app-module-detail__read-only')).toContainText(
    'Tienes acceso de solo lectura a este módulo.',
  );
  const details = page.locator('dl');
  await expect(details).toContainText('mailbox');
  await expect(details).toContainText('Correos');
  await expect(details).toContainText('Cuentas de correo');
  await expect(details).toContainText('Activo');
  await expect(page.locator('form')).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Guardar' })).toHaveCount(0);
  await expect(page.getByRole('link', { name: 'Volver al listado' })).toBeVisible();
  await expectNoCreateOrDeleteButtons(page);
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
  expect(
    state.requests.some(
      (request) => request.method === 'GET' && request.url === '/api/v1/modules/mailbox',
    ),
  ).toBe(true);
});

test('ADMIN sees the system module switch disabled with an explanation and the code locked', async ({
  page,
  context,
  baseURL,
}) => {
  await setupPage(page, context, 'ADMIN', baseURL);

  await page.goto('/mantenimiento/modulos/users');
  await expect(page.getByRole('heading', { name: 'Detalle del módulo' })).toBeVisible();

  const codeInput = page.locator('input[readonly]');
  await expect(codeInput).toHaveValue('users');
  await expect(codeInput).not.toBeEditable();

  await expect(page.locator('input[formcontrolname="name"]')).toHaveValue('Usuarios');
  await expect(page.locator('input[formcontrolname="name"]')).toBeEditable();
  await expect(page.locator('textarea[formcontrolname="description"]')).toBeEditable();

  const toggle = page.getByRole('switch', { name: 'Activo' });
  await expect(toggle).toBeDisabled();
  await expect(toggle).toHaveAttribute('aria-checked', 'true');
  await expect(toggle).toHaveAttribute('aria-describedby', 'module-system-protected');
  await expect(page.locator('#module-system-protected')).toHaveText(
    'Los módulos del sistema no se pueden desactivar.',
  );
  await expectNoCreateOrDeleteButtons(page);
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('ADMIN confirms deactivation, sends PUT with version and CSRF and refreshes list and menu without reloading', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupPage(page, context, 'ADMIN', baseURL);
  const mobile = isMobileProject(testInfo);

  await page.goto('/mantenimiento/modulos/mailbox');
  await expect(page.locator('input[formcontrolname="name"]')).toHaveValue('Correos');
  await markPage(page);
  const meCallsBefore = state.meModulesCalls;

  const toggle = page.getByRole('switch', { name: 'Activo' });
  await expect(toggle).toHaveAttribute('aria-checked', 'true');
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-checked', 'false');
  await page.getByRole('button', { name: 'Guardar' }).click();

  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Desactivar módulo' })).toBeVisible();
  await expect(dialog).toContainText('El módulo quedará oculto para todos los usuarios.');
  await expectNoHorizontalOverflow(page);
  await dialog.getByRole('button', { name: 'Cancelar' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(toggle).toHaveAttribute('aria-checked', 'true');
  expect(putRequests(state)).toHaveLength(0);

  await toggle.click();
  await page.getByRole('button', { name: 'Guardar' }).click();
  const putResponse = page.waitForResponse(
    (response) =>
      response.url().endsWith('/api/v1/modules/mailbox') &&
      response.request().method() === 'PUT',
  );
  await page.getByRole('dialog').getByRole('button', { name: 'Confirmar' }).click();
  await putResponse;

  await expect.poll(() => putRequests(state).length).toBe(1);
  const put = putRequests(state)[0];
  expect(put?.url).toBe('/api/v1/modules/mailbox');
  expect(put?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  expect(put?.body).toEqual({
    name: 'Correos',
    description: 'Cuentas de correo',
    active: false,
    version: 3,
  });
  await expect(page).toHaveURL(/\/mantenimiento\/modulos\/mailbox$/);
  await expect(page.getByRole('button', { name: 'Guardar' })).toBeEnabled();
  await expect(toggle).toHaveAttribute('aria-checked', 'false');

  await expect.poll(() => state.meModulesCalls).toBeGreaterThan(meCallsBefore);
  await expect(page.getByRole('link', { name: 'Correos', exact: true })).toHaveCount(0);
  await openMenuOnMobile(page, testInfo);
  await expect(page.getByRole('navigation', { name: 'Menú principal' })).not.toContainText(
    'Correos',
  );
  await expectPageNotReloaded(page);

  if (mobile) {
    await page
      .getByRole('navigation', { name: 'Menú principal' })
      .getByRole('link', { name: 'Módulos', exact: true })
      .click();
  } else {
    await page.getByRole('link', { name: 'Volver al listado' }).click();
  }
  await expect(page).toHaveURL(/\/mantenimiento\/modulos$/);
  const inactiveRow = mobile
    ? page.locator('.app-data-table__card').filter({ hasText: 'mailbox' })
    : page.locator('tbody tr').filter({ hasText: 'mailbox' });
  await expect(inactiveRow).toContainText('Inactivo');
  await expectPageNotReloaded(page);
  await expectNoHorizontalOverflow(page);
});

test('ADMIN shows 400 field errors next to the field', async ({ page, context, baseURL }) => {
  const state = await setupPage(page, context, 'ADMIN', baseURL);

  await page.goto('/mantenimiento/modulos/mailbox');
  await expect(page.locator('input[formcontrolname="name"]')).toHaveValue('Correos');
  state.nextPutError = {
    status: 400,
    body: {
      status: 400,
      code: 'VALIDATION_ERROR',
      message: 'Validation failed',
      details: [],
      fieldErrors: [{ field: 'name', code: 'SIZE', message: 'too long' }],
      path: '/api/v1/modules/mailbox',
    },
  };

  await page.locator('input[formcontrolname="name"]').fill('Correos largos');
  await page.getByRole('button', { name: 'Guardar' }).click();

  const nameField = page
    .locator('.app-module-detail__form-field')
    .filter({ has: page.locator('input[formcontrolname="name"]') });
  await expect(nameField.getByRole('alert')).toHaveText(
    'El valor está fuera de los límites permitidos.',
  );
  await expect(page.getByRole('alert').filter({ hasText: 'El valor está fuera' })).toBeVisible();
  await expectNoHorizontalOverflow(page);
});

test('ADMIN sees 409 SYSTEM_MODULE_PROTECTED translated', async ({ page, context, baseURL }) => {
  const state = await setupPage(page, context, 'ADMIN', baseURL);

  await page.goto('/mantenimiento/modulos/users');
  await expect(page.locator('input[formcontrolname="name"]')).toHaveValue('Usuarios');
  state.nextPutError = {
    status: 409,
    body: {
      status: 409,
      code: 'SYSTEM_MODULE_PROTECTED',
      message: 'Protected module',
      details: [],
      fieldErrors: [],
      path: '/api/v1/modules/users',
    },
  };

  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect(
    page.getByText('No se puede desactivar un módulo del sistema.', { exact: true }),
  ).toBeVisible();
  await expect(page.getByRole('switch', { name: 'Activo' })).toBeDisabled();
  await expect(page.locator('#module-system-protected')).toContainText(
    'Los módulos del sistema no se pueden desactivar.',
  );
  await expectNoHorizontalOverflow(page);
});

test('ADMIN reloads after 409 OPTIMISTIC_LOCK_CONFLICT keeping values and saving with the new version', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupPage(page, context, 'ADMIN', baseURL);

  await page.goto('/mantenimiento/modulos/mailbox');
  const nameInput = page.locator('input[formcontrolname="name"]');
  const descriptionInput = page.locator('textarea[formcontrolname="description"]');
  await expect(nameInput).toHaveValue('Correos');
  await nameInput.fill('Correos editado');
  await descriptionInput.fill('Descripción editada');

  const mailbox = state.catalog.find((entry) => entry.code === 'mailbox');
  if (!mailbox) {
    throw new Error('mailbox fixture missing');
  }
  mailbox.version = 4;
  mailbox.name = 'Correos servidor';

  const firstPutResponse = page.waitForResponse(
    (response) =>
      response.url().endsWith('/api/v1/modules/mailbox') &&
      response.request().method() === 'PUT',
  );
  await page.getByRole('button', { name: 'Guardar' }).click();
  await firstPutResponse;

  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Datos desactualizados' })).toBeVisible();
  await expect(dialog).toContainText(
    'Otro usuario ha modificado estos datos. Recarga antes de volver a intentarlo.',
  );
  expect(putRequests(state)).toHaveLength(1);
  expect(putRequests(state)[0]?.body).toMatchObject({
    name: 'Correos editado',
    description: 'Descripción editada',
    version: 3,
  });

  const reloadResponse = page.waitForResponse(
    (response) =>
      response.url().endsWith('/api/v1/modules/mailbox') &&
      response.request().method() === 'GET',
  );
  await dialog.getByRole('button', { name: 'Recargar' }).click();
  await reloadResponse;

  await expect(nameInput).toHaveValue('Correos editado');
  await expect(descriptionInput).toHaveValue('Descripción editada');
  await expect(nameInput).toHaveClass(/ng-dirty/);

  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect.poll(() => putRequests(state).length).toBe(2);
  expect(putRequests(state)[1]?.body).toEqual({
    name: 'Correos editado',
    description: 'Descripción editada',
    active: true,
    version: 4,
  });
  await expect.poll(() => mailbox.version).toBe(5);
  await expect(page.getByRole('button', { name: 'Guardar' })).toBeEnabled();
  expect(putRequests(state)[1]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  await expectNoHorizontalOverflow(page);
});

test('a missing module navigates to the uniform 404 page', async ({ page, context, baseURL }) => {
  await setupPage(page, context, 'ADMIN', baseURL);

  await page.goto('/mantenimiento/modulos/missing-module');
  await expect(page).toHaveURL(/\/not-found$/);
  await expect(page.getByRole('heading', { name: 'Página no encontrada' })).toBeVisible();
  await expect(page.getByText('404', { exact: true })).toBeVisible();
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});
