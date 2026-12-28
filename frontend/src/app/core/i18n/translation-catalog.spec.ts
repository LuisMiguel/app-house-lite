import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import {
  ACCESS_LOG_TYPES,
  AUDIT_ACTIONS,
  AUDIT_ENTITY_TYPES,
} from '../../features/logs/audit-catalog';
import {
  MAIL_ACCOUNT_ERROR_REASONS,
  MAIL_ACCOUNT_STATUSES,
} from '../../features/mailbox/mail-account';
import {
  MAIL_ATTACHMENT_STATUSES,
  MAIL_SYNC_RESULTS,
} from '../../features/mailbox/mail-message';
import {
  MAIL_FILTER_ATTACHMENT_STATES,
  MAIL_FILTER_CRITERION_MODES,
  MAIL_FILTER_PERIODICITY_UNITS,
  mailFilterAttachmentStateKey,
  mailFilterCriterionModeKey,
  mailFilterStatusKey,
  periodicityLabel,
  periodicityUnitKey,
} from '../../features/mail-filters/mail-filter';

type JsonValue = string | JsonObject;
interface JsonObject {
  [key: string]: JsonValue;
}

const LANGUAGES = ['es', 'en'] as const;
const FEATURES = [
  'errors',
  'menu',
  'layout',
  'shared',
  'auth',
  'modules',
  'groups',
  'users',
  'logs',
  'mailbox',
  'mail-filters',
] as const;
const FALLBACK_CODES = ['UNKNOWN_CODE', 'NETWORK_ERROR', 'SERVER_ERROR'] as const;

function featureNamespace(feature: (typeof FEATURES)[number]): string {
  return feature === 'mail-filters' ? 'mailFilters' : feature;
}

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

