import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { MatNestedTreeNode } from '@angular/material/tree';
import { By } from '@angular/platform-browser';

import { provideTranslocoTesting } from '../../../testing/transloco-testing';
import type { GroupNode } from './group-tree';
import { GroupTreeComponent } from './group-tree.component';

const TREE: readonly GroupNode[] = [
  {
    id: 1,
    name: 'Root',
    description: 'Root group',
    parentId: null,
    createdAt: '2026-01-01T00:00:00Z',
    version: 1,
    children: [
      {
        id: 2,
        name: 'Child',
        description: 'Child group',
        parentId: 1,
        createdAt: '2026-01-02T00:00:00Z',
        version: 2,
        children: [
          {
            id: 3,
            name: 'Grandchild',
            description: '',
            parentId: 2,
            createdAt: '',
            version: 3,
            children: [],
          },
        ],
      },
      {
        id: 4,
        name: 'Sibling',
        description: '',
        parentId: 1,
        createdAt: '',
        version: 1,
        children: [],
      },
    ],
  },
];

describe('GroupTreeComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GroupTreeComponent],
      providers: [provideHttpClient(), ...provideTranslocoTesting()],
    });
  });

  function create(
    options: {
      selectedId?: number | null;
      expandedIds?: readonly number[];
      disabledIds?: readonly number[];
    } = {},
  ) {
    const fixture = TestBed.createComponent(GroupTreeComponent);
    fixture.componentRef.setInput('nodes', TREE);
    fixture.componentRef.setInput('selectedId', options.selectedId ?? null);
    fixture.componentRef.setInput('expandedIds', options.expandedIds ?? []);
    fixture.componentRef.setInput('disabledIds', options.disabledIds ?? []);
    fixture.detectChanges();
    return fixture;
  }

  function rows(element: HTMLElement): HTMLElement[] {
    return [...element.querySelectorAll<HTMLElement>('.app-group-tree__row')];
  }

  function selectRow(row: HTMLElement | undefined): void {
    row?.querySelector<HTMLButtonElement>('.app-group-tree__label')?.click();
  }

  it('renders the nested tree with accessible labels and honours expanded state', () => {
    const fixture = create({ expandedIds: [1, 2], selectedId: 2 });
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('mat-tree')?.getAttribute('aria-label')).toBe('Groups tree');
    expect(rows(element).map((row) => row.textContent?.trim())).toEqual([
      'Root',
      'Child',
      'Grandchild',
      'Sibling',
    ]);
    const nodes = [...element.querySelectorAll<HTMLElement>('mat-nested-tree-node')];
    expect(nodes).toHaveLength(4);
    expect(nodes[0]?.getAttribute('aria-expanded')).toBe('true');
    expect(nodes[0]?.getAttribute('aria-selected')).toBe('false');
    expect(nodes[1]?.getAttribute('aria-selected')).toBe('true');
    expect(nodes[0]?.getAttribute('aria-level')).toBe('1');
    expect(nodes[1]?.getAttribute('aria-level')).toBe('2');

    const toggle = nodes[0]?.querySelector<HTMLButtonElement>('button[matTreeNodeToggle]');
    expect(toggle?.getAttribute('aria-label')).toBe('Collapse Root');
  });

  it('hides children when a node is collapsed and shows an expand label', () => {
    const fixture = create({ expandedIds: [] });
    const element = fixture.nativeElement as HTMLElement;

    expect(rows(element).map((row) => row.textContent?.trim())).toEqual(['Root']);
    const toggle = element.querySelector<HTMLButtonElement>('button[matTreeNodeToggle]');
    expect(toggle?.getAttribute('aria-label')).toBe('Expand Root');
  });

  it('emits selected nodes on click and ignores disabled nodes', () => {
    const fixture = create({ expandedIds: [1] });
    const element = fixture.nativeElement as HTMLElement;
    const selected: GroupNode[] = [];
    fixture.componentInstance.nodeSelected.subscribe((node) => selected.push(node));

    selectRow(rows(element)[1]);
    expect(selected.map((node) => node.id)).toEqual([2]);

    const disabledFixture = create({ expandedIds: [1], disabledIds: [1] });
    const disabledElement = disabledFixture.nativeElement as HTMLElement;
    const disabledSelected: GroupNode[] = [];
    disabledFixture.componentInstance.nodeSelected.subscribe((node) =>
      disabledSelected.push(node),
    );

    selectRow(rows(disabledElement)[0]);
    expect(disabledSelected).toEqual([]);
    expect(
      disabledElement.querySelector('mat-nested-tree-node')?.getAttribute('aria-disabled'),
    ).toBe('true');
  });

  it('renders new children and names when a refreshed tree snapshot replaces the nodes', () => {
    const fixture = create({ expandedIds: [1, 2], selectedId: 2 });
    const element = fixture.nativeElement as HTMLElement;

    const refreshed: readonly GroupNode[] = [
      {
        id: 1,
        name: 'Root',
        description: 'Root group',
        parentId: null,
        createdAt: '2026-01-01T00:00:00Z',
        version: 2,
        children: [
          {
            id: 2,
            name: 'Renamed',
            description: 'Child group',
            parentId: 1,
            createdAt: '2026-01-02T00:00:00Z',
            version: 3,
            children: [
              {
                id: 3,
                name: 'Grandchild',
                description: '',
                parentId: 2,
                createdAt: '',
                version: 3,
                children: [],
              },
              {
                id: 5,
                name: 'New',
                description: '',
                parentId: 2,
                createdAt: '',
                version: 1,
                children: [],
              },
            ],
          },
          {
            id: 4,
            name: 'Sibling',
            description: '',
            parentId: 1,
            createdAt: '',
            version: 1,
            children: [],
          },
        ],
      },
    ];
    fixture.componentRef.setInput('nodes', refreshed);
    fixture.componentRef.setInput('expandedIds', [1, 2]);
    fixture.detectChanges();

    expect(rows(element).map((row) => row.textContent?.trim())).toEqual([
      'Root',
      'Renamed',
      'Grandchild',
      'New',
      'Sibling',
    ]);
    expect(
      rows(element)[1]?.closest('mat-nested-tree-node')?.getAttribute('aria-selected'),
    ).toBe('true');
  });

  it('emits activation of the focused node from keyboard activation', () => {
    const fixture = create({ expandedIds: [1] });
    const selected: GroupNode[] = [];
    fixture.componentInstance.nodeSelected.subscribe((node) => selected.push(node));

    const node = fixture.debugElement
      .query(By.directive(MatNestedTreeNode))
      .injector.get(MatNestedTreeNode) as MatNestedTreeNode<GroupNode>;
    node.activate();

    expect(selected.map((item) => item.id)).toEqual([1]);
  });

  it('ignores keyboard activation on disabled nodes', () => {
    const fixture = create({ expandedIds: [1], disabledIds: [1] });
    const selected: GroupNode[] = [];
    fixture.componentInstance.nodeSelected.subscribe((node) => selected.push(node));

    const node = fixture.debugElement
      .query(By.directive(MatNestedTreeNode))
      .injector.get(MatNestedTreeNode) as MatNestedTreeNode<GroupNode>;
    node.activate();

    expect(selected).toEqual([]);
  });

  it('emits expansion changes when the toggle is activated', () => {
    const fixture = create({ expandedIds: [] });
    const changes: { id: number; expanded: boolean }[] = [];
    fixture.componentInstance.expansionChange.subscribe((change) => changes.push(change));

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('button[matTreeNodeToggle]')
      ?.click();
    fixture.detectChanges();

    expect(changes).toEqual([{ id: 1, expanded: true }]);
  });
});
