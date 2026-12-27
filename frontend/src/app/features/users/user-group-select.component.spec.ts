import { TestBed } from '@angular/core/testing';
import { MatSelect } from '@angular/material/select';
import { By } from '@angular/platform-browser';

import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import { UserGroupSelectComponent } from './user-group-select.component';

const TREE: readonly GroupTreeNodeResponse[] = [
  {
    id: 1,
    name: 'Root',
    description: 'Root group',
    createdAt: '2026-01-01T00:00:00Z',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Child',
        parentId: 1,
        version: 2,
        children: [
          { id: 3, name: 'Grandchild', parentId: 2, version: 3, children: [] },
        ],
      },
      { id: 4, name: 'Sibling', parentId: 1, version: 1, children: [] },
    ],
  },
];

describe('UserGroupSelectComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [UserGroupSelectComponent],
      providers: [...provideTranslocoTesting()],
    });
  });

  function create(
    nodes: readonly (GroupTreeNodeResponse | null | undefined)[] | null = TREE,
    selectedId: number | null = null,
    allowEmpty = false,
  ) {
    const fixture = TestBed.createComponent(UserGroupSelectComponent);
    fixture.componentRef.setInput('nodes', nodes);
    fixture.componentRef.setInput('selectedId', selectedId);
    fixture.componentRef.setInput('allowEmpty', allowEmpty);
    fixture.detectChanges();
    return fixture;
  }

  it('renders translated label, aria-label and depth-indented normalized options', async () => {
    const fixture = create(TREE, 2);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;

    expect(element.querySelector('mat-label')?.textContent).toBe('Group');
    expect(select.ariaLabel).toBe('Select group');
    expect(select.value).toBe(2);
    expect(select.options.map((option) => option.value)).toEqual([1, 2, 3, 4]);
    expect(select.options.map((option) => option.viewValue)).toEqual([
      'Root',
      'Child',
      'Grandchild',
      'Sibling',
    ]);
    const paddings = select.options.map((option) => {
      const host = (
        option as unknown as { _getHostElement(): HTMLElement }
      )._getHostElement();
      const label = host.querySelector<HTMLElement>('.app-user-group-select__label');
      return label?.style.paddingLeft;
    });
    expect(paddings).toEqual(['0rem', '1.25rem', '2.5rem', '1.25rem']);
  });

  it('adds an optional empty option for filters and emits the selected value', async () => {
    const fixture = create(TREE, null, true);
    await fixture.whenStable();
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;

    expect(select.options.map((option) => option.value)).toEqual([null, 1, 2, 3, 4]);
    expect(select.options.first.viewValue).toBe('All groups');

    const emitted: (number | null)[] = [];
    fixture.componentInstance.selectionChange.subscribe((value) => emitted.push(value));
    const component = fixture.componentInstance as unknown as {
      onSelectionChange(event: { value: unknown }): void;
    };

    component.onSelectionChange({ value: 3 });
    component.onSelectionChange({ value: null });
    component.onSelectionChange({ value: 'invalid' });
    expect(emitted).toEqual([3, null, null]);
  });

  it('omits the empty option by default', async () => {
    const fixture = create();
    await fixture.whenStable();
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;

    expect(select.options.map((option) => option.value)).toEqual([1, 2, 3, 4]);
  });

  it('supports custom label and aria-label keys', async () => {
    const fixture = TestBed.createComponent(UserGroupSelectComponent);
    fixture.componentRef.setInput('nodes', TREE);
    fixture.componentRef.setInput('labelKey', 'users.group.label');
    fixture.componentRef.setInput('ariaLabelKey', 'users.group.label');
    fixture.detectChanges();
    await fixture.whenStable();
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;

    expect(select.ariaLabel).toBe('Group');
  });

  it('tolerates missing and invalid tree entries', async () => {
    const fixture = create([
      null,
      undefined,
      { id: 1.5, name: 'Invalid' },
      { id: 9, name: 'Valid', children: [{ id: 10, name: 'Nested' }] },
    ]);
    await fixture.whenStable();
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;

    expect(select.options.map((option) => option.value)).toEqual([9, 10]);
    expect(select.options.map((option) => option.viewValue)).toEqual(['Valid', 'Nested']);
  });

  it('renders no options when the tree is null or empty', async () => {
    const fixture = create(null, null, true);
    await fixture.whenStable();
    const select = fixture.debugElement.query(By.directive(MatSelect))
      .componentInstance as MatSelect;

    expect(select.options.map((option) => option.value)).toEqual([null]);
  });
});
