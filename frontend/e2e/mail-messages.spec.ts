import { readFile } from 'node:fs/promises';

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

const CSRF_TOKEN = 'e2e-mail-messages-xsrf-token';

type MockRole = 'ADMIN' | 'READER' | 'NO_ACCESS';
type AttachmentStatus = 'NOT_DOWNLOADED' | 'DOWNLOADED' | 'PURGED' | 'ERROR';

interface MockAccount {
  id: number;
  name: string;
  email: string;
  groupId: number;
  status: string;
  connectedAt: string;
  createdAt: string;
  version: number;
}

interface MockAttachment {
  id: number;
  partId?: string;
  sha256?: string;
  filename: string;
  mimeType: string | null;
  sizeBytes: number;
  status: AttachmentStatus;
  downloadedAt?: string;
}

interface MockMessage {
  id: number;
  accountId: number;
  sender: string;
  recipients: string[];
  subject: string;
  receivedAt: string;
  readAt?: string;
  hasAttachments: boolean;
  snippet: string;
  attachments: MockAttachment[];
}

interface MockSyncState {
  accountId: number;
  inProgress: boolean;
  lastSyncAt: string | null;
  result: 'SUCCESS' | 'PARTIAL' | 'FAILED' | null;
  newMessagesCount: number | null;
}

interface QueuedDownloadError {
  status: number;
  code: string;
}

interface RecordedRequest {
  method: string;
  path: string;
  url: string;
  headers: Record<string, string>;
}

interface ApiState {
  role: MockRole;
  accounts: MockAccount[];
  messages: MockMessage[];
  syncStates: Map<number, MockSyncState>;
  requests: RecordedRequest[];
  downloadErrors: Map<number, QueuedDownloadError[]>;
  syncConflict: boolean;
  messagesNotFound: boolean;
  downloadDelay: number;
}

function initialAccounts(): MockAccount[] {
  return [
    {
      id: 1,
      name: 'Soporte',
      email: 'soporte@example.com',
      groupId: 1,
      status: 'CONNECTED',
      connectedAt: '2026-01-01T10:00:00Z',
      createdAt: '2025-12-01T10:00:00Z',
      version: 1,
    },
    {
      id: 2,
      name: 'Facturación',
      email: 'facturacion@example.com',
      groupId: 1,
      status: 'CONNECTED',
      connectedAt: '2026-01-02T10:00:00Z',
      createdAt: '2025-12-02T10:00:00Z',
      version: 1,
    },
  ];
}

function initialAttachments(): MockAttachment[] {
  return [
    {
      id: 1001,
      partId: 'PARTID-SECRETO-1001',
      sha256: 'SHA256-SECRETO-1001',
      filename: 'factura.pdf',
      mimeType: 'application/pdf',
      sizeBytes: 2048,
      status: 'NOT_DOWNLOADED',
    },
    {
      id: 1002,
      filename: 'recibo.txt',
      mimeType: 'text/plain',
      sizeBytes: 512,
      status: 'DOWNLOADED',
      downloadedAt: '2026-02-10T10:00:00Z',
    },
    {
      id: 1003,
      filename: 'viejo.zip',
      mimeType: 'application/zip',
      sizeBytes: 10240,
      status: 'PURGED',
    },
    {
      id: 1004,
      filename: 'roto.bin',
      mimeType: 'application/octet-stream',
      sizeBytes: 0,
      status: 'ERROR',
    },
  ];
}

function initialMessages(): MockMessage[] {
  const messages: MockMessage[] = [];
  for (let index = 1; index <= 25; index += 1) {
    const id = 100 + index;
    const received = new Date(Date.UTC(2026, 1, 10, 11, 0, 0) - (index - 1) * 3_600_000);
    messages.push({
      id,
      accountId: 1,
      sender: index === 1 ? 'alice@example.com' : `sender${index}@example.com`,
      recipients: ['soporte@example.com'],
      subject: index === 1 ? 'Factura 42' : `Mensaje ${index}`,
      receivedAt: received.toISOString(),
      readAt: index === 1 ? '2026-02-10T12:00:00Z' : undefined,
      hasAttachments: index === 1,
      snippet: `SNIPPET-SECRETO-${id}`,
      attachments: index === 1 ? initialAttachments() : [],
    });
  }
  messages.push({
    id: 201,
    accountId: 2,
    sender: 'facturacion@example.com',
    recipients: ['facturacion@example.com'],
    subject: 'Mensaje de otra cuenta',
    receivedAt: '2026-02-09T10:00:00Z',
    hasAttachments: false,
    snippet: 'SNIPPET-SECRETO-201',
    attachments: [],
  });
  return messages;
}

