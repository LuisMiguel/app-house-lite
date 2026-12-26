import { TestBed } from '@angular/core/testing';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { LoadingStateComponent } from './loading-state.component';

describe('LoadingStateComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [LoadingStateComponent],
      providers: [...provideTranslocoTesting()],
    });
  });

  it('renders the default translating loading state', async () => {
    const fixture = TestBed.createComponent(LoadingStateComponent);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[role="status"]')?.textContent).toContain('Loading…');
    expect(element.querySelector('mat-progress-spinner')).not.toBeNull();
  });

  it('renders a custom label key', async () => {
    const fixture = TestBed.createComponent(LoadingStateComponent);
    fixture.componentRef.setInput('labelKey', 'shared.table.empty');
    fixture.detectChanges();
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No data to display.');
  });
});
