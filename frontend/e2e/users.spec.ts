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

import { TEST_USER, expectNoHorizontalOverflow } from './fixtures';

const CSRF_TOKEN = 'e2e-users-xsrf-token';
const ACTOR_EMAIL = TEST_USER.email;

type MockRole = 'ADMIN' | 'READER' | 'NO_ACCESS';
type UserStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED';
type ModuleUserRole = 'NO_ACCESS' | 'READER' | 'ADMIN';

interface ModuleAssignment {
  code: string;
  name: string;
  role: ModuleUserRole;
}

interface MockUser {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  groupId: number | null;
  status: UserStatus;
  version: number;
  lastAccessAt: string | null;
  createdAt: string;
  approvedAt: string | null;
  modules: ModuleAssignment[];
}

interface GroupTreeNode {
  id: number;
  name: string;
  description: string;
  parentId: number | null;
  createdAt: string;
  version: number;
  children: GroupTreeNode[];
}

interface OwnModule {
  code: string;
  active: boolean;
  role: ModuleUserRole;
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
  users: MockUser[];
  tree: GroupTreeNode[];
  ownModules: OwnModule[];
  requests: RecordedRequest[];
  forcedError: ForcedError | null;
  actorEmail: string;
}

const MODULE_CATALOG = [
  { code: 'users', name: 'Usuarios' },
  { code: 'groups', name: 'Grupos' },
  { code: 'mailbox', name: 'Correos' },
] as const;

function modulesFor(roles: Partial<Record<string, ModuleUserRole>> = {}): ModuleAssignment[] {
  return MODULE_CATALOG.map((module) => ({
    ...module,
    role: roles[module.code] ?? 'NO_ACCESS',
  }));
}

