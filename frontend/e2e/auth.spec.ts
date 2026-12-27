import { expect, test, type Page } from '@playwright/test';

import {
  ACTIVE_MODULES,
  TEST_USER,
  expectNoHorizontalOverflow,
  expectNoSessionInWebStorage,
} from './fixtures';

const UNAUTHORIZED_BODY = { code: 'UNAUTHORIZED' };

const DENIED_ERRORS = [
  { code: 'PENDING', message: 'Tu cuenta está pendiente de aprobación.' },
  { code: 'REJECTED', message: 'Tu solicitud de acceso ha sido rechazada.' },
  { code: 'DISABLED', message: 'Tu cuenta está deshabilitada.' },
  { code: 'DOMAIN_NOT_ALLOWED', message: 'Tu dominio de correo no está permitido.' },
  { code: 'EMAIL_NOT_VERIFIED', message: 'Tu correo electrónico no está verificado.' },
];

async function mockAnonymousSession(page: Page): Promise<void> {
  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({ status: 401, json: UNAUTHORIZED_BODY }),
  );
}

async function mockAuthenticatedSession(page: Page): Promise<void> {
  await page.route('**/api/v1/auth/me', (route) =>
    route.fulfill({ status: 200, json: TEST_USER }),
  );
}

async function mockModules(page: Page): Promise<void> {
  await page.route('**/api/v1/me/modules', (route) =>
    route.fulfill({ status: 200, json: ACTIVE_MODULES }),
  );
}

async function mockGoogleRedirect(page: Page, location: string): Promise<void> {
  await page.route('**/oauth2/authorization/google', (route) =>
    route.fulfill({ status: 302, headers: { location } }),
  );
}

test('signs in with Google: 302 to home, /auth/me 200 and greets the user', async ({ page }) => {
  let authenticated = false;
  await page.route('**/api/v1/auth/me', (route) =>
    authenticated
      ? route.fulfill({ status: 200, json: TEST_USER })
      : route.fulfill({ status: 401, json: UNAUTHORIZED_BODY }),
  );
  await mockModules(page);
  await page.route('**/oauth2/authorization/google', (route) => {
    authenticated = true;
    return route.fulfill({ status: 302, headers: { location: '/' } });
  });

  await page.goto('/login');
  await expect(page.getByRole('heading', { name: 'Inicia sesión' })).toBeVisible();
  await expectNoHorizontalOverflow(page);

  const googleLink = page.getByRole('link', { name: 'Entrar con Google' });
  await expect(googleLink).toBeVisible();
  await googleLink.click();

  await expect(page).toHaveURL(/localhost:4200\/$/);
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await expect(page.getByText('Hola, Ana Pérez')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Menú de usuario' })).toContainText('Ana Pérez');
  await expect(page.locator('a.app-menu__link')).toHaveCount(ACTIVE_MODULES.length);
  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

for (const { code, message } of DENIED_ERRORS) {
  test(`rejects sign-in with ${code}: 302 to /login?error and translated message`, async ({
    page,
  }) => {
    await mockAnonymousSession(page);
    await mockModules(page);
    await mockGoogleRedirect(page, `/login?error=${code}`);

    await page.goto('/login');
    const googleLink = page.getByRole('link', { name: 'Entrar con Google' });
    await expect(googleLink).toBeVisible();
    await expectNoHorizontalOverflow(page);

    await googleLink.click();

    await expect(page).toHaveURL(new RegExp(`/login\\?error=${code}$`));
    await expect(page.getByRole('heading', { name: 'Inicia sesión' })).toBeVisible();
    await expect(page.getByRole('alert')).toHaveText(message);
    await expect(googleLink).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Inicio' })).toHaveCount(0);
    await expectNoHorizontalOverflow(page);
    await expectNoSessionInWebStorage(page);
  });
}

test('shows expired session notice when a later request returns 401', async ({ page }) => {
  await mockAuthenticatedSession(page);
  await page.route('**/api/v1/me/modules', (route) =>
    route.fulfill({ status: 401, json: UNAUTHORIZED_BODY }),
  );

  await page.goto('/');

  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole('alert')).toHaveText(
    'Tu sesión ha caducado. Vuelve a iniciar sesión.',
  );
  await expect(page.getByRole('link', { name: 'Entrar con Google' })).toBeVisible();
  await expectNoHorizontalOverflow(page);
  await expectNoSessionInWebStorage(page);
});

test('logs out with XSRF token, accepts 204 and returns to /login without session', async ({
  page,
  context,
  baseURL,
}) => {
  const csrfToken = 'e2e-xsrf-token';
  await context.addCookies([
    { name: 'XSRF-TOKEN', value: csrfToken, url: baseURL ?? 'http://localhost:4200' },
  ]);

  let sessionActive = true;
  await page.route('**/api/v1/auth/me', (route) =>
    sessionActive
      ? route.fulfill({ status: 200, json: TEST_USER })
      : route.fulfill({ status: 401, json: UNAUTHORIZED_BODY }),
  );
  await mockModules(page);

  let logoutRequest: { method: string; header: string | undefined } | null = null;
  await page.route('**/api/v1/auth/logout', async (route) => {
    const request = route.request();
    logoutRequest = {
      method: request.method(),
      header: request.headers()['x-xsrf-token'],
    };
    sessionActive = false;
    await route.fulfill({ status: 204 });
  });

  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Inicio' })).toBeVisible();
  await expectNoHorizontalOverflow(page);

  await page.getByRole('button', { name: 'Menú de usuario' }).click();
  await expect(page.getByRole('menuitem', { name: 'Cerrar sesión' })).toBeVisible();
  await expectNoHorizontalOverflow(page);
  await page.getByRole('menuitem', { name: 'Cerrar sesión' }).click();

  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole('link', { name: 'Entrar con Google' })).toBeVisible();
  expect(logoutRequest).toEqual({ method: 'POST', header: csrfToken });
  await expectNoSessionInWebStorage(page);

  await page.goto('/');
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole('link', { name: 'Entrar con Google' })).toBeVisible();
});
