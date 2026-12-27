import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import {
  ancestorIds,
  collectIds,
  descendantIds,
  findNode,
  findParent,
  isRoot,
  normalizeGroupTree,
  reconcile,
} from './group-tree';

const RAW_TREE: readonly GroupTreeNodeResponse[] = [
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
        description: 'Child group',
        parentId: 1,
        createdAt: '2026-01-02T00:00:00Z',
        version: 2,
        children: [
          {
            id: 3,
            name: 'Grandchild',
            parentId: 2,
            version: 3,
            children: [],
          },
        ],
      },
      {
        id: 4,
        name: 'Sibling',
        parentId: 1,
        version: 1,
      },
    ],
  },
  {
    id: 5,
    name: 'Second root',
    parentId: 99,
    version: 4,
    children: [],
  },
];

const TREE = normalizeGroupTree(RAW_TREE);

describe('group-tree', () => {
  it('normalizes a nested tree and tolerates missing values', () => {
    const normalized = normalizeGroupTree([
      null,
      undefined,
      {},
      { id: 1.5, name: 'Invalid id' },
      {
        id: 10,
        name: 'Valid',
        description: undefined,
        parentId: undefined,
        createdAt: undefined,
        version: -1,
        children: [{ id: 11, name: 'Leaf', parentId: 10, version: 2 }],
      },
    ]);

    expect(normalized).toEqual([
      {
        id: 10,
        name: 'Valid',
        description: '',
        parentId: null,
        createdAt: '',
        version: 0,
        children: [
          {
            id: 11,
            name: 'Leaf',
            description: '',
            parentId: 10,
            createdAt: '',
            version: 2,
            children: [],
          },
        ],
      },
    ]);
    expect(normalizeGroupTree(null)).toEqual([]);
    expect(normalizeGroupTree(undefined)).toEqual([]);
  });

  it('collects ids in preorder', () => {
    expect(collectIds(TREE)).toEqual([1, 2, 3, 4, 5]);
  });

  it('finds nodes and parents by id', () => {
    expect(findNode(TREE, 3)?.name).toBe('Grandchild');
    expect(findNode(TREE, 999)).toBeNull();
    expect(findParent(TREE, 3)?.id).toBe(2);
    expect(findParent(TREE, 2)?.id).toBe(1);
    expect(findParent(TREE, 1)).toBeNull();
    expect(findParent(TREE, 5)).toBeNull();
    expect(findParent(TREE, 999)).toBeNull();
  });

  it('returns descendants including the node itself', () => {
    expect(descendantIds(TREE, 1)).toEqual([1, 2, 3, 4]);
    expect(descendantIds(TREE, 2)).toEqual([2, 3]);
    expect(descendantIds(TREE, 3)).toEqual([3]);
    expect(descendantIds(TREE, 999)).toEqual([]);
  });

  it('identifies level 0 roots of the visible tree', () => {
    expect(isRoot(TREE, 1)).toBe(true);
    expect(isRoot(TREE, 5)).toBe(true);
    expect(isRoot(TREE, 2)).toBe(false);
    expect(isRoot(TREE, 999)).toBe(false);
  });

  it('returns ancestor ids from parent to root', () => {
    expect(ancestorIds(TREE, 3)).toEqual([1, 2]);
    expect(ancestorIds(TREE, 2)).toEqual([1]);
    expect(ancestorIds(TREE, 1)).toEqual([]);
    expect(ancestorIds(TREE, 999)).toEqual([]);
  });

  it('reconciles selection and expansion dropping unknown ids and duplicates', () => {
    expect(
      reconcile(TREE, {
        selectedId: 3,
        expandedIds: [1, 2, 999, 1],
      }),
    ).toEqual({
      selectedId: 3,
      expandedIds: [1, 2],
    });
    expect(
      reconcile(TREE, {
        selectedId: 999,
        expandedIds: [999],
      }),
    ).toEqual({
      selectedId: null,
      expandedIds: [],
    });
  });
});