function initialTree(): GroupTreeNode[] {
  return [
    {
      id: 1,
      name: 'Dirección',
      description: 'Grupo raíz visible',
      parentId: null,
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

function makeUser(
  id: number,
  email: string,
  firstName: string,
  lastName: string,
  groupId: number | null,
  status: UserStatus,
  version: number,
  lastAccessAt: string | null,
  modules: ModuleAssignment[] = modulesFor(),
): MockUser {
  return {
    id,
    email,
    firstName,
    lastName,
    groupId,
    status,
    version,
    lastAccessAt,
    createdAt: '2026-01-05T10:00:00Z',
    approvedAt: status === 'APPROVED' || status === 'DISABLED' ? '2026-01-06T10:00:00Z' : null,
    modules,
  };
}

function initialUsers(): MockUser[] {
  const users: MockUser[] = [
    makeUser(
      1,
      ACTOR_EMAIL,
      'Ana',
      'Pérez',
      1,
      'APPROVED',
      3,
      '2026-05-01T10:00:00Z',
      modulesFor({ users: 'ADMIN', groups: 'READER' }),
    ),
    makeUser(2, 'pending@example.com', 'Pendiente', 'Uno', null, 'PENDING', 1, null),
    makeUser(
      3,
      'operaciones@example.com',
      'Luis',
      'Operaciones',
      2,
      'APPROVED',
      2,
      '2026-04-01T09:00:00Z',
      modulesFor({ users: 'READER', groups: 'NO_ACCESS' }),
    ),
    makeUser(4, 'rechazado@example.com', 'Rechazado', 'Dos', null, 'REJECTED', 4, null),
    makeUser(5, 'pendiente2@example.com', 'Pendiente', 'Dos', null, 'PENDING', 1, null),
    makeUser(
      6,
      'deshabilitado@example.com',
      'Deshabilitado',
      'Tres',
      2,
      'DISABLED',
      5,
      '2026-03-01T08:00:00Z',
      modulesFor({ users: 'READER', groups: 'READER' }),
    ),
    makeUser(
      7,
      'conflicto@example.com',
      'Conflicto',
      'Cuatro',
      2,
      'APPROVED',
      7,
      '2026-02-01T07:00:00Z',
      modulesFor({ users: 'READER', groups: 'NO_ACCESS' }),
    ),
    makeUser(
      8,
      'lastadmin@example.com',
      'Último',
      'Administrador',
      1,
      'APPROVED',
      2,
      null,
      modulesFor({ users: 'ADMIN' }),
    ),
  ];
  for (let index = 0; index < 15; index += 1) {
    const id = 100 + index;
    const status: UserStatus =
      index % 5 === 0 ? 'REJECTED' : index % 4 === 0 ? 'DISABLED' : 'APPROVED';
    users.push(
      makeUser(
        id,
        `extra${id}@example.com`,
        `Extra${id}`,
        'Usuario',
        index % 2 === 0 ? 1 : 2,
        status,
        1,
        index % 2 === 0 ? '2026-01-20T08:00:00Z' : null,
      ),
    );
  }
  return users;
}

function ownModulesFor(role: MockRole): OwnModule[] {
  if (role === 'ADMIN') {
    return [
      { code: 'users', active: true, role: 'ADMIN' },
      { code: 'groups', active: true, role: 'READER' },
    ];
  }
  if (role === 'READER') {
    return [
      { code: 'users', active: true, role: 'READER' },
      { code: 'groups', active: true, role: 'READER' },
    ];
  }
  return [{ code: 'groups', active: true, role: 'READER' }];
}

function roleRank(role: ModuleUserRole): number {
  return role === 'ADMIN' ? 2 : role === 'READER' ? 1 : 0;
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

function findUser(state: ApiState, id: number): MockUser | undefined {
  return state.users.find((user) => user.id === id);
}

function pendingCount(state: ApiState): number {
  return state.users.filter((user) => user.status === 'PENDING').length;
}

function sortAndFilterUsers(state: ApiState, url: URL): MockUser[] {
  let list = [...state.users];
  const status = url.searchParams.get('status');
  if (status) {
    list = list.filter((user) => user.status === status);
  }
  const groupId = url.searchParams.get('groupId');
  if (groupId) {
    list = list.filter((user) => user.groupId === Number(groupId));
  }
  list.sort((left, right) => {
    const leftPending = left.status === 'PENDING' ? 0 : 1;
    const rightPending = right.status === 'PENDING' ? 0 : 1;
    return leftPending - rightPending || left.id - right.id;
  });
  return list;
}

function listSummary(user: MockUser): Record<string, unknown> {
  return {
    id: user.id,
    email: user.email,
    firstName: user.firstName,
    lastName: user.lastName,
    groupId: user.groupId,
    status: user.status,
    version: user.version,
    lastAccessAt: user.lastAccessAt,
    createdAt: user.createdAt,
    approvedAt: user.approvedAt,
  };
}

function findTreeGroup(tree: readonly GroupTreeNode[], id: number): GroupTreeNode | null {
  for (const node of tree) {
    if (node.id === id) {
      return node;
    }
    const child = findTreeGroup(node.children, id);
    if (child) {
      return child;
    }
  }
  return null;
}

async function setupApi(
  page: Page,
  context: BrowserContext,
  baseURL: string | undefined,
  role: MockRole,
  customize?: (state: ApiState) => void,
): Promise<ApiState> {
  await context.addCookies([
    { name: 'XSRF-TOKEN', value: CSRF_TOKEN, url: baseURL ?? 'http://localhost:4200' },
  ]);

  const state: ApiState = {
    users: initialUsers(),
    tree: initialTree(),
    ownModules: ownModulesFor(role),
    requests: [],
    forcedError: null,
    actorEmail: ACTOR_EMAIL,
  };
  customize?.(state);

  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({ status: 200, json: TEST_USER }),
  );
  await page.route('**/api/v1/me/modules', (route) =>
    route.fulfill({ status: 200, json: state.ownModules }),
  );
  await page.route('**/api/v1/ping', (route) => route.fulfill({ status: 204, body: '' }));
  await page.route('**/api/v1/groups/tree', (route) =>
    route.fulfill({ status: 200, json: state.tree }),
  );

  const handleUsersRoute = async (route: Route): Promise<void> => {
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
        json: errorPayload(forced.status, forced.code, path),
      });
      return;
    }

    if (path === '/api/v1/users/pending-count' && method === 'GET') {
      await route.fulfill({ status: 200, json: { count: pendingCount(state) } });
      return;
    }

    if (path === '/api/v1/users' && method === 'GET') {
      const filtered = sortAndFilterUsers(state, url);
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const start = pageNumber * size;
      const content = filtered.slice(start, start + size).map(listSummary);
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

    const detailMatch = /^\/api\/v1\/users\/(\d+)$/.exec(path);
    if (detailMatch) {
      const id = Number(detailMatch[1]);
      const user = findUser(state, id);
      if (!user) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (method === 'GET') {
        await route.fulfill({ status: 200, json: user });
        return;
      }
      if (method === 'PATCH') {
        if (body?.['version'] !== user.version) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'OPTIMISTIC_LOCK_CONFLICT', path),
          });
          return;
        }
        if (typeof body['firstName'] === 'string') {
          user.firstName = body['firstName'];
        }
        if (typeof body['lastName'] === 'string') {
          user.lastName = body['lastName'];
        }
        user.version += 1;
        await route.fulfill({ status: 200, json: user });
        return;
      }
    }

    const groupMatch = /^\/api\/v1\/users\/(\d+)\/group$/.exec(path);
    if (groupMatch && method === 'PUT') {
      const id = Number(groupMatch[1]);
      const user = findUser(state, id);
      if (!user) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (body?.['version'] !== user.version) {
        await route.fulfill({
          status: 409,
          json: errorPayload(409, 'OPTIMISTIC_LOCK_CONFLICT', path),
        });
        return;
      }
      const groupId = body['groupId'];
      if (typeof groupId !== 'number' || !findTreeGroup(state.tree, groupId)) {
        await route.fulfill({
          status: 400,
          json: errorPayload(400, 'VALIDATION_ERROR', path, [
            { field: 'groupId', code: 'REQUIRED' },
          ]),
        });
        return;
      }
      user.groupId = groupId;
      user.version += 1;
      await route.fulfill({ status: 200, json: user });
      return;
    }

    const roleMatch = /^\/api\/v1\/users\/(\d+)\/modules\/([^/]+)\/role$/.exec(path);
    if (roleMatch && method === 'PUT') {
      const id = Number(roleMatch[1]);
      const moduleCode = decodeURIComponent(roleMatch[2] ?? '');
      const user = findUser(state, id);
      if (!user) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      const rawRole = body?.['role'];
      const role: ModuleUserRole =
        rawRole === 'READER' || rawRole === 'ADMIN' ? rawRole : 'NO_ACCESS';
      const currentModule = user.modules.find((module) => module.code === moduleCode);
      const currentRole: ModuleUserRole = currentModule?.role ?? 'NO_ACCESS';
      if (
        user.email === state.actorEmail &&
        moduleCode === 'users' &&
        roleRank(role) < roleRank(currentRole)
      ) {
        await route.fulfill({
          status: 409,
          json: errorPayload(409, 'SELF_ROLE_REDUCTION_FORBIDDEN', path),
        });
        return;
      }
      const ownRole =
        state.ownModules.find((module) => module.code === moduleCode)?.role ?? 'NO_ACCESS';
      if (roleRank(role) > roleRank(ownRole)) {
        await route.fulfill({
          status: 403,
          json: errorPayload(403, 'ROLE_EXCEEDS_OWN', path),
        });
        return;
      }
      if (currentModule) {
        currentModule.role = role;
      } else {
        user.modules.push({
          code: moduleCode,
          name: moduleCode,
          role,
        });
      }
      user.version += 1;
      await route.fulfill({ status: 200, json: user });
      return;
    }

    const actionMatch = /^\/api\/v1\/users\/(\d+)\/(approve|reject|reopen|disable|enable)$/.exec(
      path,
    );
    if (actionMatch && method === 'POST') {
      const id = Number(actionMatch[1]);
      const action = actionMatch[2];
      const user = findUser(state, id);
      if (!user) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (action === 'approve') {
        if (user.status !== 'PENDING') {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'INVALID_STATE_TRANSITION', path),
          });
          return;
        }
        const groupId = body?.['groupId'];
        if (typeof groupId !== 'number' || !findTreeGroup(state.tree, groupId)) {
          await route.fulfill({
            status: 400,
            json: errorPayload(400, 'VALIDATION_ERROR', path, [
              { field: 'groupId', code: 'REQUIRED' },
            ]),
          });
          return;
        }
        const assigned = asRecord(body?.['modules']);
        user.modules = MODULE_CATALOG.map((module) => {
          const rawRole = assigned[module.code];
          const role: ModuleUserRole =
            rawRole === 'READER' || rawRole === 'ADMIN' ? rawRole : 'NO_ACCESS';
          return { ...module, role };
        });
        user.status = 'APPROVED';
        user.groupId = groupId;
        user.approvedAt = '2026-12-27T12:00:00Z';
        user.version += 1;
        await route.fulfill({ status: 200, json: user });
        return;
      }
      if (action === 'reject') {
        if (user.status !== 'PENDING') {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'INVALID_STATE_TRANSITION', path),
          });
          return;
        }
        user.status = 'REJECTED';
        user.groupId = null;
        user.approvedAt = null;
        user.modules = modulesFor();
        user.version += 1;
        await route.fulfill({ status: 200, json: user });
        return;
      }
      if (action === 'reopen') {
        if (user.status !== 'REJECTED') {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'INVALID_STATE_TRANSITION', path),
          });
          return;
        }
        user.status = 'PENDING';
        user.groupId = null;
        user.approvedAt = null;
        user.modules = modulesFor();
        user.version += 1;
        await route.fulfill({ status: 200, json: user });
        return;
      }
      if (action === 'disable') {
        if (user.status !== 'APPROVED') {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'INVALID_STATE_TRANSITION', path),
          });
          return;
        }
        if (user.email === state.actorEmail) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'SELF_DISABLE_FORBIDDEN', path),
          });
          return;
        }
        if (user.email === 'lastadmin@example.com') {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'LAST_ADMIN_PROTECTED', path),
          });
          return;
        }
        user.status = 'DISABLED';
        user.version += 1;
        await route.fulfill({ status: 200, json: user });
        return;
      }
      if (action === 'enable') {
        if (user.status !== 'DISABLED') {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'INVALID_STATE_TRANSITION', path),
          });
          return;
        }
        user.status = 'APPROVED';
        user.version += 1;
        await route.fulfill({ status: 200, json: user });
        return;
      }
    }

    await route.fulfill({
      status: 404,
      json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
    });
  };

  await page.route(/\/api\/v1\/users(?:\/|\?|$)/, handleUsersRoute);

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

