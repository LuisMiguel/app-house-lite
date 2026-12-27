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

const CSRF_TOKEN = 'e2e-xsrf-token';
const GROUPS_PATH = '/api/v1/groups';

type MockRole = 'ADMIN' | 'READER' | 'NO_ACCESS';
type UserStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED';

interface GroupTreeNode {
  id: number;
  name: string;
  description: string;
  parentId: number | null;
  createdAt: string;
  version: number;
  children: GroupTreeNode[];
}

interface GroupUser {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  status: UserStatus;
}

interface RecordedRequest {
  method: string;
  url: string;
  headers: Record<string, string>;
  body: unknown;
}

interface ApiState {
  tree: GroupTreeNode[];
  requests: RecordedRequest[];
  treeCalls: number;
  usersNotFoundForId: number | null;
  nextMoveError: string | null;
  nextId: number;
}

const USER_STATUSES: readonly UserStatus[] = ['PENDING', 'APPROVED', 'REJECTED', 'DISABLED'];

function initialTree(): GroupTreeNode[] {
  return [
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
          version: 2,
          children: [
            {
              id: 3,
              name: 'Soporte',
              description: 'Atención interna',
              parentId: 2,
              createdAt: '2026-03-01T08:00:00Z',
              version: 1,
              children: [],
            },
            {
              id: 4,
              name: 'Infraestructura',
              description: 'Sistemas',
              parentId: 2,
              createdAt: '2026-03-02T08:00:00Z',
              version: 1,
              children: [],
            },
          ],
        },
        {
          id: 5,
          name: 'Administración',
          description: 'Gestión administrativa',
          parentId: 1,
          createdAt: '2026-02-10T12:00:00Z',
          version: 1,
          children: [],
        },
      ],
    },
  ];
}

function findNode(nodes: GroupTreeNode[], id: number): GroupTreeNode | null {
  for (const node of nodes) {
    if (node.id === id) {
      return node;
    }
    const match = findNode(node.children, id);
    if (match !== null) {
      return match;
    }
  }
  return null;
}

function findParent(nodes: GroupTreeNode[], id: number): GroupTreeNode | null {
  for (const node of nodes) {
    if (node.children.some((child) => child.id === id)) {
      return node;
    }
    const match = findParent(node.children, id);
    if (match !== null) {
      return match;
    }
  }
  return null;
}

function containsId(node: GroupTreeNode, id: number): boolean {
  if (node.id === id) {
    return true;
  }
  return node.children.some((child) => containsId(child, id));
}

function usersForGroup(groupId: number): GroupUser[] {
  if (groupId === 3) {
    return Array.from({ length: 25 }, (_, index) => ({
      id: 300 + index,
      email: `soporte${index + 1}@example.com`,
      firstName: 'Soporte',
      lastName: `Usuario ${index + 1}`,
      status: USER_STATUSES[index % USER_STATUSES.length] ?? 'PENDING',
    }));
  }
  if (groupId === 5) {
    return [
      {
        id: 501,
        email: 'admin1@example.com',
        firstName: 'Ana',
        lastName: 'Admin',
        status: 'APPROVED',
      },
      {
        id: 502,
        email: 'admin2@example.com',
        firstName: 'Luis',
        lastName: 'Admin',
        status: 'DISABLED',
      },
    ];
  }
  return [
    {
      id: groupId * 10,
      email: `grupo${groupId}@example.com`,
      firstName: 'Usuario',
      lastName: `Grupo ${groupId}`,
      status: 'PENDING',
    },
  ];
}

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null ? (value as Record<string, unknown>) : {};
}

function asNumber(value: unknown): number | null {
  return typeof value === 'number' && Number.isInteger(value) ? value : null;
}

function errorPayload(status: number, code: string, path: string): Record<string, unknown> {
  return { status, code, message: code, details: [], fieldErrors: [], path };
}

function modulesForRole(role: MockRole): readonly Record<string, unknown>[] {
  const groups =
    role === 'NO_ACCESS'
      ? []
      : [
          {
            id: 2,
            code: 'groups',
            name: 'Groups',
            description: 'Groups module',
            active: true,
            role,
          },
        ];
  return [
    {
      id: 1,
      code: 'users',
      name: 'Users',
      description: 'Users module',
      active: true,
      role: 'ADMIN',
    },
    ...groups,
    {
      id: 3,
      code: 'modules',
      name: 'Modules',
      description: 'Modules module',
      active: true,
      role: 'ADMIN',
    },
  ];
}

