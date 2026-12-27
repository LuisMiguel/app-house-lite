import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

type JsonValue = string | JsonObject;
interface JsonObject {
  [key: string]: JsonValue;
}

const LANGUAGES = ['es', 'en'] as const;
const FEATURES = ['errors', 'menu', 'layout', 'shared', 'auth', 'modules', 'groups', 'users'] as const;
const FALLBACK_CODES = ['UNKNOWN_CODE', 'NETWORK_ERROR', 'SERVER_ERROR'] as const;

function readTranslation(lang: (typeof LANGUAGES)[number], feature: string): JsonObject {
  const file = resolve(process.cwd(), 'public', 'i18n', lang, `${feature}.json`);
  return JSON.parse(readFileSync(file, 'utf8')) as JsonObject;
}

function extractDocumentedErrorCodes(): string[] {
  const docPath = resolve(process.cwd(), '..', 'docs', 'api', 'error-codes.md');
  const content = readFileSync(docPath, 'utf8');
  const codes = new Set<string>();

  for (const line of content.split('\n')) {
    const match = /^\|\s*`([A-Z][A-Z0-9_]*)`\s*\|/.exec(line);
    const code = match?.[1];
    if (code !== undefined) {
      codes.add(code);
    }
  }

  return [...codes];
}

function flattenKeys(value: JsonObject, prefix = ''): string[] {
  const keys: string[] = [];

  for (const [key, child] of Object.entries(value)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (typeof child === 'string') {
      keys.push(path);
    } else {
      keys.push(...flattenKeys(child, path));
    }
  }

  return keys.sort();
}

function collectEmptyKeys(value: JsonObject, prefix = ''): string[] {
  const empty: string[] = [];

  for (const [key, child] of Object.entries(value)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (typeof child === 'string') {
      if (child.trim().length === 0) {
        empty.push(path);
      }
    } else {
      empty.push(...collectEmptyKeys(child, path));
    }
  }

  return empty;
}

function getErrorTranslation(translation: JsonObject, code: string): string | undefined {
  const errors = translation['errors'];
  if (errors === undefined || typeof errors === 'string') {
    return undefined;
  }
  const value = errors[code];
  return typeof value === 'string' ? value : undefined;
}

