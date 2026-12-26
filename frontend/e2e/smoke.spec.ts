import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

const ACTIVE_MODULES = [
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

async function mockModules(page: Page): Promise<void> {
  await page.route('**/api/v1/me/modules', async (route) => {
    await route.fulfill({ status: 200, json: ACTIVE_MODULES });
  });
}

async function openHome(page: Page): Promise<void> {
  await mockModules(page);
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await expect(page.locator('a.app-menu__link')).toHaveCount(ACTIVE_MODULES.length);
}

async function horizontalOverflow(page: Page): Promise<{ documentWidth: number; bodyWidth: number; viewportWidth: number }> {
  return page.evaluate(() => ({
    documentWidth: document.documentElement.scrollWidth,
    bodyWidth: document.body.scrollWidth,
    viewportWidth: window.innerWidth,
  }));
}

test('boots with responsive navigation without horizontal overflow at 360px', async ({ page }, testInfo) => {
  await openHome(page);

  const isMobile = testInfo.project.name === 'mobile-chromium';
  const sidenav = page.locator('mat-sidenav');
  const navigation = page.getByRole('navigation', { name: 'Menú principal' });

  if (isMobile) {
    await expect(sidenav).toHaveClass(/mat-drawer-over/);
    await expect(sidenav).not.toHaveClass(/mat-drawer-opened/);
    await expect(navigation).toBeHidden();

    const initialOverflow = await horizontalOverflow(page);
    expect(initialOverflow.documentWidth).toBeLessThanOrEqual(initialOverflow.viewportWidth);
    expect(initialOverflow.bodyWidth).toBeLessThanOrEqual(initialOverflow.viewportWidth);

    await page.getByRole('button', { name: 'Abrir menú' }).click();
    await expect(sidenav).toHaveClass(/mat-drawer-opened/);
    await expect(navigation).toBeVisible();
    await expect(page.getByRole('link', { name: 'Usuarios' })).toBeVisible();

    const openOverflow = await horizontalOverflow(page);
    expect(openOverflow.documentWidth).toBeLessThanOrEqual(openOverflow.viewportWidth);

    await page.getByRole('link', { name: 'Usuarios' }).click();
    await expect(page).toHaveURL(/\/users$/);
    await expect(sidenav).not.toHaveClass(/mat-drawer-opened/);
    return;
  }

  await expect(sidenav).toHaveClass(/mat-drawer-side/);
  await expect(sidenav).toHaveClass(/mat-drawer-opened/);
  await expect(page.getByRole('button', { name: 'Abrir menú' })).toHaveCount(0);
  await expect(navigation).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Mantenimiento' })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Usuarios' })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Filtros de correo' })).toBeVisible();
});

test('has no serious or critical axe violations', async ({ page }, testInfo) => {
  await openHome(page);
  if (testInfo.project.name === 'mobile-chromium') {
    await page.getByRole('button', { name: 'Abrir menú' }).click();
    await expect(page.locator('mat-sidenav')).toHaveClass(/mat-drawer-opened/);
  }

  const results = await new AxeBuilder({ page }).analyze();
  const blocking = results.violations.filter(
    (violation) => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(blocking).toEqual([]);
});