async function setupApi(page: Page, role: MockRole): Promise<ApiState> {
  const state: ApiState = {
    tree: initialTree(),
    requests: [],
    treeCalls: 0,
    usersNotFoundForId: null,
    nextMoveError: null,
    nextId: 10,
  };

  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({ status: 200, json: TEST_USER }),
  );
  await page.route('**/api/v1/me/modules', (route) =>
    route.fulfill({ status: 200, json: modulesForRole(role) }),
  );
  await page.route('**/api/v1/ping', (route) => route.fulfill({ status: 204, body: '' }));

  const handleGroupsRoute = async (route: Route): Promise<void> => {
    const request = route.request();
    const method = request.method();
    const url = new URL(request.url());
    const path = url.pathname;
    const payload =
      method === 'POST' || method === 'PUT' || method === 'PATCH'
        ? asRecord(request.postDataJSON())
        : null;

    state.requests.push({
      method,
      url: `${path}${url.search}`,
      headers: request.headers(),
      body: payload,
    });

    if (path === `${GROUPS_PATH}/tree`) {
      if (method !== 'GET') {
        await route.fulfill({
          status: 405,
          json: errorPayload(405, 'METHOD_NOT_ALLOWED', path),
        });
        return;
      }
      state.treeCalls += 1;
      await route.fulfill({ status: 200, json: state.tree });
      return;
    }

    if (path === GROUPS_PATH && method === 'POST') {
      const body = payload ?? {};
      const parentId = asNumber(body['parentId']);
      const parent = parentId === null ? null : findNode(state.tree, parentId);
      if (parent === null) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      const rawName = body['name'];
      const rawDescription = body['description'];
      const created: GroupTreeNode = {
        id: state.nextId,
        name: typeof rawName === 'string' ? rawName.trim() : '',
        description: typeof rawDescription === 'string' ? rawDescription.trim() : '',
        parentId: parent.id,
        createdAt: '2026-06-01T10:00:00Z',
        version: 1,
        children: [],
      };
      state.nextId += 1;
      parent.children.push(created);
      await route.fulfill({
        status: 201,
        json: { id: created.id, name: created.name, version: created.version },
      });
      return;
    }

    const usersMatch = /^\/api\/v1\/groups\/(\d+)\/users$/.exec(path);
    if (usersMatch !== null && method === 'GET') {
      const groupId = Number(usersMatch[1]);
      const node = findNode(state.tree, groupId);
      if (node === null || state.usersNotFoundForId === groupId) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      const pageParam = Number(url.searchParams.get('page') ?? '0');
      const sizeParam = Number(url.searchParams.get('size') ?? '20');
      const all = usersForGroup(groupId);
      const start = pageParam * sizeParam;
      await route.fulfill({
        status: 200,
        json: {
          content: all.slice(start, start + sizeParam),
          page: pageParam,
          size: sizeParam,
          totalElements: all.length,
          totalPages: Math.ceil(all.length / sizeParam),
        },
      });
      return;
    }

    const parentMatch = /^\/api\/v1\/groups\/(\d+)\/parent$/.exec(path);
    if (parentMatch !== null && method === 'PUT') {
      const groupId = Number(parentMatch[1]);
      const node = findNode(state.tree, groupId);
      if (node === null) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (state.nextMoveError !== null) {
        const code = state.nextMoveError;
        state.nextMoveError = null;
        await route.fulfill({ status: 409, json: errorPayload(409, code, path) });
        return;
      }
      const body = payload ?? {};
      const version = asNumber(body['version']);
      const targetId = asNumber(body['parentId']);
      if (version !== node.version) {
        await route.fulfill({
          status: 409,
          json: errorPayload(409, 'OPTIMISTIC_LOCK_CONFLICT', path),
        });
        return;
      }
      const target = targetId === null ? null : findNode(state.tree, targetId);
      if (target === null || targetId === null) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (containsId(node, targetId)) {
        await route.fulfill({ status: 409, json: errorPayload(409, 'GROUP_CYCLE', path) });
        return;
      }
      const currentParent = findParent(state.tree, groupId);
      if (currentParent !== null) {
        currentParent.children = currentParent.children.filter((child) => child.id !== groupId);
      } else {
        state.tree = state.tree.filter((child) => child.id !== groupId);
      }
      node.parentId = target.id;
      node.version += 1;
      target.children.push(node);
      await route.fulfill({
        status: 200,
        json: { id: node.id, name: node.name, version: node.version },
      });
      return;
    }

    const groupMatch = /^\/api\/v1\/groups\/(\d+)$/.exec(path);
    if (groupMatch !== null) {
      const groupId = Number(groupMatch[1]);
      const node = findNode(state.tree, groupId);
      if (node === null) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      if (method === 'GET') {
        await route.fulfill({
          status: 200,
          json: { id: node.id, name: node.name, version: node.version },
        });
        return;
      }
      if (method === 'PUT') {
        const body = payload ?? {};
        const version = asNumber(body['version']);
        if (version !== node.version) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'OPTIMISTIC_LOCK_CONFLICT', path),
          });
          return;
        }
        const rawName = body['name'];
        const rawDescription = body['description'];
        if (typeof rawName === 'string') {
          node.name = rawName.trim();
        }
        node.description = typeof rawDescription === 'string' ? rawDescription.trim() : '';
        node.version += 1;
        await route.fulfill({
          status: 200,
          json: { id: node.id, name: node.name, version: node.version },
        });
        return;
      }
      if (method === 'DELETE') {
        if (node.children.length > 0) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'GROUP_HAS_CHILDREN', path),
          });
          return;
        }
        if (node.id === 5) {
          await route.fulfill({
            status: 409,
            json: errorPayload(409, 'GROUP_HAS_USERS', path),
          });
          return;
        }
        const parent = findParent(state.tree, groupId);
        if (parent !== null) {
          parent.children = parent.children.filter((child) => child.id !== groupId);
        } else {
          state.tree = state.tree.filter((child) => child.id !== groupId);
        }
        await route.fulfill({ status: 204, body: '' });
        return;
      }
    }

    await route.fulfill({
      status: 404,
      json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
    });
  };

  await page.route('**/api/v1/groups', handleGroupsRoute);
  await page.route('**/api/v1/groups/**', handleGroupsRoute);

  return state;
}