function initialSyncStates(): Map<number, MockSyncState> {
  return new Map<number, MockSyncState>([
    [
      1,
      {
        accountId: 1,
        inProgress: false,
        lastSyncAt: '2026-02-10T08:00:00Z',
        result: 'SUCCESS',
        newMessagesCount: 3,
      },
    ],
    [
      2,
      {
        accountId: 2,
        inProgress: false,
        lastSyncAt: '2026-02-09T08:00:00Z',
        result: 'PARTIAL',
        newMessagesCount: 0,
      },
    ],
  ]);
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

function errorPayload(
  status: number,
  code: string,
  path: string,
): Record<string, unknown> {
  return {
    timestamp: '2026-12-27T10:00:00Z',
    status,
    code,
    message: code,
    path,
  };
}

function isMobile(testInfo: TestInfo): boolean {
  return testInfo.project.name === 'mobile-chromium';
}

function normalizeText(text: string): string {
  return text.replace(/\s+/g, ' ').trim();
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

function messageDetailResponse(message: MockMessage): Record<string, unknown> {
  return {
    id: message.id,
    accountId: message.accountId,
    threadId: `thread-${message.id}`,
    sender: message.sender,
    recipients: message.recipients,
    subject: message.subject,
    receivedAt: message.receivedAt,
    readAt: message.readAt,
    hasAttachments: message.hasAttachments,
    snippet: message.snippet,
    attachments: message.attachments.map((attachment) => ({
      id: attachment.id,
      partId: attachment.partId,
      sha256: attachment.sha256,
      filename: attachment.filename,
      mimeType: attachment.mimeType,
      sizeBytes: attachment.sizeBytes,
      status: attachment.status,
      downloadedAt: attachment.downloadedAt,
    })),
  };
}

function messageListResponse(message: MockMessage): Record<string, unknown> {
  return {
    id: message.id,
    accountId: message.accountId,
    threadId: `thread-${message.id}`,
    sender: message.sender,
    recipients: message.recipients,
    subject: message.subject,
    receivedAt: message.receivedAt,
    readAt: message.readAt,
    hasAttachments: message.hasAttachments,
    snippet: message.snippet,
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
    accounts: initialAccounts(),
    messages: initialMessages(),
    syncStates: initialSyncStates(),
    requests: [],
    downloadErrors: new Map<number, QueuedDownloadError[]>(),
    syncConflict: false,
    messagesNotFound: false,
    downloadDelay: 400,
  };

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
    route.fulfill({
      status: 200,
      json: [
        {
          id: 1,
          name: 'Dirección',
          description: 'Grupo raíz visible',
          createdAt: '2026-01-01T09:00:00Z',
          version: 1,
          children: [],
        },
      ],
    }),
  );

  const handleMailboxRoute = async (route: Route): Promise<void> => {
    const request = route.request();
    const method = request.method();
    const url = new URL(request.url());
    const path = url.pathname;
    state.requests.push({
      method,
      path,
      url: request.url(),
      headers: request.headers(),
    });

    if (path === '/api/v1/mailbox/accounts' && method === 'GET') {
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const start = pageNumber * size;
      await route.fulfill({
        status: 200,
        json: {
          content: state.accounts.slice(start, start + size),
          page: pageNumber,
          size,
          totalElements: state.accounts.length,
          totalPages: Math.ceil(state.accounts.length / size),
        },
      });
      return;
    }

    const messagesMatch = /^\/api\/v1\/mailbox\/accounts\/(\d+)\/messages$/.exec(path);
    if (messagesMatch && method === 'GET') {
      if (state.messagesNotFound) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      const accountId = Number(messagesMatch[1]);
      const sender = url.searchParams.get('sender');
      const subject = url.searchParams.get('subject');
      const from = url.searchParams.get('from');
      const to = url.searchParams.get('to');
      const pageNumber = Number(url.searchParams.get('page') ?? '0');
      const size = Number(url.searchParams.get('size') ?? '20');
      const filtered = state.messages.filter((message) => {
        if (message.accountId !== accountId) {
          return false;
        }
        if (sender !== null && !message.sender.toLowerCase().includes(sender.toLowerCase())) {
          return false;
        }
        if (subject !== null && !message.subject.toLowerCase().includes(subject.toLowerCase())) {
          return false;
        }
        if (from !== null && Date.parse(message.receivedAt) < Date.parse(from)) {
          return false;
        }
        if (to !== null && Date.parse(message.receivedAt) > Date.parse(to)) {
          return false;
        }
        return true;
      });
      const start = pageNumber * size;
      await route.fulfill({
        status: 200,
        json: {
          content: filtered.slice(start, start + size).map(messageListResponse),
          page: pageNumber,
          size,
          totalElements: filtered.length,
          totalPages: Math.ceil(filtered.length / size),
        },
      });
      return;
    }

    const syncStateMatch = /^\/api\/v1\/mailbox\/accounts\/(\d+)\/sync-state$/.exec(path);
    if (syncStateMatch && method === 'GET') {
      const accountId = Number(syncStateMatch[1]);
      const syncState = state.syncStates.get(accountId) ?? {
        accountId,
        inProgress: false,
        lastSyncAt: null,
        result: null,
        newMessagesCount: null,
      };
      await route.fulfill({ status: 200, json: { ...syncState, watermark: 'w-1' } });
      return;
    }

    const syncMatch = /^\/api\/v1\/mailbox\/accounts\/(\d+)\/sync$/.exec(path);
    if (syncMatch && method === 'POST') {
      const accountId = Number(syncMatch[1]);
      if (state.syncConflict) {
        const current = state.syncStates.get(accountId);
        if (current) {
          state.syncStates.set(accountId, { ...current, inProgress: true });
        }
        await route.fulfill({
          status: 409,
          json: errorPayload(409, 'SYNC_IN_PROGRESS', path),
        });
        return;
      }
      state.syncStates.set(accountId, {
        accountId,
        inProgress: true,
        lastSyncAt: '2026-02-10T12:00:00Z',
        result: 'SUCCESS',
        newMessagesCount: 1,
      });
      state.messages.unshift({
        id: 900 + accountId,
        accountId,
        sender: 'nuevo@example.com',
        recipients: ['soporte@example.com'],
        subject: 'Nuevo correo sincronizado',
        receivedAt: '2026-02-10T12:00:00Z',
        hasAttachments: false,
        snippet: 'SNIPPET-SECRETO-NUEVO',
        attachments: [],
      });
      await route.fulfill({ status: 202, body: '' });
      return;
    }

    const messageDetailMatch = /^\/api\/v1\/mailbox\/messages\/(\d+)$/.exec(path);
    if (messageDetailMatch && method === 'GET') {
      const messageId = Number(messageDetailMatch[1]);
      const message = state.messages.find((candidate) => candidate.id === messageId);
      if (!message) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      await route.fulfill({ status: 200, json: messageDetailResponse(message) });
      return;
    }

    const downloadMatch = /^\/api\/v1\/mailbox\/attachments\/(\d+)\/download$/.exec(path);
    if (downloadMatch && method === 'POST') {
      const attachmentId = Number(downloadMatch[1]);
      await new Promise((resolve) => setTimeout(resolve, state.downloadDelay));
      const queuedErrors = state.downloadErrors.get(attachmentId);
      if (queuedErrors && queuedErrors.length > 0) {
        const next = queuedErrors.shift();
        if (next) {
          await route.fulfill({
            status: next.status,
            json: errorPayload(next.status, next.code, path),
          });
          return;
        }
      }
      let found: MockAttachment | undefined;
      for (const message of state.messages) {
        found = message.attachments.find((attachment) => attachment.id === attachmentId);
        if (found) {
          break;
        }
      }
      if (!found) {
        await route.fulfill({
          status: 404,
          json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
        });
        return;
      }
      found.status = 'DOWNLOADED';
      found.downloadedAt = '2026-02-10T12:00:00Z';
      await route.fulfill({
        status: 200,
        headers: { 'content-type': found.mimeType ?? 'application/octet-stream' },
        body: `CONTENT-${found.filename}`,
      });
      return;
    }

    await route.fulfill({
      status: 404,
      json: errorPayload(404, 'RESOURCE_NOT_FOUND', path),
    });
  };

  await page.route(/\/api\/v1\/mailbox\//, handleMailboxRoute);

  return state;
}

function requestsFor(state: ApiState, path: string): RecordedRequest[] {
  return state.requests.filter((request) => request.path === path);
}

function queryParam(page: Page, name: string): string | null {
  return new URL(page.url()).searchParams.get(name);
}

async function chooseOption(page: Page, select: Locator, optionName: string): Promise<void> {
  await select.focus();
  await page.keyboard.press('Enter');
  await page.getByRole('option', { name: optionName, exact: true }).click();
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
      const hiddenSnackBarContent = document.querySelector(
        '.mat-snack-bar-container [aria-hidden="true"]',
      );
      if (
        hiddenSnackBarContent !== null &&
        hiddenSnackBarContent.querySelector('button, a[href], input, select, textarea') !== null
      ) {
        return false;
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

async function gotoMessages(page: Page, query = '?account=1'): Promise<void> {
  await page.goto(`/mantenimiento/correo/mensajes${query}`);
  await expect(
    page.getByRole('heading', { name: 'Correos sincronizados', exact: true }),
  ).toBeVisible();
  await expect(
    page.getByRole('combobox', { name: 'Seleccionar cuenta de correo' }),
  ).toBeVisible();
}

function messageItems(page: Page, testInfo: TestInfo): Locator {
  return isMobile(testInfo)
    ? page
        .getByRole('list', { name: 'Correos sincronizados' })
        .locator('li.app-mail-messages-page__card')
    : page
        .getByRole('table', { name: 'Listado de correos sincronizados' })
        .locator('tbody tr');
}

function messageEntry(page: Page, testInfo: TestInfo, text: string): Locator {
  return messageItems(page, testInfo).filter({ hasText: text }).first();
}

async function ensureFiltersOpen(page: Page, testInfo: TestInfo): Promise<void> {
  if (!isMobile(testInfo)) {
    await expect(page.getByRole('form', { name: 'Filtros de correos' })).toBeVisible();
    return;
  }
  const form = page.getByRole('form', { name: 'Filtros de correos' });
  if (await form.isVisible().catch(() => false)) {
    return;
  }
  const toggle = page.getByRole('button', { name: 'Mostrar u ocultar filtros' });
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
  await expect(toggle).toHaveAttribute('aria-controls', 'mail-messages-filters-panel');
  await toggle.focus();
  await page.keyboard.press('Enter');
  await expect(toggle).toHaveAttribute('aria-expanded', 'true');
  await expect(form).toBeVisible();
}

function dialogOf(page: Page): Locator {
  return page.getByRole('dialog');
}

function attachmentItem(dialog: Locator, name: string): Locator {
  return dialog
    .locator('li.app-mail-message-detail__attachment')
    .filter({ hasText: name })
    .first();
}

async function downloadAttachment(
  page: Page,
  dialog: Locator,
  name: string,
  expectedProgress: string,
): Promise<{ suggestedFilename: string; path: string | null }> {
  const item = attachmentItem(dialog, name);
  const button = item.getByRole('button', { name: `Descargar el adjunto ${name}` });
  const downloadPromise = page.waitForEvent('download');
  await button.click();
  await expect(item.locator('[role="status"]')).toContainText(expectedProgress);
  await expect(button).toBeDisabled();
  const download = await downloadPromise;
  expect(await download.failure()).toBeNull();
  const path = await download.path();
  return { suggestedFilename: download.suggestedFilename(), path };
}

test('opens messages from the accounts link with selector, sync panel, list and no snippet', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await page.goto('/mantenimiento/correo');
  await expect(page.getByRole('heading', { name: 'Cuentas de correo', exact: true })).toBeVisible();
  const messagesLink = page.locator('a[href="/mantenimiento/correo/mensajes?account=1"]');
  await expect(messagesLink).toBeVisible();
  await messagesLink.click();

  await expect(page).toHaveURL(/\/mantenimiento\/correo\/mensajes\?account=1$/);
  await expect(
    page.getByRole('heading', { name: 'Correos sincronizados', exact: true }),
  ).toBeVisible();
  const accountSelect = page.getByRole('combobox', {
    name: 'Seleccionar cuenta de correo',
  });
  await expect(accountSelect).toContainText('Soporte (soporte@example.com)');

  const syncPanel = page.locator('section.app-mail-messages-page__sync');
  await expect(syncPanel).toContainText('Sincronización');
  await expect(syncPanel).toContainText('Última sincronización');
  await expect(syncPanel).toContainText('2026');
  await expect(syncPanel).toContainText('Resultado');
  await expect(syncPanel).toContainText('Correcta');
  await expect(syncPanel).toContainText('Correos nuevos');
  await expect(syncPanel).toContainText('3');
  await expect(
    syncPanel.getByRole('button', {
      name: 'Sincronizar ahora la cuenta Soporte (soporte@example.com)',
    }),
  ).toBeVisible();

  if (isMobile(testInfo)) {
    await expect(page.getByRole('table')).toHaveCount(0);
    await expect(page.getByRole('list', { name: 'Correos sincronizados' })).toBeVisible();
  } else {
    const table = page.getByRole('table', { name: 'Listado de correos sincronizados' });
    await expect(table).toBeVisible();
    for (const header of ['Remitente', 'Asunto', 'Fecha de recepción', 'Adjuntos', 'Acciones']) {
      await expect(
        table.getByRole('columnheader', { name: header, exact: true }),
      ).toBeVisible();
    }
  }

  await expect(messageItems(page, testInfo)).toHaveCount(20);
  const first = messageEntry(page, testInfo, 'Factura 42');
  await expect(first).toContainText('alice@example.com');
  await expect(first).toContainText('Con adjuntos');
  await expect(messageEntry(page, testInfo, 'Mensaje 2')).toContainText('Sin adjuntos');
  await expect(page.locator('main')).not.toContainText('SNIPPET-SECRETO');

  const initialMessages = requestsFor(state, '/api/v1/mailbox/accounts/1/messages');
  expect(initialMessages.length).toBeGreaterThanOrEqual(1);
  const params = new URL(initialMessages[0]?.url ?? '').searchParams;
  expect(params.get('page')).toBe('0');
  expect(params.get('size')).toBe('20');

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('applies and clears message filters with validation and canonical URL on reload', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await gotoMessages(page);
  await expect(messageItems(page, testInfo)).toHaveCount(20);
  await ensureFiltersOpen(page, testInfo);

  const form = page.getByRole('form', { name: 'Filtros de correos' });
  await expect(form.getByLabel('Remitente')).toBeVisible();
  await expect(form.getByLabel('Asunto')).toBeVisible();
  await expect(form.getByLabel('Desde')).toBeVisible();
  await expect(form.getByLabel('Hasta')).toBeVisible();
  const sender = form.getByLabel('Remitente');
  const subject = form.getByLabel('Asunto');
  const from = form.getByLabel('Desde');
  const to = form.getByLabel('Hasta');
  const apply = form.getByRole('button', { name: 'Aplicar' });

  await apply.focus();
  await page.keyboard.press('Tab');
  await expectFocusVisible(page);
  await page.keyboard.press('Shift+Tab');
  await expectFocusVisible(page);

  const initialRequests = requestsFor(state, '/api/v1/mailbox/accounts/1/messages').length;
  await sender.fill('x'.repeat(501));
  await apply.click();
  await expect(form.getByText('El remitente no puede superar los 500 caracteres.')).toBeVisible();
  expect(queryParam(page, 'sender')).toBeNull();
  expect(requestsFor(state, '/api/v1/mailbox/accounts/1/messages').length).toBe(initialRequests);

  await sender.fill('cualquiera');
  await subject.fill('');
  await from.fill('2026-02-10T12:00');
  await to.fill('2026-02-10T09:00');
  await apply.click();
  await expect(
    form.getByText('La fecha inicial no puede ser posterior a la fecha final.'),
  ).toBeVisible();
  expect(queryParam(page, 'from')).toBeNull();
  expect(requestsFor(state, '/api/v1/mailbox/accounts/1/messages').length).toBe(initialRequests);

  await sender.fill('alice@example.com');
  await subject.fill('Factura');
  await from.fill('2026-02-10T09:00');
  await to.fill('2026-02-10T12:00');
  const expectedFrom = localMinuteToIso('2026-02-10T09:00', false);
  const expectedTo = localMinuteToIso('2026-02-10T12:00', true);
  await apply.click();

  await expect.poll(() => queryParam(page, 'sender')).toBe('alice@example.com');
  expect(queryParam(page, 'subject')).toBe('Factura');
  expect(queryParam(page, 'from')).toBe(expectedFrom);
  expect(queryParam(page, 'to')).toBe(expectedTo);
  expect(queryParam(page, 'account')).toBe('1');
  expect(queryParam(page, 'page')).toBeNull();
  expect(queryParam(page, 'size')).toBeNull();

  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/1/messages').length,
  ).toBe(initialRequests + 1);
  const filtered = requestsFor(state, '/api/v1/mailbox/accounts/1/messages').at(-1);
  const filteredParams = new URL(filtered?.url ?? '').searchParams;
  expect(filteredParams.get('sender')).toBe('alice@example.com');
  expect(filteredParams.get('subject')).toBe('Factura');
  expect(filteredParams.get('from')).toBe(expectedFrom);
  expect(filteredParams.get('to')).toBe(expectedTo);
  expect(filteredParams.get('page')).toBe('0');
  expect(filteredParams.get('size')).toBe('20');
  await expect(messageItems(page, testInfo)).toHaveCount(1);
  await expect(messageItems(page, testInfo).first()).toContainText('Factura 42');

  await page.reload();
  await expect(
    page.getByRole('heading', { name: 'Correos sincronizados', exact: true }),
  ).toBeVisible();
  await ensureFiltersOpen(page, testInfo);
  const reloadedForm = page.getByRole('form', { name: 'Filtros de correos' });
  await expect(reloadedForm.getByLabel('Remitente')).toHaveValue('alice@example.com');
  await expect(reloadedForm.getByLabel('Asunto')).toHaveValue('Factura');
  await expect(reloadedForm.getByLabel('Desde')).toHaveValue('2026-02-10T09:00');
  await expect(reloadedForm.getByLabel('Hasta')).toHaveValue('2026-02-10T12:00');
  await expect(messageItems(page, testInfo)).toHaveCount(1);

  await reloadedForm.getByLabel('Remitente').fill('no-existe');
  await reloadedForm.getByLabel('Asunto').fill('');
  await reloadedForm.getByLabel('Desde').fill('');
  await reloadedForm.getByLabel('Hasta').fill('');
  await reloadedForm.getByRole('button', { name: 'Aplicar' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'No hay correos que coincidan' }))
    .toContainText('No hay correos que coincidan con los filtros.');

  await reloadedForm.getByRole('button', { name: 'Limpiar' }).click();
  await expect.poll(() => queryParam(page, 'sender')).toBeNull();
  expect(queryParam(page, 'subject')).toBeNull();
  expect(queryParam(page, 'from')).toBeNull();
  expect(queryParam(page, 'to')).toBeNull();
  expect(queryParam(page, 'page')).toBeNull();
  expect(queryParam(page, 'size')).toBeNull();
  expect(queryParam(page, 'account')).toBe('1');
  await expect(reloadedForm.getByLabel('Remitente')).toHaveValue('');
  await expect(reloadedForm.getByLabel('Asunto')).toHaveValue('');
  await expect(messageItems(page, testInfo)).toHaveCount(20);

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

test('paginates on the server and switches accounts preserving filters with page reset', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await gotoMessages(page, '?account=1&sender=example.com&size=10');
  await expect(messageItems(page, testInfo)).toHaveCount(10);

  const paginator = page.locator('mat-paginator').first();
  await expect(paginator).toBeVisible();
  await expect(paginator).toHaveAttribute('aria-label', 'Paginación de correos');
  expect(queryParam(page, 'page')).toBeNull();
  expect(queryParam(page, 'size')).toBe('10');

  await paginator.locator('button.mat-mdc-paginator-navigation-next').click();
  await expect.poll(() => queryParam(page, 'page')).toBe('1');
  expect(queryParam(page, 'size')).toBe('10');
  expect(queryParam(page, 'sender')).toBe('example.com');
  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/1/messages').length,
  ).toBeGreaterThanOrEqual(2);
  const secondPage = requestsFor(state, '/api/v1/mailbox/accounts/1/messages').at(-1);
  const secondParams = new URL(secondPage?.url ?? '').searchParams;
  expect(secondParams.get('page')).toBe('1');
  expect(secondParams.get('size')).toBe('10');
  expect(secondParams.get('sender')).toBe('example.com');
  await expect(messageItems(page, testInfo)).toHaveCount(10);

  const accountSelect = page.getByRole('combobox', {
    name: 'Seleccionar cuenta de correo',
  });
  await chooseOption(page, accountSelect, 'Facturación (facturacion@example.com)');

  await expect.poll(() => queryParam(page, 'account')).toBe('2');
  expect(queryParam(page, 'sender')).toBe('example.com');
  expect(queryParam(page, 'size')).toBe('10');
  expect(queryParam(page, 'page')).toBeNull();
  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/2/messages').length,
  ).toBe(1);
  const accountTwo = requestsFor(state, '/api/v1/mailbox/accounts/2/messages').at(-1);
  const accountTwoParams = new URL(accountTwo?.url ?? '').searchParams;
  expect(accountTwoParams.get('page')).toBe('0');
  expect(accountTwoParams.get('size')).toBe('10');
  expect(accountTwoParams.get('sender')).toBe('example.com');
  await expect(messageItems(page, testInfo)).toHaveCount(1);
  await expect(messageItems(page, testInfo).first()).toContainText('Mensaje de otra cuenta');
  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/2/sync-state').length,
  ).toBe(1);

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

test('opens message detail with attachment states and hides snippet, partId and sha256', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await gotoMessages(page);
  await expect(messageItems(page, testInfo)).toHaveCount(20);

  const detailButton = page.getByRole('button', {
    name: 'Ver detalle del correo Factura 42',
  });
  await detailButton.focus();
  await page.keyboard.press('Enter');
  const dialog = dialogOf(page);
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole('heading', { name: 'Detalle del correo' })).toBeVisible();

  await page.keyboard.press('Tab');
  await expectFocusVisible(page);

  await expect(dialog).toContainText('alice@example.com');
  await expect(dialog).toContainText('soporte@example.com');
  await expect(dialog).toContainText('Factura 42');
  await expect(dialog).toContainText('Fecha de recepción');
  await expect(dialog).toContainText('2026');
  await expect(dialog).toContainText('Fecha de lectura');
  await expect(dialog).toContainText('Con adjuntos');
  const dialogText = normalizeText((await dialog.textContent()) ?? '');
  expect(dialogText).not.toContain('SNIPPET-SECRETO');
  expect(dialogText).not.toContain('PARTID-SECRETO');
  expect(dialogText).not.toContain('SHA256-SECRETO');

  const attachments = dialog.locator('li.app-mail-message-detail__attachment');
  await expect(attachments).toHaveCount(4);
  const pdf = attachmentItem(dialog, 'factura.pdf');
  await expect(pdf).toContainText('application/pdf');
  await expect(pdf).toContainText('2.0 KB');
  await expect(pdf).toContainText('No descargado');
  await expect(pdf.locator('.app-mail-status')).toHaveClass(/app-mail-status--neutral/);
  await expect(
    pdf.getByRole('button', { name: 'Descargar el adjunto factura.pdf' }),
  ).toBeVisible();

  const receipt = attachmentItem(dialog, 'recibo.txt');
  await expect(receipt).toContainText('512 B');
  await expect(receipt).toContainText('Descargado');
  await expect(receipt.locator('.app-mail-status')).toHaveClass(/app-mail-status--success/);

  const purged = attachmentItem(dialog, 'viejo.zip');
  await expect(purged).toContainText('10.0 KB');
  await expect(purged).toContainText('Purgado');
  await expect(purged.locator('.app-mail-status')).toHaveClass(/app-mail-status--muted/);

  const broken = attachmentItem(dialog, 'roto.bin');
  await expect(broken).toContainText('Error');
  await expect(broken.locator('.app-mail-status')).toHaveClass(/app-mail-status--error/);

  await expectNoSeriousAxeViolations(page);
  await dialog.getByRole('button', { name: 'Cerrar', exact: true }).click();
  await expect(dialog).toBeHidden();
});

