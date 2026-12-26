import { TestBed } from '@angular/core/testing';
import { FormControl, FormGroup } from '@angular/forms';

import { ServerFieldErrorsService } from './server-field-errors.service';

describe('ServerFieldErrorsService', () => {
  let service: ServerFieldErrorsService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ServerFieldErrorsService);
  });

  it('maps flat and nested field errors while preserving existing validation errors', () => {
    const name = new FormControl('', { validators: () => ({ required: true }) });
    const email = new FormControl('');
    const form = new FormGroup({ name, profile: new FormGroup({ email }) });
    let changes = 0;
    service.changes$.subscribe(() => {
      changes += 1;
    });

    service.apply(form, [
      { field: 'name', code: 'REQUIRED' },
      { field: 'profile.email', code: 'PATTERN' },
      { field: 'missing', code: 'REQUIRED' },
      { field: 'name' },
      { code: 'REQUIRED' },
    ]);

    expect(name.errors).toEqual({ required: true, server: { code: 'REQUIRED' } });
    expect(email.errors).toEqual({ server: { code: 'PATTERN' } });
    expect(name.touched).toBe(true);
    expect(email.touched).toBe(true);
    expect(changes).toBe(1);
  });

  it('ignores null or empty lists without emitting changes', () => {
    const form = new FormGroup({ name: new FormControl('') });
    let changes = 0;
    service.changes$.subscribe(() => {
      changes += 1;
    });

    service.apply(form, null);
    service.apply(form, undefined);
    service.apply(form, []);

    expect(form.get('name')?.errors).toBeNull();
    expect(changes).toBe(0);
  });

  it('clears only the server error and keeps existing validation errors', () => {
    const control = new FormControl('');
    control.setErrors({ required: true, server: { code: 'REQUIRED' } });
    let changes = 0;
    service.changes$.subscribe(() => {
      changes += 1;
    });

    service.clear(control);

    expect(control.errors).toEqual({ required: true });
    expect(changes).toBe(1);
  });

  it('sets errors to null when the server error was the only one', () => {
    const control = new FormControl('');
    control.setErrors({ server: { code: 'REQUIRED' } });

    service.clear(control);

    expect(control.errors).toBeNull();
  });

  it('does nothing when there is no server error to clear', () => {
    let changes = 0;
    service.changes$.subscribe(() => {
      changes += 1;
    });

    service.clear(null);
    service.clear(new FormControl('', { validators: () => ({ required: true }) }));

    expect(changes).toBe(0);
  });
});