async function prepare(
  page: Page,
  context: BrowserContext,
  baseURL: string | undefined,
  role: MockRole,
): Promise<ApiState> {
  await context.addCookies([
    { name: 'XSRF-TOKEN', value: CSRF_TOKEN, url: baseURL ?? 'http://localhost:4200' },
  ]);
  return setupApi(page, role);
}

function isMobileProject(testInfo: TestInfo): boolean {
  return testInfo.project.name === 'mobile-chromium';
}

function groupsTree(page: Page): Locator {
  return page.locator('mat-tree[aria-label="Árbol de grupos"]');
}

function nodeLabel(page: Page, name: string): Locator {
  return groupsTree(page).getByRole('button', { name, exact: true });
}

async function openGroupsFromMenu(page: Page, testInfo: TestInfo): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  if (isMobileProject(testInfo)) {
    await page.getByRole('button', { name: 'Abrir menú' }).click();
    await expect(page.locator('mat-sidenav')).toHaveClass(/mat-drawer-opened/);
  }
  await page
    .getByRole('navigation', { name: 'Menú principal' })
    .getByRole('link', { name: 'Grupos', exact: true })
    .click();
  await expect(page).toHaveURL(/\/mantenimiento\/grupos$/);
  await expect(page.getByRole('heading', { name: 'Grupos', exact: true })).toBeVisible();
  await expect(groupsTree(page)).toBeVisible();
}

async function toggleExpand(page: Page, name: string): Promise<void> {
  await groupsTree(page)
    .getByRole('button', { name: `Expandir ${name}`, exact: true })
    .click();
}

async function selectNode(page: Page, name: string): Promise<void> {
  await nodeLabel(page, name).click();
}

function dialogByTitle(page: Page, title: string): Locator {
  return page
    .locator('mat-dialog-container')
    .filter({ has: page.getByRole('heading', { name: title, exact: true }) });
}

