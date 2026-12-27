import { TestBed } from '@angular/core/testing';

import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import type { GroupNode } from './group-tree';
import { GroupDetailComponent } from './group-detail.component';

function groupNode(overrides: Partial<GroupNode> = {}): GroupNode {
  return {
    id: 2,
    name: 'Engineering',
    description: 'Product engineering',
    parentId: 1,
    createdAt: '2026-01-15T10:30:00Z',
    version: 3,
    children: [],
    ...overrides,
  };
}

describe('GroupDetailComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GroupDetailComponent],
      providers: [...provideTranslocoTesting()],
    });
  });

  function create(
    node: GroupNode,
    parentName: string | null = null,
    options: { canWrite?: boolean; isRoot?: boolean } = {},
  ) {
    const fixture = TestBed.createComponent(GroupDetailComponent);
    fixture.componentRef.setInput('node', node);
    fixture.componentRef.setInput('parentName', parentName);
    fixture.componentRef.setInput('canWrite', options.canWrite ?? false);
    fixture.componentRef.setInput('isRoot', options.isRoot ?? false);
    fixture.detectChanges();
    return fixture;
  }

  function buttonLabels(element: HTMLElement): string[] {
    return [...element.querySelectorAll('button')].map((button) => button.textContent?.trim() ?? '');
  }

  it('renders name, description, localized creation date and parent name', () => {
    const fixture = create(groupNode(), 'Company');
    const element = fixture.nativeElement as HTMLElement;
    const text = element.textContent ?? '';

    expect(element.querySelector('h2')?.textContent?.trim()).toBe('Group details');
    expect(text).toContain('Engineering');
    expect(text).toContain('Product engineering');
    expect(text).toContain('Created on');
    expect(text).toContain('2026');
    expect(text).not.toContain('2026-01-15T10:30:00Z');
    expect(text).toContain('Parent group');
    expect(text).toContain('Company');
  });

  it('shows the no-parent label when the group has no parentId', () => {
    const fixture = create(groupNode({ parentId: null }));
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('No parent group');
    expect(text).not.toContain('Outside your scope');
  });

  it('shows the out-of-scope label when the parent is not in the visible tree', () => {
    const fixture = create(groupNode({ parentId: 99 }));
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Outside your scope');
    expect(text).not.toContain('No parent group');
  });

  it('shows a placeholder when the description is empty', () => {
    const fixture = create(groupNode({ description: '' }));
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('No description');
  });

  it('hides all actions for READER', () => {
    const fixture = create(groupNode(), 'Company', { canWrite: false });
    const element = fixture.nativeElement as HTMLElement;

    expect(buttonLabels(element)).toEqual([]);
  });

  it('shows all actions for ADMIN on a non-root group and emits each action', () => {
    const fixture = create(groupNode(), 'Company', { canWrite: true });
    const element = fixture.nativeElement as HTMLElement;
    const emitted: string[] = [];
    fixture.componentInstance.createChild.subscribe(() => emitted.push('newChild'));
    fixture.componentInstance.edit.subscribe(() => emitted.push('edit'));
    fixture.componentInstance.move.subscribe(() => emitted.push('move'));
    fixture.componentInstance.remove.subscribe(() => emitted.push('remove'));

    expect(buttonLabels(element)).toEqual(['New subgroup', 'Edit', 'Move', 'Delete']);
    const buttons = [...element.querySelectorAll<HTMLButtonElement>('button')];
    for (const button of buttons) {
      button.click();
    }

    expect(emitted).toEqual(['newChild', 'edit', 'move', 'remove']);
  });

  it('hides move and delete for the visible root while keeping create and edit', () => {
    const fixture = create(groupNode({ id: 1, parentId: null }), null, {
      canWrite: true,
      isRoot: true,
    });
    const element = fixture.nativeElement as HTMLElement;

    expect(buttonLabels(element)).toEqual(['New subgroup', 'Edit']);
  });
});