async function openUsersFromMenu(page: Page, testInfo: TestInfo): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await openMenuIfNeeded(page, testInfo);
  await page
    .getByRole('navigation', { name: 'Menú principal' })
    .locator('a[href="/mantenimiento/usuarios"]')
    .click();
  await expect(page).toHaveURL(/\/mantenimiento\/usuarios$/);
  await expect(page.getByRole('heading', { name: 'Usuarios', exact: true })).toBeVisible();
}

async function openUserDetail(page: Page, email: string): Promise<void> {
  await page.getByRole('link', { name: `Ver detalle ${email}`, exact: true }).click();
  await expect(page).toHaveURL(/\/mantenimiento\/usuarios\/\d+$/);
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
}

function dialogByTitle(page: Page, title: string): Locator {
  return page
    .locator('mat-dialog-container')
    .filter({ has: page.getByRole('heading', { name: title, exact: true }) });
}

async function selectOption(
  page: Page,
  combobox: Locator,
  optionLabel: string,
): Promise<void> {
  await combobox.click();
  await page.getByRole('option', { name: optionLabel, exact: true }).click();
}

async function expectSnackbar(page: Page, text: string): Promise<void> {
  await expect(page.locator('mat-snack-bar-container').filter({ hasText: text })).toBeVisible();
}