async function expectSnackbar(page: Page, text: string): Promise<void> {
  await expect(page.locator('mat-snack-bar-container').filter({ hasText: text })).toBeVisible();
}

async function markPage(page: Page): Promise<void> {
  await page.evaluate(() => {
    (window as Window & { __groupsNoReload?: string }).__groupsNoReload = 'yes';
  });
}

async function expectPageNotReloaded(page: Page): Promise<void> {
  const marker = await page.evaluate(
    () => (window as Window & { __groupsNoReload?: string }).__groupsNoReload ?? null,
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

test('READER browses the tree, paginated users and sees no write actions', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await prepare(page, context, baseURL, 'READER');
  await openGroupsFromMenu(page, testInfo);

  await expect(nodeLabel(page, 'Operaciones')).toBeVisible();
  await expect(nodeLabel(page, 'Administración')).toBeVisible();
  await expect(nodeLabel(page, 'Soporte')).toHaveCount(0);

  await toggleExpand(page, 'Operaciones');
  await expect(nodeLabel(page, 'Soporte')).toBeVisible();
  await expect(nodeLabel(page, 'Infraestructura')).toBeVisible();

  await selectNode(page, 'Soporte');
  const detail = page.locator('app-group-detail');
  await expect(page.getByRole('heading', { name: 'Detalle del grupo' })).toBeVisible();
  await expect(detail).toContainText('Soporte');
  await expect(detail).toContainText('Atención interna');
  await expect(detail).toContainText('Operaciones');

  const users = page.locator('app-group-users');
  await expect(users).toContainText('soporte1@example.com');
  await expect(users).toContainText('Pendiente');
  const initialUsersRequest = state.requests.find((request) =>
    request.url.startsWith('/api/v1/groups/3/users?'),
  );
  expect(initialUsersRequest?.url).toContain('page=0');
  expect(initialUsersRequest?.url).toContain('size=20');

  const nextButton = page.locator('.mat-mdc-paginator-navigation-next');
  await expect(nextButton).toBeEnabled();
  await nextButton.click();
  await expect(users).toContainText('soporte21@example.com');
  const pageOneRequest = state.requests
    .filter((request) => request.url.startsWith('/api/v1/groups/3/users?'))
    .at(-1);
  expect(pageOneRequest?.url).toContain('page=1');
  expect(pageOneRequest?.url).toContain('size=20');

  for (const action of ['Nuevo subgrupo', 'Editar', 'Mover', 'Eliminar']) {
    await expect(page.getByRole('button', { name: action, exact: true })).toHaveCount(0);
  }
  expect(state.requests.filter((request) => request.method !== 'GET')).toEqual([]);

  await expectNoSeriousAxeViolations(page);
  await expectNoHorizontalOverflow(page);

  if (isMobileProject(testInfo)) {
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
    await expect(groupsTree(page)).toBeVisible();
    await expect(nodeLabel(page, 'Soporte')).toBeVisible();
    await expect(groupsTree(page).locator('mat-nested-tree-node[aria-selected="true"]')).toContainText(
      'Soporte',
    );
  }
});

test('ADMIN creates a subgroup and refreshes the tree without reloading preserving selection and expansion', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await prepare(page, context, baseURL, 'ADMIN');
  await openGroupsFromMenu(page, testInfo);
  await markPage(page);

  await toggleExpand(page, 'Operaciones');
  await selectNode(page, 'Operaciones');
  const detail = page.locator('app-group-detail');
  await expect(detail).toContainText('Operaciones');

  await page.getByRole('button', { name: 'Nuevo subgrupo', exact: true }).click();
  const createDialog = dialogByTitle(page, 'Nuevo subgrupo');
  await expect(createDialog).toBeVisible();
  await createDialog.getByLabel('Nombre').fill('Calidad');
  await createDialog.getByLabel('Descripción').fill('Aseguramiento de calidad');
  await createDialog.getByRole('button', { name: 'Crear', exact: true }).click();
  await expect(createDialog).toHaveCount(0);

  await expect.poll(() => state.treeCalls).toBe(2);
  const postRequest = state.requests.find((request) => request.method === 'POST');
  expect(postRequest).toBeDefined();
  expect(postRequest?.body).toEqual({
    name: 'Calidad',
    description: 'Aseguramiento de calidad',
    parentId: 2,
  });
  expect(postRequest?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);

  await expect(detail).toContainText('Operaciones');
  if (isMobileProject(testInfo)) {
    await expect(groupsTree(page)).toHaveCount(0);
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
  }
  await expect(groupsTree(page)).toBeVisible();
  await expect(nodeLabel(page, 'Calidad')).toBeVisible();
  await expect(nodeLabel(page, 'Soporte')).toBeVisible();
  await expect(groupsTree(page).locator('mat-nested-tree-node[aria-selected="true"]')).toContainText(
    'Operaciones',
  );
  await expectPageNotReloaded(page);
  await expectNoHorizontalOverflow(page);
});