describe('translation catalog', () => {
  it('extracts all error codes from the documented tables', () => {
    const codes = extractDocumentedErrorCodes();

    expect(codes).toEqual(
      expect.arrayContaining([
        'VALIDATION_ERROR',
        'CSRF_TOKEN_INVALID',
        'OPTIMISTIC_LOCK_CONFLICT',
        'REQUIRED',
        'ATTACHMENT_DOWNLOAD_FAILED',
        'MAIL_ACCOUNT_EMAIL_DUPLICATED',
      ]),
    );
    expect(codes.length).toBeGreaterThan(40);
  });

  it('translates every documented error code in both languages', () => {
    const codes = extractDocumentedErrorCodes();

    for (const lang of LANGUAGES) {
      const errors = readTranslation(lang, 'errors');
      for (const code of [...codes, ...FALLBACK_CODES]) {
        const value = getErrorTranslation(errors, code);
        expect(value, `errors.${code} in ${lang}`).toBeTruthy();
      }
    }
  });

  it('keeps the same key structure in Spanish and English for every feature file', () => {
    for (const feature of FEATURES) {
      const es = readTranslation('es', feature);
      const en = readTranslation('en', feature);

      expect(Object.keys(es)).toContain(feature);
      expect(flattenKeys(es)).toEqual(flattenKeys(en));
    }
  });

  it('provides non-empty translations for every key in both languages', () => {
    for (const feature of FEATURES) {
      for (const lang of LANGUAGES) {
        const translation = readTranslation(lang, feature);
        expect(collectEmptyKeys(translation), `${feature} in ${lang}`).toEqual([]);
      }
    }
  });

  it('includes the translations used by the menu, layout, table and error pages', () => {
    const expectedKeys: Record<(typeof FEATURES)[number], string[]> = {
      menu: [
        'menu.title',
        'menu.maintenance',
        'menu.users',
        'menu.groups',
        'menu.modules',
        'menu.accessLogs',
        'menu.mailbox',
        'menu.mailFilters',
        'menu.pendingUsers',
      ],
      layout: [
        'layout.appName',
        'layout.language',
        'layout.openMenu',
        'layout.languages.es',
        'layout.languages.en',
        'layout.home.title',
        'layout.home.welcome',
        'layout.home.description',
        'layout.home.greeting',
        'layout.home.modulesTitle',
        'layout.home.noModules',
        'layout.errorPages.forbiddenTitle',
        'layout.errorPages.notFoundTitle',
        'layout.errorPages.backHome',
      ],
      shared: [
        'shared.actions.retry',
        'shared.actions.cancel',
        'shared.actions.confirm',
        'shared.actions.reload',
        'shared.states.loading',
        'shared.table.label',
        'shared.table.empty',
        'shared.table.actions',
        'shared.placeholder.description',
      ],
      errors: ['errors.FORBIDDEN', 'errors.RESOURCE_NOT_FOUND', 'errors.UNKNOWN_CODE'],
      auth: [
        'auth.login.title',
        'auth.login.subtitle',
        'auth.login.googleButton',
        'auth.login.sessionExpired',
        'auth.login.errors.PENDING',
        'auth.login.errors.REJECTED',
        'auth.login.errors.DISABLED',
        'auth.login.errors.DOMAIN_NOT_ALLOWED',
        'auth.login.errors.EMAIL_NOT_VERIFIED',
        'auth.login.errors.ERROR',
        'auth.login.errors.GENERIC',
        'auth.menu.userMenu',
        'auth.menu.logout',
        'auth.user.greeting',
      ],
      modules: [
        'modules.title',
        'modules.subtitle',
        'modules.status.active',
        'modules.status.inactive',
        'modules.list.columns.code',
        'modules.list.columns.name',
        'modules.list.columns.description',
        'modules.list.columns.active',
        'modules.list.open',
        'modules.list.empty',
        'modules.detail.title',
        'modules.detail.backToList',
        'modules.detail.readOnly',
        'modules.detail.code',
        'modules.detail.name',
        'modules.detail.description',
        'modules.detail.status',
        'modules.form.name',
        'modules.form.description',
        'modules.form.active',
        'modules.form.systemProtected',
        'modules.form.save',
        'modules.form.saving',
        'modules.confirm.deactivateTitle',
        'modules.confirm.deactivateMessage',
        'modules.errors.load',
      ],
      groups: [
        'groups.title',
        'groups.subtitle',
        'groups.tree.label',
        'groups.tree.expand',
        'groups.tree.collapse',
        'groups.tree.empty',
        'groups.tree.noSelection',
        'groups.tree.loadError',
        'groups.detail.title',
        'groups.detail.backToTree',
        'groups.detail.name',
        'groups.detail.description',
        'groups.detail.createdAt',
        'groups.detail.parent',
        'groups.detail.noParent',
        'groups.detail.parentOutOfScope',
        'groups.detail.noDescription',
        'groups.actions.newChild',
        'groups.actions.edit',
        'groups.actions.move',
        'groups.actions.delete',
        'groups.form.createTitle',
        'groups.form.editTitle',
        'groups.form.name',
        'groups.form.description',
        'groups.form.create',
        'groups.form.save',
        'groups.form.saving',
        'groups.move.title',
        'groups.move.hint',
        'groups.move.treeLabel',
        'groups.move.confirm',
        'groups.move.saving',
        'groups.delete.confirmTitle',
        'groups.delete.confirmMessage',
        'groups.delete.confirm',
        'groups.users.title',
        'groups.users.label',
        'groups.users.email',
        'groups.users.name',
        'groups.users.status',
        'groups.users.empty',
        'groups.users.loadError',
        'groups.users.states.PENDING',
        'groups.users.states.APPROVED',
        'groups.users.states.REJECTED',
        'groups.users.states.DISABLED',
        'groups.users.states.UNKNOWN',
      ],
      users: [
        'users.title',
        'users.subtitle',
        'users.filters.statusLabel',
        'users.filters.statusAll',
        'users.filters.groupLabel',
        'users.filters.groupAriaLabel',
        'users.statuses.PENDING',
        'users.statuses.APPROVED',
        'users.statuses.REJECTED',
        'users.statuses.DISABLED',
        'users.statuses.UNKNOWN',
        'users.roles.NO_ACCESS',
        'users.roles.READER',
        'users.roles.ADMIN',
        'users.group.label',
        'users.group.ariaLabel',
        'users.group.all',
        'users.group.none',
        'users.lastAccess.never',
        'users.table.label',
        'users.table.email',
        'users.table.name',
        'users.table.group',
        'users.table.status',
        'users.table.lastAccess',
        'users.table.viewDetail',
        'users.table.empty',
        'users.detail.title',
        'users.detail.backToList',
        'users.detail.readOnly',
        'users.detail.lastAccessAt',
        'users.detail.name.title',
        'users.detail.name.firstName',
        'users.detail.name.lastName',
        'users.detail.groupChange.title',
        'users.detail.modules.title',
        'users.actions.approve',
        'users.actions.reject',
        'users.actions.reopen',
        'users.actions.disable',
        'users.actions.enable',
        'users.confirm.reopenMessage',
        'users.confirm.conflictMessage',
        'users.confirm.conflictReload',
        'users.approveDialog.title',
        'users.messages.error',
      ],
    };

    for (const feature of FEATURES) {
      for (const lang of LANGUAGES) {
        const keys = flattenKeys(readTranslation(lang, feature));
        for (const key of expectedKeys[feature]) {
          expect(keys, `${lang}/${feature}`).toContain(key);
        }
      }
    }
  });
});
