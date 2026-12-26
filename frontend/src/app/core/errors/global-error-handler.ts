import { ErrorHandler, inject, Injectable } from '@angular/core';

import { NotificationService } from './notification.service';

function safeErrorName(error: unknown): string {
  if (error instanceof Error) {
    return error.name;
  }
  if (typeof error === 'object' && error !== null && 'name' in error) {
    const name: unknown = (error as { name?: unknown }).name;
    if (typeof name === 'string' && name.length > 0) {
      return name;
    }
  }
  return typeof error;
}

@Injectable()
export class GlobalErrorHandler implements ErrorHandler {
  private readonly notifications = inject(NotificationService);

  handleError(error: unknown): void {
    console.error('[GlobalErrorHandler] Unhandled error', { name: safeErrorName(error) });
    this.notifications.showErrorKey('errors.UNKNOWN_CODE');
  }
}