function extractDocumentedAuditActions(): string[] {
  const docPath = resolve(process.cwd(), '..', 'docs', 'api', 'audit-actions.md');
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

function getNestedTranslation(
  root: JsonObject,
  section: string,
  code: string,
): string | undefined {
  const group = root[section];
  if (group === undefined || typeof group === 'string') {
    return undefined;
  }
  const value = group[code];
  return typeof value === 'string' ? value : undefined;
}

function getErrorTranslation(translation: JsonObject, code: string): string | undefined {
  return getNestedTranslation(translation, 'errors', code);
}

function getLogsTranslation(
  translation: JsonObject,
  section: string,
  code: string,
): string | undefined {
  const logs = translation['logs'];
  if (logs === undefined || typeof logs === 'string') {
    return undefined;
  }
  return getNestedTranslation(logs, section, code);
}

function getMailboxTranslation(
  translation: JsonObject,
  section: string,
  code: string,
): string | undefined {
  const mailbox = translation['mailbox'];
  if (mailbox === undefined || typeof mailbox === 'string') {
    return undefined;
  }
  return getNestedTranslation(mailbox, section, code);
}

function getNestedValue(root: JsonObject, path: readonly string[]): string | undefined {
  let current: JsonValue = root;
  for (const segment of path) {
    if (typeof current === 'string') {
      return undefined;
    }
    const next: JsonValue | undefined = current[segment];
    if (next === undefined) {
      return undefined;
    }
    current = next;
  }
  return typeof current === 'string' ? current : undefined;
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

  it('extracts every documented audit action and keeps the frontend catalog in sync', () => {
    const documented = extractDocumentedAuditActions();

    expect(documented).toEqual(
      expect.arrayContaining([
        'USER_APPROVED',
        'GROUP_MOVED',
        'MAIL_ACCOUNT_ERROR',
        'MAIL_FILTER_RUN_MANUAL',
        'MAIL_FILTER_REPROCESSED',
        'MAIL_ATTACHMENT_DOWNLOADED',
      ]),
    );
    expect(documented.length).toBeGreaterThanOrEqual(26);

    for (const code of documented) {
      expect(AUDIT_ACTIONS, `AUDIT_ACTIONS contains ${code}`).toContain(code);
    }
    expect([...AUDIT_ACTIONS].sort()).toEqual([...documented].sort());

    for (const lang of LANGUAGES) {
      const logs = readTranslation(lang, 'logs');
      for (const code of documented) {
        const value = getLogsTranslation(logs, 'actions', code);
        expect(value, `logs.actions.${code} in ${lang}`).toBeTruthy();
      }
    }
  });

  it('translates access types, entity types and every known audit action in both languages', () => {
    for (const lang of LANGUAGES) {
      const logs = readTranslation(lang, 'logs');
      for (const type of ACCESS_LOG_TYPES) {
        expect(getLogsTranslation(logs, 'accessTypes', type), `logs.accessTypes.${type} in ${lang}`).toBeTruthy();
      }
      for (const action of AUDIT_ACTIONS) {
        expect(getLogsTranslation(logs, 'actions', action), `logs.actions.${action} in ${lang}`).toBeTruthy();
      }
      for (const type of AUDIT_ENTITY_TYPES) {
        expect(getLogsTranslation(logs, 'entityTypes', type), `logs.entityTypes.${type} in ${lang}`).toBeTruthy();
      }
    }
  });

  it('translates every known mailbox status and error reason in both languages', () => {
    for (const lang of LANGUAGES) {
      const mailbox = readTranslation(lang, 'mailbox');
      for (const status of MAIL_ACCOUNT_STATUSES) {
        expect(
          getMailboxTranslation(mailbox, 'status', status),
          `mailbox.status.${status} in ${lang}`,
        ).toBeTruthy();
      }
      for (const reason of MAIL_ACCOUNT_ERROR_REASONS) {
        expect(
          getMailboxTranslation(mailbox, 'lastError', reason),
          `mailbox.lastError.${reason} in ${lang}`,
        ).toBeTruthy();
      }
    }
  });

  it('translates every mail attachment status, sync result and size unit in both languages', () => {
    for (const lang of LANGUAGES) {
      const translation = readTranslation(lang, 'mailbox');
      for (const status of [...MAIL_ATTACHMENT_STATUSES, 'UNKNOWN']) {
        expect(
          getNestedValue(translation, ['mailMessages', 'attachmentStatus', status]),
          `mailMessages.attachmentStatus.${status} in ${lang}`,
        ).toBeTruthy();
      }
      for (const result of [...MAIL_SYNC_RESULTS, 'UNKNOWN']) {
        expect(
          getNestedValue(translation, ['mailMessages', 'sync', 'result', result]),
          `mailMessages.sync.result.${result} in ${lang}`,
        ).toBeTruthy();
      }
      for (const unit of ['B', 'KB', 'MB', 'GB']) {
        expect(
          getNestedValue(translation, ['mailMessages', 'units', unit]),
          `mailMessages.units.${unit} in ${lang}`,
        ).toBeTruthy();
      }
    }
  });

  it('translates every mail filter status, criterion mode, attachment state and periodicity label in both languages', () => {
    for (const lang of LANGUAGES) {
      const translation = readTranslation(lang, 'mail-filters');

      for (const active of [true, false]) {
        expect(
          getNestedValue(translation, mailFilterStatusKey(active).split('.')),
          `${mailFilterStatusKey(active)} in ${lang}`,
        ).toBeTruthy();
      }
      for (const mode of MAIL_FILTER_CRITERION_MODES) {
        expect(
          getNestedValue(translation, mailFilterCriterionModeKey(mode).split('.')),
          `${mailFilterCriterionModeKey(mode)} in ${lang}`,
        ).toBeTruthy();
      }
      for (const state of MAIL_FILTER_ATTACHMENT_STATES) {
        expect(
          getNestedValue(translation, mailFilterAttachmentStateKey(state).split('.')),
          `${mailFilterAttachmentStateKey(state)} in ${lang}`,
        ).toBeTruthy();
      }
      for (const unit of MAIL_FILTER_PERIODICITY_UNITS) {
        expect(
          getNestedValue(translation, periodicityUnitKey(unit).split('.')),
          `${periodicityUnitKey(unit)} in ${lang}`,
        ).toBeTruthy();
      }
      for (const minutes of [null, 1, 5, 60, 120, 1440, 2880, 90]) {
        const label = periodicityLabel(minutes);
        const value = getNestedValue(translation, label.key.split('.'));
        expect(value, `${label.key} in ${lang}`).toBeTruthy();
        for (const param of Object.keys(label.params)) {
          expect(value, `${label.key} placeholder ${param} in ${lang}`).toContain(
            `{{ ${param} }}`,
          );
        }
      }
    }
  });

  it('keeps the same key structure in Spanish and English for every feature file', () => {
    for (const feature of FEATURES) {
      const es = readTranslation('es', feature);
      const en = readTranslation('en', feature);

      expect(Object.keys(es)).toContain(featureNamespace(feature));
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
      logs: [
        'logs.title',
        'logs.subtitle',
        'logs.tabs.label',
        'logs.tabs.access',
        'logs.tabs.audit',
        'logs.filters.label',
        'logs.filters.toggle',
        'logs.filters.show',
        'logs.filters.hide',
        'logs.filters.userId.label',
        'logs.filters.userId.error',
        'logs.filters.type.label',
        'logs.filters.type.all',
        'logs.filters.action.label',
        'logs.filters.action.all',
        'logs.filters.action.error',
        'logs.filters.from.label',
        'logs.filters.to.label',
        'logs.filters.rangeError',
        'logs.filters.apply',
        'logs.filters.clear',
        'logs.columns.occurredAt',
        'logs.columns.email',
        'logs.columns.type',
        'logs.columns.ip',
        'logs.columns.userAgent',
        'logs.columns.actor',
        'logs.columns.action',
        'logs.columns.entityType',
        'logs.columns.entityId',
        'logs.columns.actions',
        'logs.access.tableLabel',
        'logs.access.cardsLabel',
        'logs.access.empty',
        'logs.access.loadError',
        'logs.audit.tableLabel',
        'logs.audit.cardsLabel',
        'logs.audit.empty',
        'logs.audit.loadError',
        'logs.audit.viewDetail',
        'logs.audit.viewDetailAria',
        'logs.audit.unknownActionLabel',
        'logs.values.empty',
        'logs.pagination.label',
        'logs.pagination.pageSize',
        'logs.pagination.page',
        'logs.detail.title',
        'logs.detail.close',
        'logs.detail.occurredAt',
        'logs.detail.actor',
        'logs.detail.action',
        'logs.detail.entityType',
        'logs.detail.entityId',
        'logs.detail.valuesTitle',
        'logs.detail.field',
        'logs.detail.previous',
        'logs.detail.next',
        'logs.detail.change',
        'logs.detail.noValues',
        'logs.detail.tableLabel',
        'logs.detail.changes.added',
        'logs.detail.changes.removed',
        'logs.detail.changes.modified',
        'logs.detail.changes.unchanged',
        ...ACCESS_LOG_TYPES.map((type) => `logs.accessTypes.${type}`),
        ...AUDIT_ACTIONS.map((action) => `logs.actions.${action}`),
        ...AUDIT_ENTITY_TYPES.map((type) => `logs.entityTypes.${type}`),
      ],
      mailbox: [
        'mailbox.title',
        'mailbox.subtitle',
        'mailbox.expiryNotice',
        'mailbox.readOnly',
        'mailbox.callback.connected',
        'mailbox.callback.denied',
        'mailbox.callback.error',
        'mailbox.errors.invalidAuthorizationUrl',
        'mailbox.values.empty',
        'mailbox.group.none',
        'mailbox.group.unavailable',
        'mailbox.status.UNKNOWN',
        ...MAIL_ACCOUNT_STATUSES.map((status) => `mailbox.status.${status}`),
        'mailbox.lastError.UNKNOWN',
        'mailbox.lastErrorHint.MAIL_ACCOUNT_EMAIL_DUPLICATED',
        'mailbox.lastErrorHint.MAIL_ACCOUNT_EMAIL_MISMATCH',
        ...MAIL_ACCOUNT_ERROR_REASONS.map((reason) => `mailbox.lastError.${reason}`),
        'mailbox.table.label',
        'mailbox.table.name',
        'mailbox.table.email',
        'mailbox.table.group',
        'mailbox.table.status',
        'mailbox.table.connectedAt',
        'mailbox.table.lastError',
        'mailbox.table.actions',
        'mailbox.table.empty',
        'mailbox.cards.label',
        'mailbox.pagination.label',
        'mailbox.states.loadError',
        'mailbox.states.detailLoadError',
        'mailbox.actions.label',
        'mailbox.actions.create',
        'mailbox.actions.detail',
        'mailbox.actions.detailAria',
        'mailbox.actions.connect',
        'mailbox.actions.connectAria',
        'mailbox.actions.reconnect',
        'mailbox.actions.reconnectAria',
        'mailbox.actions.edit',
        'mailbox.actions.editAria',
        'mailbox.actions.delete',
        'mailbox.actions.deleteAria',
        'mailbox.actions.messages',
        'mailbox.actions.messagesAria',
        'mailbox.form.createTitle',
        'mailbox.form.editTitle',
        'mailbox.form.name',
        'mailbox.form.group',
        'mailbox.form.groupAria',
        'mailbox.form.status',
        'mailbox.form.statusAria',
        'mailbox.form.create',
        'mailbox.form.save',
        'mailbox.form.saving',
        'mailbox.delete.confirmTitle',
        'mailbox.delete.confirmMessage',
        'mailbox.delete.confirm',
        'mailbox.delete.hasDataTitle',
        'mailbox.delete.hasDataMessage',
        'mailbox.delete.disable',
        'mailbox.delete.hasDataAlreadyDisabled',
        'mailbox.detail.title',
        'mailbox.detail.close',
        'mailbox.detail.name',
        'mailbox.detail.email',
        'mailbox.detail.group',
        'mailbox.detail.status',
        'mailbox.detail.createdAt',
        'mailbox.detail.connectedAt',
        'mailbox.detail.lastError',
        'mailbox.detail.lastErrorAt',
        'mailbox.detail.messages',
        'mailMessages.title',
        'mailMessages.subtitle',
        'mailMessages.readOnly',
        'mailMessages.noSubject',
        'mailMessages.values.empty',
        'mailMessages.account.label',
        'mailMessages.account.ariaLabel',
        'mailMessages.account.empty',
        'mailMessages.account.emptyAction',
        'mailMessages.account.loadError',
        'mailMessages.sync.title',
        'mailMessages.sync.lastSyncAt',
        'mailMessages.sync.resultLabel',
        'mailMessages.sync.newMessages',
        'mailMessages.sync.inProgress',
        'mailMessages.sync.never',
        'mailMessages.sync.trigger',
        'mailMessages.sync.triggerAria',
        'mailMessages.sync.triggered',
        'mailMessages.sync.loadError',
        'mailMessages.sync.result.UNKNOWN',
        ...MAIL_SYNC_RESULTS.map((result) => `mailMessages.sync.result.${result}`),
        'mailMessages.filters.label',
        'mailMessages.filters.ariaLabel',
        'mailMessages.filters.toggle',
        'mailMessages.filters.show',
        'mailMessages.filters.hide',
        'mailMessages.filters.sender',
        'mailMessages.filters.subject',
        'mailMessages.filters.from',
        'mailMessages.filters.to',
        'mailMessages.filters.apply',
        'mailMessages.filters.clear',
        'mailMessages.filters.senderTooLong',
        'mailMessages.filters.subjectTooLong',
        'mailMessages.filters.rangeError',
        'mailMessages.list.label',
        'mailMessages.list.cardsLabel',
        'mailMessages.list.sender',
        'mailMessages.list.subject',
        'mailMessages.list.receivedAt',
        'mailMessages.list.attachments',
        'mailMessages.list.actions',
        'mailMessages.list.withAttachments',
        'mailMessages.list.withoutAttachments',
        'mailMessages.list.viewDetail',
        'mailMessages.list.viewDetailAria',
        'mailMessages.list.empty',
        'mailMessages.list.emptyFiltered',
        'mailMessages.list.loadError',
        'mailMessages.list.loading',
        'mailMessages.list.paginationLabel',
        'mailMessages.list.pageSize',
        'mailMessages.list.page',
        'mailMessages.detail.title',
        'mailMessages.detail.close',
        'mailMessages.detail.loadError',
        'mailMessages.detail.sender',
        'mailMessages.detail.recipients',
        'mailMessages.detail.noRecipients',
        'mailMessages.detail.subject',
        'mailMessages.detail.receivedAt',
        'mailMessages.detail.readAt',
        'mailMessages.detail.attachments',
        'mailMessages.detail.noAttachments',
        'mailMessages.detail.filename',
        'mailMessages.detail.mimeType',
        'mailMessages.detail.size',
        'mailMessages.detail.status',
        'mailMessages.detail.unnamed',
        'mailMessages.detail.unknownMimeType',
        'mailMessages.detail.download',
        'mailMessages.detail.downloadAria',
        'mailMessages.detail.retry',
        'mailMessages.detail.retryAria',
        'mailMessages.detail.progressRetrieving',
        'mailMessages.detail.progressDownloading',
        'mailMessages.detail.downloadTimeout',
        'mailMessages.detail.accountUnavailable',
        'mailMessages.detail.downloadError',
        'mailMessages.attachmentStatus.UNKNOWN',
        ...MAIL_ATTACHMENT_STATUSES.map((status) => `mailMessages.attachmentStatus.${status}`),
        'mailMessages.units.B',
        'mailMessages.units.KB',
        'mailMessages.units.MB',
        'mailMessages.units.GB',
      ],
      'mail-filters': [
        'mailFilters.title',
        'mailFilters.subtitle',
        'mailFilters.readOnly',
        'mailFilters.values.empty',
        'mailFilters.values.accountFallback',
        'mailFilters.values.groupFallback',
        'mailFilters.status.active',
        'mailFilters.status.inactive',
        'mailFilters.periodicity.everyMinute',
        'mailFilters.periodicity.everyMinutes',
        'mailFilters.periodicity.everyHour',
        'mailFilters.periodicity.everyHours',
        'mailFilters.periodicity.everyDay',
        'mailFilters.periodicity.everyDays',
        'mailFilters.periodicity.units.MINUTES',
        'mailFilters.periodicity.units.HOURS',
        'mailFilters.periodicity.units.DAYS',
        'mailFilters.errors.load',
        'mailFilters.errors.accountsLoad',
        'mailFilters.errors.processorsLoad',
        'mailFilters.errors.formLoad',
        'mailFilters.errors.summaryLoad',
        'mailFilters.errors.matchesLoad',
        'mailFilters.errors.unknown',
        'mailFilters.notifications.activated',
        'mailFilters.notifications.deactivated',
        'mailFilters.notifications.created',
        'mailFilters.notifications.updated',
        'mailFilters.notifications.deleted',
        'mailFilters.table.label',
        'mailFilters.table.name',
        'mailFilters.table.account',
        'mailFilters.table.group',
        'mailFilters.table.processor',
        'mailFilters.table.periodicity',
        'mailFilters.table.status',
        'mailFilters.table.actions',
        'mailFilters.table.empty',
        'mailFilters.table.emptyFiltered',
        'mailFilters.cards.label',
        'mailFilters.pagination.label',
        'mailFilters.pagination.pageSize',
        'mailFilters.pagination.page',
        'mailFilters.filters.label',
        'mailFilters.filters.account',
        'mailFilters.filters.accountAria',
        'mailFilters.filters.allAccounts',
        'mailFilters.filters.status',
        'mailFilters.filters.statusAria',
        'mailFilters.filters.allStatuses',
        'mailFilters.filters.active',
        'mailFilters.filters.inactive',
        'mailFilters.actions.label',
        'mailFilters.actions.create',
        'mailFilters.actions.preview',
        'mailFilters.actions.previewAria',
        'mailFilters.actions.executions',
        'mailFilters.actions.executionsAria',
        'mailFilters.actions.edit',
        'mailFilters.actions.editAria',
        'mailFilters.actions.delete',
        'mailFilters.actions.deleteAria',
        'mailFilters.actions.activate',
        'mailFilters.actions.activateAria',
        'mailFilters.actions.deactivate',
        'mailFilters.actions.deactivateAria',
        'mailFilters.actions.toggleAria',
        'mailFilters.criteria.section',
        'mailFilters.criteria.help',
        'mailFilters.criteria.mode.label',
        'mailFilters.criteria.mode.EQUALS',
        'mailFilters.criteria.mode.CONTAINS',
        'mailFilters.criteria.mode.REGEX',
        'mailFilters.criteria.sender',
        'mailFilters.criteria.senderModeAria',
        'mailFilters.criteria.subject',
        'mailFilters.criteria.subjectModeAria',
        'mailFilters.criteria.attachment',
        'mailFilters.criteria.attachmentState.ANY',
        'mailFilters.criteria.attachmentState.YES',
        'mailFilters.criteria.attachmentState.NO',
        'mailFilters.criteria.attachmentFilename',
        'mailFilters.criteria.attachmentFilenameModeAria',
        'mailFilters.criteria.attachmentMimeType',
        'mailFilters.criteria.attachmentMimeTypeModeAria',
        'mailFilters.criteria.receivedFrom',
        'mailFilters.validation.noCriteria',
        'mailFilters.validation.senderTooLong',
        'mailFilters.validation.subjectTooLong',
        'mailFilters.validation.attachmentFilenameTooLong',
        'mailFilters.validation.attachmentMimeTypeTooLong',
        'mailFilters.validation.attachmentConflict',
        'mailFilters.validation.periodicityRequired',
        'mailFilters.validation.periodicityInvalid',
        'mailFilters.validation.periodicityTooSmall',
        'mailFilters.validation.nameRequired',
        'mailFilters.validation.accountRequired',
        'mailFilters.validation.processorRequired',
        'mailFilters.form.createTitle',
        'mailFilters.form.editTitle',
        'mailFilters.form.name',
        'mailFilters.form.description',
        'mailFilters.form.account',
        'mailFilters.form.accountAria',
        'mailFilters.form.group',
        'mailFilters.form.processor',
        'mailFilters.form.processorAria',
        'mailFilters.form.processorMissing',
        'mailFilters.form.periodicity',
        'mailFilters.form.periodicityValue',
        'mailFilters.form.periodicityValueAria',
        'mailFilters.form.periodicityUnit',
        'mailFilters.form.periodicityUnitAria',
        'mailFilters.form.periodicityHelp',
        'mailFilters.form.createNotice',
        'mailFilters.form.preview',
        'mailFilters.form.previewAria',
        'mailFilters.form.previewGuide',
        'mailFilters.form.create',
        'mailFilters.form.save',
        'mailFilters.form.saving',
        'mailFilters.form.close',
        'mailFilters.form.reload',
        'mailFilters.form.loadError',
        'mailFilters.form.catalogsError',
        'mailFilters.form.saveError',
        'mailFilters.preview.title',
        'mailFilters.preview.tableLabel',
        'mailFilters.preview.cardsLabel',
        'mailFilters.preview.sender',
        'mailFilters.preview.subject',
        'mailFilters.preview.receivedAt',
        'mailFilters.preview.attachments',
        'mailFilters.preview.withAttachments',
        'mailFilters.preview.withoutAttachments',
        'mailFilters.preview.noSubject',
        'mailFilters.preview.empty',
        'mailFilters.preview.loadError',
        'mailFilters.preview.pagination.label',
        'mailFilters.preview.pagination.pageSize',
        'mailFilters.preview.pagination.page',
        'mailFilters.preview.close',
        'mailFilters.delete.confirmTitle',
        'mailFilters.delete.confirmNoHistory',
        'mailFilters.delete.confirmWithHistory',
        'mailFilters.delete.confirmUnknown',
        'mailFilters.delete.confirm',
        'mailFilters.delete.cancel',
        'mailFilters.delete.error',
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
