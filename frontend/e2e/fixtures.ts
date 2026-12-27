import { expect, type Page } from '@playwright/test';

export const TEST_USER = {
  email: 'ana.perez@example.com',
  firstName: 'Ana',
  lastName: 'Pérez',
  group: { id: 1, name: 'Administradores' },
};

export const ACTIVE_MODULES = [
  { id: 1, code: 'users', name: 'Users', description: 'Users module', active: true, role: 'ADMIN' },
  { id: 2, code: 'groups', name: 'Groups', description: 'Groups module', active: true, role: 'ADMIN' },
  { id: 3, code: 'modules', name: 'Modules', description: 'Modules module', active: true, role: 'ADMIN' },
  {
    id: 4,
    code: 'access-logs',
    name: 'Access logs',
    description: 'Access logs module',
    active: true,
    role: 'READER',
  },
  { id: 5, code: 'mailbox', name: 'Mailbox', description: 'Mailbox module', active: true, role: 'READER' },
  {
    id: 6,
    code: 'mail-filters',
    name: 'Mail filters',
    description: 'Mail filters module',
    active: true,
    role: 'ADMIN',
  },
];

const ALLOWED_STORAGE_KEYS = ['app-house-lite.language', 'app-house-lite.return-url'];

export async function expectNoHorizontalOverflow(page: Page): Promise<void> {
  const metrics = await page.evaluate(() => ({
    documentWidth: document.documentElement.scrollWidth,
    bodyWidth: document.body.scrollWidth,
    viewportWidth: window.innerWidth,
  }));
  expect(metrics.documentWidth).toBeLessThanOrEqual(metrics.viewportWidth);
  expect(metrics.bodyWidth).toBeLessThanOrEqual(metrics.viewportWidth);
}

export async function expectNoSessionInWebStorage(page: Page): Promise<void> {
  const entries = await page.evaluate(() => ({
    local: Object.entries(window.localStorage),
    session: Object.entries(window.sessionStorage),
  }));
  const allEntries = [...entries.local, ...entries.session];
  for (const [key, value] of allEntries) {
    expect(ALLOWED_STORAGE_KEYS).toContain(key);
    if (key === 'app-house-lite.return-url') {
      expect(value.startsWith('/')).toBe(true);
      expect(value.startsWith('//')).toBe(false);
    }
  }
  const serialized = JSON.stringify(allEntries);
  expect(serialized).not.toContain(TEST_USER.email);
  expect(serialized).not.toContain(TEST_USER.firstName);
  expect(serialized).not.toContain(TEST_USER.lastName);
  expect(serialized.toLowerCase()).not.toContain('jsessionid');
  expect(serialized.toLowerCase()).not.toContain('token');
}