async function markPage(page: Page): Promise<void> {
  await page.evaluate(() => {
    (window as Window & { __usersNoReload?: string }).__usersNoReload = 'yes';
  });
}

async function expectPageNotReloaded(page: Page): Promise<void> {
  const marker = await page.evaluate(
    () => (window as Window & { __usersNoReload?: string }).__usersNoReload ?? null,
  );
  expect(marker).toBe('yes');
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

function userEntries(page: Page, testInfo: TestInfo): Locator {
  return isMobileProject(testInfo)
    ? page.locator('.app-users-page__card')
    : page.locator('table[mat-table] tbody tr');
}

test('shows menu badge, pending-first listing, filters, server pagination, last access and cards', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await openUsersFromMenu(page, testInfo);

  const badge = page.locator('a[href="/mantenimiento/usuarios"] .app-menu__badge');
  await expect(badge).toHaveText('2');
  await expect(badge).toHaveAttribute('aria-label', '2 usuarios pendientes de aprobación');

  if (isMobileProject(testInfo)) {
    await expect(page.locator('table[mat-table]')).toHaveCount(0);
    await expect(page.locator('.app-users-page__card')).toHaveCount(20);
  } else {
    await expect(page.locator('table[mat-table]')).toBeVisible();
    await expect(page.getByRole('columnheader', { name: 'Correo electrónico' })).toBeVisible();
  }

  const firstEntry = userEntries(page, testInfo).first();
  await expect(firstEntry).toContainText('pending@example.com');
  await expect(firstEntry).toContainText('Nunca');
  await expect(firstEntry).toContainText('Sin grupo');
  await expect(firstEntry).toContainText('Pendiente');

  const operationsEntry = userEntries(page, testInfo).filter({ hasText: 'operaciones@example.com' });
  await expect(operationsEntry).toContainText('Operaciones');
  await expect(operationsEntry).toContainText('Aprobado');
  await expect(operationsEntry).toContainText('2026');

  const initialList = state.requests.find(
    (request) => request.method === 'GET' && request.path === '/api/v1/users',
  );
  expect(initialList?.url).toContain('page=0');
  expect(initialList?.url).toContain('size=20');

  await page.locator('.mat-mdc-paginator-navigation-next').click();
  await expect(userEntries(page, testInfo).first()).toContainText('extra112@example.com');
  const pageOne = state.requests.filter(
    (request) => request.method === 'GET' && request.path === '/api/v1/users',
  );
  expect(pageOne.at(-1)?.url).toContain('page=1');

  const statusSelect = page.getByRole('combobox', { name: 'Estado' });
  await statusSelect.focus();
  await page.keyboard.press('Enter');
  await page.keyboard.press('ArrowDown');
  await page.keyboard.press('Enter');
  await expect(userEntries(page, testInfo)).toHaveCount(2);
  await expect(page.locator('.app-users-page__card, table[mat-table] tbody tr').first()).toContainText(
    'pending@example.com',
  );
  const pendingRequest = state.requests
    .filter((request) => request.method === 'GET' && request.path === '/api/v1/users')
    .at(-1);
  expect(pendingRequest?.url).toContain('status=PENDING');
  expect(pendingRequest?.url).toContain('page=0');

  const groupSelect = page.getByRole('combobox', { name: 'Filtrar por grupo' });
  await groupSelect.click();
  await expect(page.getByRole('option', { name: 'Todos los grupos', exact: true })).toBeVisible();
  await expect(page.getByRole('option', { name: 'Operaciones', exact: true })).toBeVisible();
  await page.keyboard.press('Escape');
  await selectOption(page, page.getByRole('combobox', { name: 'Estado' }), 'Todos los estados');
  await selectOption(
    page,
    page.getByRole('combobox', { name: 'Filtrar por grupo' }),
    'Operaciones',
  );
  const groupRequest = state.requests
    .filter((request) => request.method === 'GET' && request.path === '/api/v1/users')
    .at(-1);
  expect(groupRequest?.url).toContain('groupId=2');
  expect(groupRequest?.url).toContain('page=0');
  await expect(
    userEntries(page, testInfo).filter({ hasText: 'operaciones@example.com' }),
  ).toBeVisible();

  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('READER browses the list and sees a read-only detail without write actions', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await setupApi(page, context, baseURL, 'READER');
  await openUsersFromMenu(page, testInfo);

  await openUserDetail(page, 'operaciones@example.com');
  await expect(page.getByText('Tienes acceso de solo lectura.')).toBeVisible();
  await expect(page.locator('input[formcontrolname="firstName"]')).toHaveCount(0);
  await expect(page.locator('app-user-group-select')).toHaveCount(0);
  for (const action of ['Aprobar', 'Rechazar', 'Reabrir', 'Deshabilitar', 'Rehabilitar']) {
    await expect(page.getByRole('button', { name: action, exact: true })).toHaveCount(0);
  }
  await expect(page.locator('.app-user-detail__matrix-table')).toContainText('Solo lectura');
  expect(state.requests.filter((request) => request.method !== 'GET')).toEqual([]);
  await expectNoHorizontalOverflow(page);
  await expectNoSeriousAxeViolations(page);
});

test('denies access without the users role and hides the menu entry', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  await setupApi(page, context, baseURL, 'NO_ACCESS');
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await openMenuIfNeeded(page, testInfo);
  await expect(page.locator('a[href="/mantenimiento/usuarios"]')).toHaveCount(0);

  await page.goto('/mantenimiento/usuarios');
  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByText('Acceso denegado')).toBeVisible();
});

