import { isSystemModule, SYSTEM_MODULE_CODES } from './module-system-codes';

describe('module-system-codes', () => {
  it('declares exactly the four system modules of DeclaredModule', () => {
    expect(SYSTEM_MODULE_CODES).toEqual(['users', 'groups', 'modules', 'access-logs']);
  });

  it.each(['users', 'groups', 'modules', 'access-logs'])(
    'recognises %s as a system module',
    (code) => {
      expect(isSystemModule(code)).toBe(true);
    },
  );

  it.each(['mailbox', 'mail-filters', 'Users', '', 'unknown'])(
    'does not treat %s as a system module',
    (code) => {
      expect(isSystemModule(code)).toBe(false);
    },
  );
});
