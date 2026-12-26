import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { EmptyStateComponent } from './empty-state.component';

describe('EmptyStateComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [EmptyStateComponent],
      providers: [provideHttpClient(), ...provideTranslocoTesting()],
    });
  });

  it('renders the translated empty message and icon', async () => {
    const fixture = TestBed.createComponent(EmptyStateComponent);
    fixture.componentRef.setInput('messageKey', 'shared.table.empty');
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[role="status"]')?.textContent).toContain(
      'No data to display.',
    );
    expect(element.querySelector('mat-icon')).not.toBeNull();
  });
});
