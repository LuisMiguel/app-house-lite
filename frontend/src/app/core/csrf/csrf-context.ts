import { HttpContextToken } from '@angular/common/http';

export const SKIP_CSRF_INTERCEPTOR = new HttpContextToken<boolean>(() => false);
