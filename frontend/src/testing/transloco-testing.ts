import { Translation, TranslocoLoader, provideTransloco } from '@jsverse/transloco';
import { Observable, of } from 'rxjs';

const TEST_TRANSLATIONS: Translation = {
  errors: {
    UNKNOWN_CODE: 'Unknown error',
    VALIDATION_ERROR: 'Validation error',
    OPTIMISTIC_LOCK_CONFLICT: 'Data was modified by another user',
    REQUIRED: 'Required field',
    SIZE: 'Out of range',
    PATTERN: 'Invalid format',
    FORBIDDEN: 'You do not have permission',
    SYSTEM_MODULE_PROTECTED: 'System modules cannot be deactivated',
    RESOURCE_NOT_FOUND: 'Resource not found',
    ROLE_EXCEEDS_OWN: 'Role exceeds own role',
    GROUP_NAME_DUPLICATED: 'A group with that name already exists at this level',
    GROUP_CYCLE: 'A group cannot be moved inside itself or its descendants',
    GROUP_MOVE_OUT_OF_SCOPE: 'The move destination is outside your scope',
    GROUP_HAS_CHILDREN: 'A group with subgroups cannot be deleted',
    GROUP_HAS_USERS: 'A group with assigned users cannot be deleted',
    GROUP_ROOT_PROTECTED: 'The root group cannot be moved or deleted',
  },
  menu: {
    title: 'Main menu',
    maintenance: 'Maintenance',
    users: 'Users',
    groups: 'Groups',
    modules: 'Modules',
    accessLogs: 'Access log',
    mailbox: 'Mailboxes',
    mailFilters: 'Mail filters',
    pendingUsers: '{{ count }} users pending approval',
  },
  layout: {
    appName: 'App House Lite',
    language: 'Language',
    openMenu: 'Open menu',
    languages: {
      es: 'Spanish',
      en: 'English',
    },
    home: {
      title: 'Home',
      welcome: 'Welcome to App House Lite',
      description: 'Select a section from the menu to get started.',
      greeting: 'Hello',
      modulesTitle: 'Your modules',
      noModules: 'You do not have access to any modules yet.',
    },
    errorPages: {
      forbiddenTitle: 'Access denied',
      notFoundTitle: 'Page not found',
      backHome: 'Back to home',
    },
  },
  shared: {
    actions: {
      retry: 'Retry',
      close: 'Close',
      confirm: 'Confirm',
      cancel: 'Cancel',
      reload: 'Reload',
    },
    dialog: {
      conflictTitle: 'Outdated data',
    },
    states: {
      loading: 'Loading…',
    },
    table: {
      label: 'Data table',
      empty: 'No data to display.',
      actions: 'Actions',
    },
    placeholder: {
      description: 'This section will be available soon.',
    },
  },
  modules: {
    title: 'Modules',
    subtitle: 'Review and manage the module catalog.',
    status: {
      active: 'Active',
      inactive: 'Inactive',
    },
    list: {
      columns: {
        code: 'Code',
        name: 'Name',
        description: 'Description',
        active: 'Status',
      },
      open: 'View details',
      empty: 'There are no modules to display.',
    },
    detail: {
      title: 'Module details',
      backToList: 'Back to list',
      readOnly: 'You have read-only access to this module.',
      code: 'Code',
      name: 'Name',
      description: 'Description',
      status: 'Status',
    },
    form: {
      name: 'Name',
      description: 'Description',
      active: 'Active',
      systemProtected: 'System modules cannot be deactivated.',
      save: 'Save',
      saving: 'Saving…',
    },
    confirm: {
      deactivateTitle: 'Deactivate module',
      deactivateMessage: 'The module will be hidden for all users.',
    },
    errors: {
      load: 'The modules could not be loaded.',
    },
  },
  groups: {
    title: 'Groups',
    subtitle: 'Browse the group hierarchy and its users.',
    tree: {
      label: 'Groups tree',
      expand: 'Expand {{ name }}',
      collapse: 'Collapse {{ name }}',
      empty: 'There are no visible groups.',
      noSelection: 'Select a group to view its details.',
      loadError: 'The groups could not be loaded.',
    },
    detail: {
      title: 'Group details',
      backToTree: 'Back to tree',
      name: 'Name',
      description: 'Description',
      createdAt: 'Created on',
      parent: 'Parent group',
      noParent: 'No parent group',
      parentOutOfScope: 'Outside your scope',
      noDescription: 'No description',
    },
    actions: {
      newChild: 'New subgroup',
      edit: 'Edit',
      move: 'Move',
      delete: 'Delete',
    },
    form: {
      createTitle: 'New subgroup',
      editTitle: 'Edit group',
      name: 'Name',
      description: 'Description',
      create: 'Create',
      save: 'Save',
      saving: 'Saving…',
    },
    move: {
      title: 'Move group',
      hint: 'Select the new parent group. The group itself and its descendants are not valid destinations.',
      treeLabel: 'Destination groups',
      confirm: 'Move',
      saving: 'Moving…',
    },
    delete: {
      confirmTitle: 'Delete group',
      confirmMessage: 'Are you sure you want to delete this group? This action cannot be undone.',
      confirm: 'Delete',
    },
    users: {
      title: 'Group users',
      label: 'Group users',
      email: 'Email',
      name: 'Name',
      status: 'Status',
      empty: 'This group has no users.',
      loadError: 'The users could not be loaded.',
      states: {
        PENDING: 'Pending',
        APPROVED: 'Approved',
        REJECTED: 'Rejected',
        DISABLED: 'Disabled',
        UNKNOWN: 'Unknown',
      },
    },
  },
  users: {
    statuses: {
      PENDING: 'Pending',
      APPROVED: 'Approved',
      REJECTED: 'Rejected',
      DISABLED: 'Disabled',
      UNKNOWN: 'Unknown',
    },
    roles: {
      NO_ACCESS: 'No access',
      READER: 'Read only',
      ADMIN: 'Administrator',
    },
    group: {
      label: 'Group',
      ariaLabel: 'Select group',
      all: 'All groups',
      none: 'No group',
    },
  },
  auth: {
    login: {
      title: 'Sign in',
      subtitle: 'Sign in with your Google account to access App House Lite.',
      googleButton: 'Sign in with Google',
      sessionExpired: 'Your session has expired. Please sign in again.',
      errors: {
        PENDING: 'Your account is pending approval.',
        REJECTED: 'Your access request has been rejected.',
        DISABLED: 'Your account is disabled.',
        DOMAIN_NOT_ALLOWED: 'Your email domain is not allowed.',
        EMAIL_NOT_VERIFIED: 'Your email address is not verified.',
        ERROR: 'Sign-in could not be completed. Please try again.',
        GENERIC: 'Sign-in failed. Please try again.',
      },
    },
    menu: {
      userMenu: 'User menu',
      logout: 'Sign out',
    },
    user: {
      greeting: 'Hello, {{ name }}',
    },
  },
};

class InlineTranslocoLoader implements TranslocoLoader {
  getTranslation(): Observable<Translation> {
    return of(TEST_TRANSLATIONS);
  }
}

export function provideTranslocoTesting(): ReturnType<typeof provideTransloco> {
  return provideTransloco({
    config: {
      availableLangs: ['es', 'en'],
      defaultLang: 'es',
      fallbackLang: 'es',
      reRenderOnLangChange: true,
      prodMode: true,
    },
    loader: InlineTranslocoLoader,
  });
}