test('approves with group and optional roles, keeps submit disabled without group and updates the badge without reload', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await page.goto('/mantenimiento/usuarios/2');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
  await markPage(page);

  await page.getByRole('button', { name: 'Aprobar', exact: true }).click();
  const dialog = dialogByTitle(page, 'Aprobar usuario');
  await expect(dialog).toBeVisible();
  const submit = dialog.getByRole('button', { name: 'Aprobar', exact: true });
  await expect(submit).toBeDisabled();

  const groupSelect = dialog.getByRole('combobox', { name: 'Seleccionar grupo' });
  await groupSelect.focus();
  await page.keyboard.press('Enter');
  await page.keyboard.press('Enter');
  await expect(submit).toBeEnabled();

  const roleSelect = dialog.getByRole('combobox', { name: 'Rol en Grupos' });
  await roleSelect.click();
  await expect(page.getByRole('option', { name: 'Administrador', exact: true })).toHaveAttribute(
    'aria-disabled',
    'true',
  );
  await page.getByRole('option', { name: 'Solo lectura', exact: true }).click();
  await expectNoSeriousAxeViolations(page);

  await submit.click();
  await expect(dialogByTitle(page, 'Aprobar usuario')).toHaveCount(0);
  await expectSnackbar(page, 'Usuario aprobado.');
  await expect(page.getByRole('button', { name: 'Aprobar', exact: true })).toHaveCount(0);
  await expect(page.locator('app-user-detail')).toContainText('Aprobado');
  await expect(page.locator('app-user-detail')).toContainText('Dirección');
  const approveRequest = state.requests.find((request) => request.path.endsWith('/approve'));
  expect(approveRequest?.body).toEqual({ groupId: 1, modules: { groups: 'READER' } });
  expect(approveRequest?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  expect(
    state.requests.filter((request) => request.path === '/api/v1/users/pending-count'),
  ).not.toHaveLength(0);
  const badge = page.locator('a[href="/mantenimiento/usuarios"] .app-menu__badge');
  await expect(badge).toHaveText('1');
  await expectPageNotReloaded(page);

  await page.getByRole('link', { name: 'Volver al listado' }).click();
  await expect(page).toHaveURL(/\/mantenimiento\/usuarios$/);
  await openUserDetail(page, 'pendiente2@example.com');
  await page.getByRole('button', { name: 'Aprobar', exact: true }).click();
  const secondDialog = dialogByTitle(page, 'Aprobar usuario');
  await selectOption(
    page,
    secondDialog.getByRole('combobox', { name: 'Seleccionar grupo' }),
    'Operaciones',
  );
  await secondDialog.getByRole('button', { name: 'Aprobar', exact: true }).click();
  await expect(dialogByTitle(page, 'Aprobar usuario')).toHaveCount(0);
  const approveRequests = state.requests.filter((request) => request.path.endsWith('/approve'));
  expect(approveRequests.at(-1)?.body).toEqual({ groupId: 2, modules: {} });
  await expect(page.locator('a[href="/mantenimiento/usuarios"] .app-menu__badge')).toHaveCount(0);
  await expectNoHorizontalOverflow(page);
});

