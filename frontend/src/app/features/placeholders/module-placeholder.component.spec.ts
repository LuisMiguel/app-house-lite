import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, type Routes, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { ModulePlaceholderComponent } from './module-placeholder.component';

@Component({
  template: '<p class="child-screen">Child screen</p>',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
class ChildScreenComponent {}

const TEST_ROUTES: Routes = [
  {
    path: 'mailbox',
    component: ModulePlaceholderComponent,
    data: { titleKey: 'menu.mailbox' },
    children: [{ path: 'accounts', component: ChildScreenComponent }],
  },
  {
    path: 'default',
    component: ModulePlaceholderComponent,
  },
];

describe('ModulePlaceholderComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(TEST_ROUTES, withComponentInputBinding()),
        ...provideTranslocoTesting(),
      ],
    });
  });

  it('renders the translated title from route data and a placeholder message', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mailbox', ModulePlaceholderComponent);

    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Mailboxes');
    expect(element.textContent).toContain('This section will be available soon.');
  });

  it('uses the default title key when the route has no title data', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/default', ModulePlaceholderComponent);

    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Main menu');
  });

  it('hides the placeholder content when a child route is active', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/mailbox', ModulePlaceholderComponent);
    await harness.navigateByUrl('/mailbox/accounts');

    const element = harness.routeNativeElement as HTMLElement;
    expect(element.querySelector('.child-screen')?.textContent).toBe('Child screen');
    expect(element.querySelector('h1')).toBeNull();
    expect(element.textContent).not.toContain('This section will be available soon.');
  });
});
