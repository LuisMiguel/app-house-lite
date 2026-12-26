import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { provideTranslocoTesting } from '../../../../testing/transloco-testing';
import { PageHeaderComponent } from './page-header.component';

@Component({
  imports: [PageHeaderComponent],
  template: `
    <app-page-header titleKey="layout.home.title" subtitleKey="layout.home.description">
      <button type="button">Action</button>
    </app-page-header>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
class PageHeaderWithSubtitleHost {}

@Component({
  imports: [PageHeaderComponent],
  template: `<app-page-header titleKey="shared.table.label" />`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
class PageHeaderWithoutSubtitleHost {}

describe('PageHeaderComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [PageHeaderWithSubtitleHost, PageHeaderWithoutSubtitleHost],
      providers: [...provideTranslocoTesting()],
    });
  });

  it('renders the translated title and subtitle and projects actions', async () => {
    const fixture = TestBed.createComponent(PageHeaderWithSubtitleHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Home');
    expect(element.querySelector('p')?.textContent).toContain(
      'Select a section from the menu to get started.',
    );
    expect(element.querySelector('header button')?.textContent).toBe('Action');
  });

  it('omits the subtitle when no subtitle key is provided', async () => {
    const fixture = TestBed.createComponent(PageHeaderWithoutSubtitleHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Data table');
    expect(element.querySelector('p')).toBeNull();
  });
});
