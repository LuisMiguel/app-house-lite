/**
 * Códigos de los módulos del sistema.
 *
 * Espejo de `DeclaredModule` en el backend: la API no expone la marca `system`,
 * así que esta constante se mantiene sincronizada con el catálogo del backend.
 * El backend sigue siendo la autoridad y responde `409 SYSTEM_MODULE_PROTECTED`
 * si se intenta desactivar uno de ellos.
 */
export const SYSTEM_MODULE_CODES = ['users', 'groups', 'modules', 'access-logs'] as const;

export type SystemModuleCode = (typeof SYSTEM_MODULE_CODES)[number];

export function isSystemModule(code: string): boolean {
  return (SYSTEM_MODULE_CODES as readonly string[]).includes(code);
}