test('ADMIN edits with version and resolves OPTIMISTIC_LOCK_CONFLICT by reloading version and retrying', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await prepare(page, context, baseURL, 'ADMIN');
  await openGroupsFromMenu(page, testInfo);
  await markPage(page);

  await toggleExpand(page, 'Operaciones');
  await selectNode(page, 'Soporte');
  await page.getByRole('button', { name: 'Editar', exact: true }).click();
  const editDialog = dialogByTitle(page, 'Editar grupo');
  await expect(editDialog).toBeVisible();
  const nameInput = editDialog.locator('input[type="text"]');
  await expect(nameInput).toHaveValue('Soporte');
  await nameInput.fill('Soporte técnico');

  const serverNode = findNode(state.tree, 3);
  expect(serverNode).not.toBeNull();
  if (serverNode !== null) {
    serverNode.version = 2;
  }

  await editDialog.getByRole('button', { name: 'Guardar', exact: true }).click();
  const conflictDialog = dialogByTitle(page, 'Datos desactualizados');
  await expect(conflictDialog).toBeVisible();
  await expect(conflictDialog).toContainText(
    'Otro usuario ha modificado estos datos. Recarga antes de volver a intentarlo.',
  );
  await conflictDialog.getByRole('button', { name: 'Recargar', exact: true }).click();
  await expect(conflictDialog).toHaveCount(0);
  await expect
    .poll(() =>
      state.requests.some(
        (request) => request.method === 'GET' && request.url === '/api/v1/groups/3',
      ),
    )
    .toBe(true);

  await expect(editDialog).toBeVisible();
  await expect(nameInput).toHaveValue('Soporte técnico');
  await editDialog.getByRole('button', { name: 'Guardar', exact: true }).click();
  await expect(editDialog).toHaveCount(0);
  await expect.poll(() => state.treeCalls).toBe(2);

  const updates = state.requests.filter(
    (request) => request.method === 'PUT' && request.url === '/api/v1/groups/3',
  );
  expect(updates).toHaveLength(2);
  expect(updates[0]?.body).toEqual({
    name: 'Soporte técnico',
    description: 'Atención interna',
    version: 1,
  });
  expect(updates[1]?.body).toEqual({
    name: 'Soporte técnico',
    description: 'Atención interna',
    version: 2,
  });
  for (const update of updates) {
    expect(update.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  }

  const detail = page.locator('app-group-detail');
  await expect(detail).toContainText('Soporte técnico');
  if (isMobileProject(testInfo)) {
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
  }
  await expect(groupsTree(page)).toBeVisible();
  await expect(nodeLabel(page, 'Soporte técnico')).toBeVisible();
  await expect(groupsTree(page).locator('mat-nested-tree-node[aria-selected="true"]')).toContainText(
    'Soporte técnico',
  );
  await expectPageNotReloaded(page);
  await expectNoHorizontalOverflow(page);
});