test('edits name and group with version, explains role limits and shows ROLE_EXCEEDS_OWN', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await page.goto('/mantenimiento/usuarios/3');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
  await markPage(page);

  const firstName = page.getByRole('textbox', { name: 'Nombre' });
  await firstName.focus();
  await expect(firstName).toBeFocused();
  await firstName.fill('Luis Editado');
  await page.keyboard.press('Tab');
  const lastName = page.getByRole('textbox', { name: 'Apellidos' });
  await expect(lastName).toBeFocused();
  await lastName.fill('Apellidos Editados');
  await page.getByRole('button', { name: 'Guardar nombre', exact: true }).click();
  await expectSnackbar(page, 'Usuario actualizado.');
  const updateRequest = state.requests.find((request) => request.method === 'PATCH');
  expect(updateRequest?.body).toEqual({
    firstName: 'Luis Editado',
    lastName: 'Apellidos Editados',
    version: 2,
  });
  await expect(firstName).toHaveValue('Luis Editado');
  await expect(lastName).toHaveValue('Apellidos Editados');

  const groupSelect = page.getByRole('combobox', { name: 'Seleccionar nuevo grupo' });
  await groupSelect.click();
  await expect(page.getByRole('option', { name: 'Dirección', exact: true })).toBeVisible();
  await expect(page.getByRole('option', { name: 'Operaciones', exact: true })).toBeVisible();
  await page.getByRole('option', { name: 'Dirección', exact: true }).click();
  await page.getByRole('button', { name: 'Cambiar grupo', exact: true }).click();
  await expectSnackbar(page, 'Grupo del usuario actualizado.');
  const groupRequest = state.requests.find(
    (request) => request.method === 'PUT' && request.path.endsWith('/group'),
  );
  expect(groupRequest?.body).toEqual({ groupId: 1, version: 3 });
  await expect(page.locator('app-user-detail')).toContainText('Dirección');

  const groupsRole = page.getByRole('combobox', { name: 'Rol en Grupos' });
  await groupsRole.click();
  await expect(page.getByRole('option', { name: 'Administrador', exact: true })).toHaveAttribute(
    'aria-disabled',
    'true',
  );
  await page.getByRole('option', { name: 'Solo lectura', exact: true }).click();
  await expectSnackbar(page, 'Rol actualizado.');
  const roleRequest = state.requests.find(
    (request) => request.method === 'PUT' && request.path.endsWith('/modules/groups/role'),
  );
  expect(roleRequest?.body).toEqual({ role: 'READER' });

  const mailboxRole = page.getByRole('combobox', { name: 'Rol en Correos' });
  await mailboxRole.click();
  await expect(page.getByRole('option', { name: 'Solo lectura', exact: true })).toHaveAttribute(
    'aria-disabled',
    'true',
  );
  await expect(page.getByRole('option', { name: 'Administrador', exact: true })).toHaveAttribute(
    'aria-disabled',
    'true',
  );
  await page.keyboard.press('Escape');

  state.forcedError = {
    method: 'PUT',
    pathPattern: /\/api\/v1\/users\/3\/modules\/users\/role$/,
    status: 403,
    code: 'ROLE_EXCEEDS_OWN',
  };
  await selectOption(
    page,
    page.getByRole('combobox', { name: 'Rol en Usuarios' }),
    'Sin acceso',
  );
  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByText('No puedes asignar o modificar un rol superior al tuyo.')).toBeVisible();
  await expectPageNotReloaded(page);
});

