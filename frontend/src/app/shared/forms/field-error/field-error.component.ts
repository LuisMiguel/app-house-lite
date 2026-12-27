import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { AbstractControl } from '@angular/forms';
import { TranslocoPipe } from '@jsverse/transloco';
import { merge } from 'rxjs';

import { ServerFieldErrorsService } from '../../../core/errors/server-field-errors.service';

function extractServerErrorCode(control: AbstractControl): string | null {
  const errors = control.errors;
  if (!errors || !('server' in errors)) {
    return null;
  }
  const server: unknown = errors['server'];
  if (typeof server === 'string' && server.length > 0) {
    return server;
  }
  if (typeof server === 'object' && server !== null) {
    const code: unknown = (server as { code?: unknown }).code;
    if (typeof code === 'string' && code.length > 0) {
      return code;
    }
  }
  return null;
}

function extractClientErrorCode(control: AbstractControl): string | null {
  const errors = control.errors;
  if (!errors) {
    return null;
  }
  if ('required' in errors) {
    return 'REQUIRED';
  }
  if ('maxlength' in errors || 'minlength' in errors) {
    return 'SIZE';
  }
  if ('pattern' in errors) {
    return 'PATTERN';
  }
  return null;
}

function extractErrorCode(control: AbstractControl): string | null {
  return extractServerErrorCode(control) ?? extractClientErrorCode(control);
}

@Component({
  selector: 'app-field-error',
  imports: [TranslocoPipe],
  template: `
    @if (errorKey(); as key) {
      <p class="app-field-error" role="alert">{{ key | transloco }}</p>
    }
  `,
  styles: `
    .app-field-error {
      margin: 0.25rem 0 0;
      font-size: 0.75rem;
      line-height: 1rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FieldErrorComponent {
  readonly control = input.required<AbstractControl>();

  private readonly serverFieldErrors = inject(ServerFieldErrorsService);
  private readonly errorCodeState = signal<string | null>(null);

  protected readonly errorKey = computed(() => {
    const code = this.errorCodeState();
    return code === null ? null : `errors.${code}`;
  });

  constructor() {
    effect((onCleanup) => {
      const control = this.control();
      const update = () => this.errorCodeState.set(extractErrorCode(control));
      update();
      const subscription = merge(control.events, this.serverFieldErrors.changes$).subscribe(update);
      onCleanup(() => subscription.unsubscribe());
    });
  }
}
