import { Injectable } from '@angular/core';
import { AbstractControl } from '@angular/forms';
import { Observable, Subject } from 'rxjs';

import type { FieldErrorDetail } from '../api/generated/models';

@Injectable({ providedIn: 'root' })
export class ServerFieldErrorsService {
  private readonly changesSubject = new Subject<void>();

  readonly changes$: Observable<void> = this.changesSubject.asObservable();

  apply(form: AbstractControl, fieldErrors: readonly FieldErrorDetail[] | null | undefined): void {
    if (!fieldErrors || fieldErrors.length === 0) {
      return;
    }

    for (const fieldError of fieldErrors) {
      const field = fieldError.field;
      const code = fieldError.code;
      if (!field || !code) {
        continue;
      }
      const control = form.get(field);
      if (!control) {
        continue;
      }
      control.setErrors({ ...(control.errors ?? {}), server: { code } });
      control.markAsTouched();
    }

    this.changesSubject.next();
  }

  clear(control: AbstractControl | null | undefined): void {
    if (!control?.errors || !('server' in control.errors)) {
      return;
    }
    const remaining = { ...control.errors };
    delete remaining['server'];
    control.setErrors(Object.keys(remaining).length > 0 ? remaining : null);
    this.changesSubject.next();
  }
}