test('reloads detail and retries after OPTIMISTIC_LOCK_CONFLICT without reloading the page', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await page.goto('/mantenimiento/usuarios/7');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
  await markPage(page);

  const serverUser = findUser(state, 7);
  if (!serverUser) {
    throw new Error('Missing conflict fixture user');
  }
  serverUser.version = 8;
  serverUser.firstName = 'Actualizado';

  await page.getByRole('textbox', { name: 'Nombre' }).fill('Otro');
  await page.getByRole('button', { name: 'Guardar nombre', exact: true }).click();

  const conflictDialog = dialogByTitle(page, 'Datos desactualizados');
  await expect(conflictDialog).toBeVisible();
  await expect(conflictDialog).toContainText(
    'Otro usuario ha modificado estos datos. Recarga antes de volver a intentarlo.',
  );
  await conflictDialog.getByRole('button', { name: 'Recargar', exact: true }).click();
  await expect(conflictDialog).toHaveCount(0);
  await expect(page.getByRole('textbox', { name: 'Nombre' })).toHaveValue('Actualizado');
  expect(
    state.requests.filter((request) => request.method === 'GET' && request.path === '/api/v1/users/7'),
  ).toHaveLength(2);

  await page.getByRole('textbox', { name: 'Nombre' }).fill('Final');
  await page.getByRole('button', { name: 'Guardar nombre', exact: true }).click();
  await expectSnackbar(page, 'Usuario actualizado.');
  const patchRequests = state.requests.filter((request) => request.method === 'PATCH');
  expect(patchRequests.at(-1)?.body).toEqual({
    firstName: 'Final',
    lastName: 'Cuatro',
    version: 8,
  });
  await expectPageNotReloaded(page);
});