test('downloads attachments with progress per state, saves files and refreshes statuses', async ({
  page,
  context,
  baseURL,
}) => {
  await setupApi(page, context, baseURL, 'ADMIN');
  await gotoMessages(page);
  await page
    .getByRole('button', { name: 'Ver detalle del correo Factura 42' })
    .click();
  const dialog = dialogOf(page);
  await expect(dialog).toBeVisible();

  const pdfDownload = await downloadAttachment(
    page,
    dialog,
    'factura.pdf',
    'Recuperando de Gmail, puede tardar',
  );
  expect(pdfDownload.suggestedFilename).toBe('factura.pdf');
  expect(pdfDownload.path).not.toBeNull();
  if (pdfDownload.path !== null) {
    expect(await readFile(pdfDownload.path, 'utf-8')).toBe('CONTENT-factura.pdf');
  }
  const pdf = attachmentItem(dialog, 'factura.pdf');
  await expect(pdf).toContainText('Descargado');
  await expect(pdf.locator('[role="status"]')).toHaveCount(0);

  const receiptDownload = await downloadAttachment(
    page,
    dialog,
    'recibo.txt',
    'Descargando…',
  );
  expect(receiptDownload.suggestedFilename).toBe('recibo.txt');
  if (receiptDownload.path !== null) {
    expect(await readFile(receiptDownload.path, 'utf-8')).toBe('CONTENT-recibo.txt');
  }

  const purgedDownload = await downloadAttachment(
    page,
    dialog,
    'viejo.zip',
    'Recuperando de Gmail, puede tardar',
  );
  expect(purgedDownload.suggestedFilename).toBe('viejo.zip');
  const purged = attachmentItem(dialog, 'viejo.zip');
  await expect(purged).toContainText('Descargado');
  await expect(dialog).toBeVisible();

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

test('shows timeout and account unavailable download errors with working retries', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.downloadErrors.set(1001, [{ status: 504, code: 'ATTACHMENT_DOWNLOAD_TIMEOUT' }]);
  state.downloadErrors.set(1003, [{ status: 409, code: 'MAIL_ACCOUNT_NOT_AVAILABLE' }]);
  await gotoMessages(page);
  await page
    .getByRole('button', { name: 'Ver detalle del correo Factura 42' })
    .click();
  const dialog = dialogOf(page);
  await expect(dialog).toBeVisible();

  const pdf = attachmentItem(dialog, 'factura.pdf');
  await pdf.getByRole('button', { name: 'Descargar el adjunto factura.pdf' }).click();
  await expect(pdf.locator('[role="alert"]')).toContainText(
    'La descarga tardó demasiado. Vuelve a intentarlo.',
  );
  await expect(
    pdf.getByRole('button', { name: 'Descargar el adjunto factura.pdf' }),
  ).toBeEnabled();
  await expect(page.locator('mat-snack-bar-container')).toHaveCount(0);

  const retryDownload = page.waitForEvent('download');
  await pdf
    .getByRole('button', { name: 'Reintentar la descarga del adjunto factura.pdf' })
    .click();
  await expect(pdf.locator('[role="alert"]')).toHaveCount(0);
  await expect(pdf.locator('[role="status"]')).toContainText(
    'Recuperando de Gmail, puede tardar',
  );
  const download = await retryDownload;
  expect(download.suggestedFilename()).toBe('factura.pdf');
  await expect(pdf).toContainText('Descargado');
  expect(requestsFor(state, '/api/v1/mailbox/attachments/1001/download')).toHaveLength(2);
  for (const request of requestsFor(state, '/api/v1/mailbox/attachments/1001/download')) {
    expect(request.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  }

  const purged = attachmentItem(dialog, 'viejo.zip');
  await purged.getByRole('button', { name: 'Descargar el adjunto viejo.zip' }).click();
  await expect(purged.locator('[role="alert"]')).toContainText(
    'La cuenta de correo no está disponible para descargar el adjunto. Vuelve a intentarlo.',
  );
  await expect(page.locator('mat-snack-bar-container')).toHaveCount(0);
  const purgedRetry = page.waitForEvent('download');
  await purged
    .getByRole('button', { name: 'Reintentar la descarga del adjunto viejo.zip' })
    .click();
  const purgedDownload = await purgedRetry;
  expect(purgedDownload.suggestedFilename()).toBe('viejo.zip');
  await expect(purged).toContainText('Descargado');
  expect(requestsFor(state, '/api/v1/mailbox/attachments/1003/download')).toHaveLength(2);

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

test('triggers manual sync for admins, refreshes state and explains SYNC_IN_PROGRESS', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  await gotoMessages(page);
  const syncPanel = page.locator('section.app-mail-messages-page__sync');
  await expect(syncPanel).toContainText('Correcta');
  await expect(page.locator('main')).not.toContainText('Nuevo correo sincronizado');

  const afterSuccessMessages = requestsFor(
    state,
    '/api/v1/mailbox/accounts/1/messages',
  ).length;
  const afterSuccessSyncState = requestsFor(
    state,
    '/api/v1/mailbox/accounts/1/sync-state',
  ).length;
  const syncButton = page.getByRole('button', {
    name: 'Sincronizar ahora la cuenta Soporte (soporte@example.com)',
  });
  await syncButton.click();

  const syncNotice = syncPanel.locator('.app-mail-messages-page__sync-notice');
  await expect(syncNotice).toHaveAttribute('role', 'status');
  await expect(syncNotice).toContainText('Sincronización lanzada.');
  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/1/sync').length,
  ).toBe(1);
  const syncRequests = requestsFor(state, '/api/v1/mailbox/accounts/1/sync');
  expect(syncRequests[0]?.method).toBe('POST');
  expect(syncRequests[0]?.headers['x-xsrf-token']).toBe(CSRF_TOKEN);
  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/1/sync-state').length,
  ).toBe(afterSuccessSyncState + 1);
  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/1/messages').length,
  ).toBe(afterSuccessMessages + 1);
  await expect(syncPanel).toContainText('Sincronización en curso');
  await expect(syncPanel).toContainText('Correos nuevos');
  await expect(messageEntry(page, testInfo, 'Nuevo correo sincronizado')).toBeVisible();
  await expect(syncButton).toBeEnabled();

  state.syncConflict = true;
  const beforeConflictSyncState = requestsFor(
    state,
    '/api/v1/mailbox/accounts/1/sync-state',
  ).length;
  await syncButton.click();
  await expect(page.locator('mat-snack-bar-container')).toContainText(
    'Ya hay una sincronización en curso para esta cuenta. Espera a que termine.',
  );
  await expect.poll(() =>
    requestsFor(state, '/api/v1/mailbox/accounts/1/sync-state').length,
  ).toBe(beforeConflictSyncState + 1);
  await expect(syncPanel).toContainText('Sincronización en curso');
  await expect(syncButton).toBeEnabled();

  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('READER can browse messages and download attachments without sync action', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  const state = await setupApi(page, context, baseURL, 'READER');
  await gotoMessages(page);

  const readonly = page.locator('.app-mail-messages-page__readonly');
  await expect(readonly).toHaveAttribute('role', 'status');
  await expect(readonly).toContainText('Tienes acceso de solo lectura a los correos.');
  await expect(page.getByRole('button', { name: /Sincronizar ahora/ })).toHaveCount(0);
  await expect(messageItems(page, testInfo)).toHaveCount(20);

  await page
    .getByRole('button', { name: 'Ver detalle del correo Factura 42' })
    .click();
  const dialog = dialogOf(page);
  await expect(dialog).toBeVisible();
  await expect(
    dialog.getByRole('button', { name: 'Descargar el adjunto factura.pdf' }),
  ).toBeVisible();
  await expect(
    dialog.getByRole('button', { name: /Sincronizar ahora/ }),
  ).toHaveCount(0);
  await dialog.getByRole('button', { name: 'Cerrar', exact: true }).click();
  await expect(dialog).toBeHidden();

  expect(requestsFor(state, '/api/v1/mailbox/accounts/1/sync')).toEqual([]);
  expect(state.requests.every((request) => request.method === 'GET')).toBe(true);
  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
  await expectNoSeriousAxeViolations(page);
});

test('redirects to not-found when the messages API responds 404', async ({
  page,
  context,
  baseURL,
}) => {
  const state = await setupApi(page, context, baseURL, 'ADMIN');
  state.messagesNotFound = true;
  await page.goto('/mantenimiento/correo/mensajes?account=1');
  await expect(page).toHaveURL(/\/not-found$/);
  await expect(
    page.getByRole('heading', { name: 'Página no encontrada', exact: true }),
  ).toBeVisible();
  expect(requestsFor(state, '/api/v1/mailbox/accounts/1/messages').length).toBeGreaterThan(0);
});

test('mobile shows cards, collapsible filters and a phone-width detail dialog', async ({
  page,
  context,
  baseURL,
}, testInfo) => {
  test.skip(!isMobile(testInfo), 'mobile layout only');
  await setupApi(page, context, baseURL, 'ADMIN');
  await gotoMessages(page);

  await expect(page.getByRole('table')).toHaveCount(0);
  await expect(page.getByRole('list', { name: 'Correos sincronizados' })).toBeVisible();
  await expect(messageItems(page, testInfo)).toHaveCount(20);
  await expectNoHorizontalOverflow(page);

  const toggle = page.getByRole('button', { name: 'Mostrar u ocultar filtros' });
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
  await expect(page.getByRole('form', { name: 'Filtros de correos' })).toHaveCount(0);
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'true');
  await expect(page.getByRole('form', { name: 'Filtros de correos' })).toBeVisible();
  await expectNoHorizontalOverflow(page);
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
  await expectNoHorizontalOverflow(page);

  await page
    .getByRole('button', { name: 'Ver detalle del correo Factura 42' })
    .click();
  const dialog = dialogOf(page);
  await expect(dialog).toBeVisible();
  await expectNoHorizontalOverflow(page);
  const box = await dialog.boundingBox();
  expect(box).not.toBeNull();
  const viewportWidth = page.viewportSize()?.width ?? 360;
  if (box !== null) {
    expect(box.x).toBeGreaterThanOrEqual(0);
    expect(box.x + box.width).toBeLessThanOrEqual(viewportWidth + 1);
  }
  await expectNoSeriousAxeViolations(page);
  await expectNoSessionInWebStorage(page);
});
