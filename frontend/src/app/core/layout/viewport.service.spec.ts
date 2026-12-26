import { BreakpointObserver } from '@angular/cdk/layout';
import { TestBed } from '@angular/core/testing';
import { BehaviorSubject, type Observable } from 'rxjs';

import { DESKTOP_BREAKPOINT, ViewportService } from './viewport.service';

interface BreakpointStateLike {
  matches: boolean;
  breakpoints: Record<string, boolean>;
}

class FakeBreakpointObserver {
  readonly state = new BehaviorSubject<BreakpointStateLike>({
    matches: false,
    breakpoints: {},
  });
  observed: string | readonly string[] | null = null;

  observe(value: string | readonly string[]): Observable<BreakpointStateLike> {
    this.observed = value;
    return this.state.asObservable();
  }

  isMatched(): boolean {
    return this.state.value.matches;
  }
}

describe('ViewportService', () => {
  let observer: FakeBreakpointObserver;

  beforeEach(() => {
    observer = new FakeBreakpointObserver();
    TestBed.configureTestingModule({
      providers: [{ provide: BreakpointObserver, useValue: observer }],
    });
  });

  it('observes the md breakpoint and updates isDesktop', () => {
    const service = TestBed.inject(ViewportService);

    expect(observer.observed).toBe(DESKTOP_BREAKPOINT);
    expect(observer.observed).toBe('(min-width: 768px)');
    expect(service.isDesktop()).toBe(false);

    observer.state.next({ matches: true, breakpoints: { [DESKTOP_BREAKPOINT]: true } });
    expect(service.isDesktop()).toBe(true);

    observer.state.next({ matches: false, breakpoints: { [DESKTOP_BREAKPOINT]: false } });
    expect(service.isDesktop()).toBe(false);
  });
});
