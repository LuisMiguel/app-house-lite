import { HttpContextToken } from '@angular/common/http';
import { AbstractControl } from '@angular/forms';

export const SKIP_ERROR_INTERCEPTOR = new HttpContextToken<boolean>(() => false);
export const FIELD_ERRORS_CONTROL = new HttpContextToken<AbstractControl | null>(() => null);
export const OPTIMISTIC_LOCK_RELOAD = new HttpContextToken<(() => void) | null>(() => null);
export const SILENCED_ERROR_CODES = new HttpContextToken<readonly string[]>(() => []);

