import { TestBed } from '@angular/core/testing';
import { AbstractControl, FormControl, FormGroup, Validators } from '@angular/forms';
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

  async function renderErrorText(control: AbstractControl): Promise<string | null> {
    const fixture = TestBed.createComponent(FieldErrorComponent);
    fixture.componentRef.setInput('control', control);
    fixture.detectChanges();
    await fixture.whenStable();
    return (
      (fixture.nativeElement as HTMLElement)
        .querySelector('[role="alert"]')
        ?.textContent?.trim() ?? null
    );
  }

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

  it('hides the error when there are no supported errors on the control', async () => {
    const control = new FormControl('');
    control.setErrors({ custom: true });

    expect(await renderErrorText(control)).toBeNull();
  });

  it('maps required validators to REQUIRED', async () => {
    const control = new FormControl('', { validators: Validators.required });

    expect(await renderErrorText(control)).toBe('Required field');
  });

  it('maps maxlength and minlength validators to SIZE', async () => {
    const maxLength = new FormControl('toolong', { validators: Validators.maxLength(3) });
    const minLength = new FormControl('a', { validators: Validators.minLength(2) });

    expect(await renderErrorText(maxLength)).toBe('Out of range');
    expect(await renderErrorText(minLength)).toBe('Out of range');
  });

  it('maps pattern validators to PATTERN', async () => {
    const control = new FormControl('ABC', { validators: Validators.pattern(/^[a-z]+$/) });

    expect(await renderErrorText(control)).toBe('Invalid format');
  });

  it('gives priority to the server error and falls back to the client validator when cleared', async () => {
    const control = new FormControl('', { validators: Validators.required });
    const fixture = TestBed.createComponent(FieldErrorComponent);
    fixture.componentRef.setInput('control', control);
    fixture.detectChanges();
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('Required field');

    serverFieldErrors.apply(new FormGroup({ name: control }), [
      { field: 'name', code: 'SIZE' },
    ]);
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('Out of range');

    serverFieldErrors.clear(control);
    fixture.detectChanges();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('Required field');
  });
});
