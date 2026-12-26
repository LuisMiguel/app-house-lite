import { TestBed } from '@angular/core/testing';
import { ErrorHandler } from '@angular/core';

import { NotificationService } from './notification.service';
import { GlobalErrorHandler } from './global-error-handler';

describe('GlobalErrorHandler', () => {
  let handler: ErrorHandler;
  let notifications: { showErrorKey: ReturnType<typeof vi.fn> };
  let consoleSpy: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    notifications = { showErrorKey: vi.fn() };
    consoleSpy = vi.spyOn(console, 'error').mockImplementation(() => undefined);
    TestBed.configureTestingModule({
      providers: [
        { provide: NotificationService, useValue: notifications },
        { provide: ErrorHandler, useClass: GlobalErrorHandler },
      ],
    });
    handler = TestBed.inject(ErrorHandler);
  });

  afterEach(() => {
    consoleSpy.mockRestore();
  });

  it('logs only safe context and shows a generic translated notification', () => {
    const error = new Error('sensitive-detail-123');
    error.name = 'TypeError';

    handler.handleError(error);

    expect(notifications.showErrorKey).toHaveBeenCalledWith('errors.UNKNOWN_CODE');
    expect(consoleSpy).toHaveBeenCalledWith('[GlobalErrorHandler] Unhandled error', {
      name: 'TypeError',
    });
    const logged = JSON.stringify(consoleSpy.mock.calls);
    expect(logged).not.toContain('sensitive-detail-123');
    expect(logged).not.toContain('Error:');
    expect(logged).not.toContain('stack');
  });

  it('uses a safe name from non-Error objects and falls back to the value type', () => {
    handler.handleError({ name: 'CustomFailure', message: 'private detail' });
    handler.handleError('raw failure');

    expect(consoleSpy).toHaveBeenNthCalledWith(1, '[GlobalErrorHandler] Unhandled error', {
      name: 'CustomFailure',
    });
    expect(consoleSpy).toHaveBeenNthCalledWith(2, '[GlobalErrorHandler] Unhandled error', {
      name: 'string',
    });
    expect(notifications.showErrorKey).toHaveBeenCalledTimes(2);
  });

  it('falls back to typeof for objects without a usable name', () => {
    handler.handleError({ name: 42 });
    handler.handleError(null);

    expect(consoleSpy).toHaveBeenNthCalledWith(1, '[GlobalErrorHandler] Unhandled error', {
      name: 'object',
    });
    expect(consoleSpy).toHaveBeenNthCalledWith(2, '[GlobalErrorHandler] Unhandled error', {
      name: 'object',
    });
  });
});
