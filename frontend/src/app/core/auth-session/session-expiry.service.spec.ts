import { TestBed } from '@angular/core/testing';

import { SessionExpiryService } from './session-expiry.service';

describe('SessionExpiryService', () => {
  let service: SessionExpiryService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(SessionExpiryService);
  });

  it('starts with an active session state', () => {
    expect(service.expired()).toBe(false);
  });

  it('marks the session as expired and emits an event on each notification', () => {
    const emissions: number[] = [];
    service.expired$.subscribe(() => emissions.push(emissions.length + 1));

    service.notifyExpired();
    service.notifyExpired();

    expect(service.expired()).toBe(true);
    expect(emissions).toEqual([1, 2]);
  });

  it('resets the expired state without emitting a new event', () => {
    let emitted = 0;
    service.expired$.subscribe(() => {
      emitted += 1;
    });

    service.notifyExpired();
    service.reset();

    expect(service.expired()).toBe(false);
    expect(emitted).toBe(1);
  });
});