test('ADMIN moves a group with itself and descendants disabled and sees backend GROUP_CYCLE rejection', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await prepare(page, context, baseURL, 'ADMIN');
  await openGroupsFromMenu(page, testInfo);
  await markPage(page);

  await toggleExpand(page, 'Operaciones');
  await selectNode(page, 'Operaciones');
  await page.getByRole('button', { name: 'Mover', exact: true }).click();
  const moveDialog = dialogByTitle(page, 'Mover grupo');
  await expect(moveDialog).toBeVisible();
  const destinationTree = moveDialog.locator('mat-tree[aria-label="Grupos de destino"]');
  await expect(destinationTree).toBeVisible();

  await expect(
    destinationTree.getByRole('button', { name: 'Operaciones', exact: true }),
  ).toBeDisabled();
  await expect(
    destinationTree.getByRole('button', { name: 'Soporte', exact: true }),
  ).toBeDisabled();
  await expect(
    destinationTree.getByRole('button', { name: 'Infraestructura', exact: true }),
  ).toBeDisabled();
  await expect(
    destinationTree.getByRole('button', { name: 'Administración', exact: true }),
  ).toBeEnabled();
  await expect(
    destinationTree.getByRole('button', { name: 'Dirección', exact: true }),
  ).toBeEnabled();

  const confirmButton = moveDialog.getByRole('button', { name: 'Mover', exact: true });
  await expect(confirmButton).toBeDisabled();
  await destinationTree
    .getByRole('button', { name: 'Administración', exact: true })
    .click();
  await expect(confirmButton).toBeEnabled();

  state.nextMoveError = 'GROUP_CYCLE';
  await confirmButton.click();
  await expectSnackbar(
    page,
    'Un grupo no puede moverse dentro de sí mismo ni de sus descendientes.',
  );
  await expect(moveDialog).toBeVisible();
  await expect(confirmButton).toBeEnabled();

  await confirmButton.click();
  await expect(moveDialog).toHaveCount(0);
  await expect.poll(() => state.treeCalls).toBe(2);

  const moves = state.requests.filter(
    (request) => request.method === 'PUT' && request.url === '/api/v1/groups/2/parent',
  );
  expect(moves).toHaveLength(2);
  expect(moves[0]?.body).toEqual({ parentId: 5, version: 2 });
  expect(moves[1]?.body).toEqual({ parentId: 5, version: 2 });
  for (const move of moves) {
    expect(move.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  }

  const detail = page.locator('app-group-detail');
  await expect(detail).toContainText('Operaciones');
  await expect(detail).toContainText('Administración');
  await expectPageNotReloaded(page);

  if (isMobileProject(testInfo)) {
    await expect(groupsTree(page)).toHaveCount(0);
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
  }
  await expect(groupsTree(page)).toBeVisible();
  await expect(nodeLabel(page, 'Operaciones')).toBeVisible();
  await expect(nodeLabel(page, 'Soporte')).toBeVisible();
  await expect(groupsTree(page).locator('mat-nested-tree-node[aria-selected="true"]')).toContainText(
    'Operaciones',
  );
  await expectNoHorizontalOverflow(page);
});

test('ADMIN sees GROUP_HAS_CHILDREN and GROUP_HAS_USERS when deletion is rejected', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await prepare(page, context, baseURL, 'ADMIN');
  await openGroupsFromMenu(page, testInfo);

  await toggleExpand(page, 'Operaciones');
  await selectNode(page, 'Operaciones');
  await page.getByRole('button', { name: 'Eliminar', exact: true }).click();
  let confirmDialog = dialogByTitle(page, 'Eliminar grupo');
  await expect(confirmDialog).toBeVisible();
  await expect(confirmDialog).toContainText(
    '¿Seguro que quieres eliminar este grupo? Esta acción no se puede deshacer.',
  );
  await confirmDialog.getByRole('button', { name: 'Eliminar', exact: true }).click();
  await expect(confirmDialog).toHaveCount(0);
  await expectSnackbar(page, 'No se puede eliminar un grupo que contiene subgrupos.');

  if (isMobileProject(testInfo)) {
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
  }
  await selectNode(page, 'Administración');
  await page.getByRole('button', { name: 'Eliminar', exact: true }).click();
  confirmDialog = dialogByTitle(page, 'Eliminar grupo');
  await expect(confirmDialog).toBeVisible();
  await confirmDialog.getByRole('button', { name: 'Eliminar', exact: true }).click();
  await expect(confirmDialog).toHaveCount(0);
  await expectSnackbar(page, 'No se puede eliminar un grupo que tiene usuarios asignados.');

  const deletes = state.requests.filter((request) => request.method === 'DELETE');
  expect(deletes.map((request) => request.url)).toEqual([
    '/api/v1/groups/2',
    '/api/v1/groups/5',
  ]);
  for (const request of deletes) {
    expect(request.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  }
  expect(state.treeCalls).toBe(1);
});