test('rejects, reopens with warning, explains invalid transitions and protects the last admin', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await page.goto('/mantenimiento/usuarios/2');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
  await markPage(page);

  await page.getByRole('button', { name: 'Rechazar', exact: true }).click();
  const rejectDialog = dialogByTitle(page, 'Rechazar usuario');
  await expect(rejectDialog).toContainText('El usuario pasará a estado rechazado');
  await rejectDialog.getByRole('button', { name: 'Rechazar', exact: true }).click();
  await expectSnackbar(page, 'Usuario rechazado.');
  await expect(page.locator('app-user-detail')).toContainText('Rechazado');
  await expect(page.locator('a[href="/mantenimiento/usuarios"] .app-menu__badge')).toHaveText('1');

  await page.getByRole('button', { name: 'Reabrir', exact: true }).click();
  const reopenDialog = dialogByTitle(page, 'Reabrir usuario');
  await expect(reopenDialog).toContainText('volverá a estado pendiente, sin grupo ni roles');
  await reopenDialog.getByRole('button', { name: 'Reabrir', exact: true }).click();
  await expectSnackbar(page, 'Usuario reabierto.');
  await expect(page.locator('app-user-detail')).toContainText('Pendiente');
  await expect(page.locator('app-user-detail')).toContainText('Sin grupo');
  await expect(page.locator('a[href="/mantenimiento/usuarios"] .app-menu__badge')).toHaveText('2');
  await expectPageNotReloaded(page);

  await page.goto('/mantenimiento/usuarios/5');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
  const stale = findUser(state, 5);
  if (!stale) {
    throw new Error('Missing stale fixture user');
  }
  stale.status = 'APPROVED';
  await page.getByRole('button', { name: 'Rechazar', exact: true }).click();
  await dialogByTitle(page, 'Rechazar usuario')
    .getByRole('button', { name: 'Rechazar', exact: true })
    .click();
  await expectSnackbar(page, 'No se permite ese cambio de estado desde el estado actual.');
  await expect(page).toHaveURL(/\/mantenimiento\/usuarios\/5$/);

  await page.goto('/mantenimiento/usuarios/8');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Deshabilitar', exact: true }).click();
  await dialogByTitle(page, 'Deshabilitar usuario')
    .getByRole('button', { name: 'Deshabilitar', exact: true })
    .click();
  await expectSnackbar(
    page,
    'La operación dejaría el módulo de usuarios sin administradores activos.',
  );
  await expect(page).toHaveURL(/\/mantenimiento\/usuarios\/8$/);
});

test('disables and enables a user after confirmation', async ({ page, context, baseURL }) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await page.goto('/mantenimiento/usuarios/3');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Deshabilitar', exact: true }).click();
  const disableDialog = dialogByTitle(page, 'Deshabilitar usuario');
  await expect(disableDialog).toContainText('El usuario no podrá acceder');
  await disableDialog.getByRole('button', { name: 'Deshabilitar', exact: true }).click();
  await expectSnackbar(page, 'Usuario deshabilitado.');
  await expect(page.locator('app-user-detail')).toContainText('Deshabilitado');

  await page.getByRole('button', { name: 'Rehabilitar', exact: true }).click();
  const enableDialog = dialogByTitle(page, 'Rehabilitar usuario');
  await expect(enableDialog).toContainText('recuperará su grupo y roles');
  await enableDialog.getByRole('button', { name: 'Rehabilitar', exact: true }).click();
  await expectSnackbar(page, 'Usuario rehabilitado.');
  await expect(page.locator('app-user-detail')).toContainText('Aprobado');
});

test('protects self edition and explains SELF_ROLE_REDUCTION_FORBIDDEN', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN', (draft) => {
    const actor = findUser(draft, 1);
    if (actor) {
      actor.modules = modulesFor({ users: 'READER', groups: 'READER' });
    }
  });
  await page.goto('/mantenimiento/usuarios/1');
  await expect(page.getByRole('heading', { name: 'Detalle del usuario', exact: true })).toBeVisible();
  await expect(
    page.getByRole('button', { name: 'Deshabilitar', exact: true }),
  ).toHaveCount(0);

  const usersRole = page.getByRole('combobox', { name: 'Rol en Usuarios' });
  await usersRole.click();
  await expect(page.getByRole('option', { name: 'Sin acceso', exact: true })).toHaveAttribute(
    'aria-disabled',
    'true',
  );
  await expect(page.getByRole('option', { name: 'Solo lectura', exact: true })).toHaveAttribute(
    'aria-disabled',
    'true',
  );
  state.forcedError = {
    method: 'PUT',
    pathPattern: /\/api\/v1\/users\/1\/modules\/users\/role$/,
    status: 409,
    code: 'SELF_ROLE_REDUCTION_FORBIDDEN',
  };
  await page.getByRole('option', { name: 'Administrador', exact: true }).click();
  await expectSnackbar(page, 'No puedes reducir tu propio rol en el módulo de usuarios.');
  await expect(page).toHaveURL(/\/mantenimiento\/usuarios\/1$/);
});

test('sends out-of-scope detail responses to /not-found', async ({ page, context, baseURL }) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await page.goto('/mantenimiento/usuarios/999');
  await expect(page).toHaveURL(/\/not-found$/);
  await expect(page.getByText('Página no encontrada')).toBeVisible();
  await expect(page.getByText('El recurso solicitado no existe o no está disponible.')).toBeVisible();
});
