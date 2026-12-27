import { signal } from '@angular/core';
import { TestBed, type ComponentFixture } from '@angular/core/testing';
import {
  FormControl,
  FormGroup,
  type AbstractControl,
} from '@angular/forms';
import { MatSelect } from '@angular/material/select';
import { By } from '@angular/platform-browser';

import { ViewportService } from '../../core/layout/viewport.service';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { ACCESS_LOG_TYPES, AUDIT_ACTIONS, type AccessLogType } from './audit-catalog';
import { LogsFiltersComponent } from './logs-filters.component';
import {
  DEFAULT_LOGS_QUERY,
  isoToLocalMinute,
  localMinuteEndToIso,
  localMinuteStartToIso,
  type LogsFilters,
  type LogsQuery,
} from './logs-query';

class ViewportStub {
  private readonly state = signal(true);
  readonly isDesktop = this.state.asReadonly();

  setDesktop(value: boolean): void {
    this.state.set(value);
  }
}

type FiltersFormGroup = FormGroup<{
  userId: FormControl<string>;
  type: FormControl<AccessLogType | null>;
  action: FormControl<string | null>;
  from: FormControl<string>;
  to: FormControl<string>;
}>;

function query(overrides: Partial<LogsQuery> = {}): LogsQuery {
  return { ...DEFAULT_LOGS_QUERY, ...overrides };
}