test('ADMIN sees root without move or delete and the mobile detail returns to the preserved tree', async (
  { page, context, baseURL },
  testInfo,
) => {
  await prepare(page, context, baseURL, 'ADMIN');
  await openGroupsFromMenu(page, testInfo);

  await selectNode(page, 'Dirección');
  const detail = page.locator('app-group-detail');
  await expect(detail).toContainText('Dirección');
  await expect(detail).toContainText('Sin grupo padre');
  await expect(page.getByRole('button', { name: 'Nuevo subgrupo', exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Editar', exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Mover', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Eliminar', exact: true })).toHaveCount(0);

  if (isMobileProject(testInfo)) {
    await expect(groupsTree(page)).toHaveCount(0);
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
    await expect(groupsTree(page)).toBeVisible();
  }
  await toggleExpand(page, 'Operaciones');
  await selectNode(page, 'Soporte');
  await expect(detail).toContainText('Soporte');
  if (isMobileProject(testInfo)) {
    await expect(groupsTree(page)).toHaveCount(0);
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
  }
  await expect(groupsTree(page)).toBeVisible();
  await expect(nodeLabel(page, 'Soporte')).toBeVisible();
  await expect(groupsTree(page).locator('mat-nested-tree-node[aria-selected="true"]')).toContainText(
    'Soporte',
  );
  await expectNoHorizontalOverflow(page);
});

test('keyboard expands and activates tree nodes with no serious axe violations', async (
  { page, context, baseURL },
  testInfo,
) => {
  await prepare(page, context, baseURL, 'READER');
  await openGroupsFromMenu(page, testInfo);
  await expectNoSeriousAxeViolations(page);

  const rootItem = groupsTree(page).locator('mat-nested-tree-node').first();
  await rootItem.focus();
  await expect(rootItem).toBeFocused();
  await page.keyboard.press('ArrowDown');

  const operationsItem = groupsTree(page).locator('mat-nested-tree-node[aria-level="2"]').first();
  await expect(operationsItem).toBeFocused();
  await page.keyboard.press('ArrowRight');
  await expect(operationsItem).toHaveAttribute('aria-expanded', 'true');
  const supportItem = groupsTree(page).locator('mat-nested-tree-node[aria-level="3"]').first();
  await expect(supportItem).toBeVisible();

  await page.keyboard.press('ArrowDown');
  await expect(supportItem).toBeFocused();
  await expect(supportItem).toContainText('Soporte');
  await page.keyboard.press('Enter');

  await expect(page.getByRole('heading', { name: 'Detalle del grupo' })).toBeVisible();
  await expect(page.locator('app-group-detail')).toContainText('Soporte');
  await expectNoSeriousAxeViolations(page);

  if (isMobileProject(testInfo)) {
    await expect(groupsTree(page)).toHaveCount(0);
    await page.getByRole('button', { name: 'Volver al árbol' }).click();
  }
  await expect(groupsTree(page)).toBeVisible();
  await expect(nodeLabel(page, 'Soporte')).toBeVisible();
  await expect(groupsTree(page).locator('mat-nested-tree-node[aria-selected="true"]')).toContainText(
    'Soporte',
  );
});

test('a group users 404 navigates to the uniform not found page', async (
  { page, context, baseURL },
  testInfo,
) => {
  const state = await prepare(page, context, baseURL, 'ADMIN');
  await openGroupsFromMenu(page, testInfo);

  await toggleExpand(page, 'Operaciones');
  state.usersNotFoundForId = 3;
  await selectNode(page, 'Soporte');

  await expect(page).toHaveURL(/\/not-found$/);
  await expect(page.getByRole('heading', { name: 'Página no encontrada' })).toBeVisible();
});

test('a user without groups access does not see the menu entry and is redirected to forbidden', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await prepare(page, context, baseURL, 'NO_ACCESS');
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await expect(
    page
      .getByRole('navigation', { name: 'Menú principal' })
      .getByRole('link', { name: 'Grupos', exact: true }),
  ).toHaveCount(0);

  await page.goto('/mantenimiento/grupos');
  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByRole('heading', { name: 'Acceso denegado' })).toBeVisible();
  expect(state.requests).toEqual([]);
});
