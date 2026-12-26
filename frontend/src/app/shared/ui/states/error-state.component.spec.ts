import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { ErrorStateComponent } from './error-state.component';

describe('ErrorStateComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ErrorStateComponent],
      providers: [provideHttpClient(), ...provideTranslocoTesting()],
    });
  });

  it('renders the default error message and emits retry when clicked', async () => {
    const fixture = TestBed.createComponent(ErrorStateComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    const retry = vi.fn();
    fixture.componentInstance.retry.subscribe(retry);

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('Unknown error');
    const button = element.querySelector('button');
    expect(button?.textContent).toContain('Retry');
    button?.click();

    expect(retry).toHaveBeenCalledTimes(1);
  });

  it('renders a custom message key', async () => {
    const fixture = TestBed.createComponent(ErrorStateComponent);
    fixture.componentRef.setInput('messageKey', 'errors.VALIDATION_ERROR');
    fixture.detectChanges();
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Validation error');
  });
});
