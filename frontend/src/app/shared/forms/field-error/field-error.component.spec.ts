import { TestBed } from '@angular/core/testing';
import { FormControl, FormGroup } from '@angular/forms';
import { TranslocoService } from '@jsverse/transloco';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { ServerFieldErrorsService } from '../../../core/errors/server-field-errors.service';
import { FieldErrorComponent } from './field-error.component';

describe('FieldErrorComponent', () => {
  let serverFieldErrors: ServerFieldErrorsService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [FieldErrorComponent],
      providers: [...provideTranslocoTesting()],
    });
    const transloco = TestBed.inject(TranslocoService);
    transloco.setActiveLang('es');
    transloco.load('es').subscribe();
    serverFieldErrors = TestBed.inject(ServerFieldErrorsService);
  });

  it('shows the translated message for a server field error and hides it when cleared', async () => {
    const control = new FormControl('');
    const fixture = TestBed.createComponent(FieldErrorComponent);
    fixture.componentRef.setInput('control', control);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[role="alert"]')).toBeNull();

    serverFieldErrors.apply(new FormGroup({ name: control }), [
      { field: 'name', code: 'REQUIRED' },
    ]);
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('Required field');

    serverFieldErrors.clear(control);
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  it('supports string server errors and ignores unusable server errors', async () => {
    const control = new FormControl('');
    control.setErrors({ server: 'SIZE' });
    const fixture = TestBed.createComponent(FieldErrorComponent);
    fixture.componentRef.setInput('control', control);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('Out of range');

    control.setErrors({ server: { code: 123 } });
    control.updateValueAndValidity({ emitEvent: true });
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  it('hides the error when there are no errors on the control', async () => {
    const control = new FormControl('');
    const fixture = TestBed.createComponent(FieldErrorComponent);
    fixture.componentRef.setInput('control', control);
    fixture.detectChanges();
    await fixture.whenStable();

    control.setErrors({ required: true });
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')).toBeNull();
  });
});