describe('LogsFiltersComponent', () => {
  let viewport: ViewportStub;

  beforeEach(() => {
    viewport = new ViewportStub();
    TestBed.configureTestingModule({
      imports: [LogsFiltersComponent],
      providers: [
        { provide: ViewportService, useValue: viewport },
        ...provideTranslocoTesting(),
      ],
    });
  });

  function create(
    initial: LogsQuery = query(),
  ): ComponentFixture<LogsFiltersComponent> {
    const fixture = TestBed.createComponent(LogsFiltersComponent);
    fixture.componentRef.setInput('query', initial);
    fixture.detectChanges();
    return fixture;
  }

  function formOf(fixture: ComponentFixture<LogsFiltersComponent>): FiltersFormGroup {
    return (fixture.componentInstance as unknown as { form: FiltersFormGroup }).form;
  }

  function buttonByText(
    element: HTMLElement,
    label: string,
  ): HTMLButtonElement | undefined {
    return Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find(
      (button) => button.textContent?.trim() === label,
    );
  }

  function setInputValue(input: HTMLInputElement, value: string): void {
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  it('renders the access filters with translated labels and all event types', async () => {
    const fixture = create();
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('form')?.getAttribute('aria-label')).toBe('Log filters');
    const labels = Array.from(element.querySelectorAll('mat-label')).map((label) =>
      label.textContent?.trim(),
    );
    expect(labels).toEqual(['User ID', 'Event type', 'From', 'To']);
    expect(buttonByText(element, 'Apply')).toBeDefined();
    expect(buttonByText(element, 'Clear')).toBeDefined();

    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;
    const options = select.options.toArray();
    expect(options.map((option) => option.value)).toEqual([
      null,
      ...ACCESS_LOG_TYPES,
    ]);
    expect(options[0]?.viewValue).toBe('All types');
    expect(options[1]?.viewValue).toBe('Successful sign-in');
    expect(element.querySelector('button[type="submit"]')?.textContent).toContain('Apply');
  });

  it('shows the audit action select with known translations and an unknown URL code', async () => {
    const fixture = create(query({ tab: 'audit', action: 'FUTURE_ACTION' }));
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    const labels = Array.from(element.querySelectorAll('mat-label')).map((label) =>
      label.textContent?.trim(),
    );
    expect(labels).toEqual(['User ID', 'Action', 'From', 'To']);
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;
    const options = select.options.toArray();
    expect(select.value).toBe('FUTURE_ACTION');
    expect(options.map((option) => option.value)).toEqual([
      null,
      ...AUDIT_ACTIONS,
      'FUTURE_ACTION',
    ]);
    expect(options[0]?.viewValue).toBe('All actions');
    expect(options[1]?.viewValue).toBe('Approve user');
    expect(options.at(-1)?.viewValue).toBe('FUTURE_ACTION');
  });

  it('syncs the URL state into the form controls', async () => {
    const from = '2026-01-15T10:00:00.000Z';
    const to = '2026-01-15T11:30:00.000Z';
    const fixture = create(
      query({
        userId: 42,
        type: 'LOGIN_DENIED_DOMAIN',
        from,
        to,
      }),
    );
    await fixture.whenStable();
    const form = formOf(fixture);

    expect(form.controls.userId.value).toBe('42');
    expect(form.controls.type.value).toBe('LOGIN_DENIED_DOMAIN');
    expect(form.controls.from.value).toBe(isoToLocalMinute(from));
    expect(form.controls.to.value).toBe(isoToLocalMinute(to));

    fixture.componentRef.setInput(
      'query',
      query({ tab: 'audit', action: 'MAIL_FILTER_RUN_MANUAL', userId: null }),
    );
    fixture.detectChanges();
    expect(form.controls.userId.value).toBe('');
    expect(form.controls.type.value).toBeNull();
    expect(form.controls.action.value).toBe('MAIL_FILTER_RUN_MANUAL');
    expect(form.controls.from.value).toBe('');
  });

  it('emits valid converted filters on submit', () => {
    const fixture = create();
    const form = formOf(fixture);
    const emitted: LogsFilters[] = [];
    fixture.componentInstance.applyFilters.subscribe((filters) => emitted.push(filters));

    form.controls.userId.setValue(' 42 ');
    form.controls.type.setValue('LOGIN_DENIED_DOMAIN');
    form.controls.from.setValue('2026-01-15T10:00');
    form.controls.to.setValue('2026-01-15T10:00');
    const element = fixture.nativeElement as HTMLElement;
    buttonByText(element, 'Apply')?.click();
    fixture.detectChanges();

    expect(emitted).toEqual([
      {
        userId: 42,
        type: 'LOGIN_DENIED_DOMAIN',
        action: null,
        from: localMinuteStartToIso('2026-01-15T10:00'),
        to: localMinuteEndToIso('2026-01-15T10:00'),
      },
    ]);
  });

  it('emits only the specific filter of the active audit tab', () => {
    const fixture = create(query({ tab: 'audit' }));
    const form = formOf(fixture);
    const emitted: LogsFilters[] = [];
    fixture.componentInstance.applyFilters.subscribe((filters) => emitted.push(filters));

    form.controls.userId.setValue('');
    form.controls.type.setValue('LOGIN_OK');
    form.controls.action.setValue('USER_UPDATED');
    buttonByText(fixture.nativeElement as HTMLElement, 'Apply')?.click();

    expect(emitted).toEqual([
      {
        userId: null,
        type: null,
        action: 'USER_UPDATED',
        from: null,
        to: null,
      },
    ]);
  });

  it('shows inline errors and does not emit for invalid user ids', () => {
    const fixture = create();
    const form = formOf(fixture);
    const emitted: LogsFilters[] = [];
    fixture.componentInstance.applyFilters.subscribe((filters) => emitted.push(filters));
    const element = fixture.nativeElement as HTMLElement;

    for (const invalid of ['0', 'abc', '1.5', '-3']) {
      form.controls.userId.setValue(invalid);
      buttonByText(element, 'Apply')?.click();
      fixture.detectChanges();
      expect(emitted, invalid).toEqual([]);
      expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
        'Enter a whole user ID greater than or equal to 1.',
      );
    }

    setInputValue(
      element.querySelector<HTMLInputElement>('input[formcontrolname="userId"]')!,
      '7',
    );
    buttonByText(element, 'Apply')?.click();
    fixture.detectChanges();
    expect(emitted).toHaveLength(1);
    expect(emitted[0]?.userId).toBe(7);
    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  it('shows the action format error and does not emit for an invalid action', () => {
    const fixture = create(query({ tab: 'audit' }));
    const form = formOf(fixture);
    const emitted: LogsFilters[] = [];
    fixture.componentInstance.applyFilters.subscribe((filters) => emitted.push(filters));

    form.controls.action.setValue('not valid');
    buttonByText(fixture.nativeElement as HTMLElement, 'Apply')?.click();
    fixture.detectChanges();

    expect(emitted).toEqual([]);
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent?.trim(),
    ).toBe('The action must be a code with uppercase letters, digits and underscores.');
  });

  it('rejects an inverted range but accepts equal from and to minutes', () => {
    const fixture = create();
    const form = formOf(fixture);
    const emitted: LogsFilters[] = [];
    fixture.componentInstance.applyFilters.subscribe((filters) => emitted.push(filters));
    const element = fixture.nativeElement as HTMLElement;

    form.controls.from.setValue('2026-01-15T12:00');
    form.controls.to.setValue('2026-01-15T11:00');
    buttonByText(element, 'Apply')?.click();
    fixture.detectChanges();

    expect(emitted).toEqual([]);
    expect(form.hasError('range')).toBe(true);
    expect(
      Array.from(element.querySelectorAll('[role="alert"]')).map((node) =>
        node.textContent?.trim(),
      ),
    ).toContain('The start date cannot be later than the end date.');

    form.controls.to.setValue('2026-01-15T12:00');
    buttonByText(element, 'Apply')?.click();
    fixture.detectChanges();
    expect(emitted).toHaveLength(1);
    expect(form.hasError('range')).toBe(false);
  });

  it('emits clear and resets the form to empty values', () => {
    const fixture = create(
      query({
        userId: 9,
        type: 'LOGIN_OK',
        from: '2026-01-15T10:00:00.000Z',
        to: '2026-01-15T11:00:00.000Z',
      }),
    );
    let cleared = 0;
    fixture.componentInstance.clearFilters.subscribe(() => (cleared += 1));
    const form = formOf(fixture);

    buttonByText(fixture.nativeElement as HTMLElement, 'Clear')?.click();
    fixture.detectChanges();

    expect(cleared).toBe(1);
    expect(form.getRawValue()).toEqual({
      userId: '',
      type: null,
      action: null,
      from: '',
      to: '',
    });
    expect(form.touched).toBe(false);
    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
  });

  it('collapses filters behind an accessible button on mobile and expands on click', () => {
    viewport.setDesktop(false);
    const fixture = create();
    const element = fixture.nativeElement as HTMLElement;

    const toggle = element.querySelector<HTMLButtonElement>('.app-logs-filters__toggle');
    expect(toggle?.getAttribute('aria-expanded')).toBe('false');
    expect(toggle?.getAttribute('aria-controls')).toBe('logs-filters-panel');
    expect(toggle?.getAttribute('aria-label')).toBe('Filters');
    expect(toggle?.textContent?.trim()).toBe('Show filters');
    expect(element.querySelector('form')).toBeNull();

    toggle?.click();
    fixture.detectChanges();
    expect(toggle?.getAttribute('aria-expanded')).toBe('true');
    expect(toggle?.textContent?.trim()).toBe('Hide filters');
    expect(element.querySelector('form')?.id).toBe('logs-filters-panel');

    toggle?.click();
    fixture.detectChanges();
    expect(toggle?.getAttribute('aria-expanded')).toBe('false');
    expect(element.querySelector('form')).toBeNull();
  });

  it('keeps filters always visible on desktop without the mobile toggle', () => {
    const fixture = create();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('.app-logs-filters__toggle')).toBeNull();
    expect(element.querySelector('form')).not.toBeNull();
  });

  it('marks controls as touched so errors appear after leaving a field and submitting', () => {
    const fixture = create();
    const form = formOf(fixture);
    const control: AbstractControl = form.controls.userId;
    const input = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      'input[formcontrolname="userId"]',
    )!;
    setInputValue(input, 'x');
    input.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(control.touched).toBe(true);
    expect(control.invalid).toBe(true);
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent?.trim(),
    ).toBe('Enter a whole user ID greater than or equal to 1.');
  });
});
