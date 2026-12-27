import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';

export interface GroupNode {
  readonly id: number;
  readonly name: string;
  readonly description: string;
  readonly parentId: number | null;
  readonly createdAt: string;
  readonly version: number;
  readonly children: GroupNode[];
}

export interface GroupTreeState {
  readonly selectedId: number | null;
  readonly expandedIds: readonly number[];
}

function isValidId(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value);
}

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

function normalizeChildren(raw: GroupTreeNodeResponse): GroupNode[] {
  const children: unknown = raw.children;
  if (!Array.isArray(children)) {
    return [];
  }
  return normalizeGroupTree(children as readonly (GroupTreeNodeResponse | null | undefined)[]);
}

export function normalizeGroupTree(
  nodes: readonly (GroupTreeNodeResponse | null | undefined)[] | null | undefined,
): GroupNode[] {
  if (!nodes) {
    return [];
  }

  const normalized: GroupNode[] = [];
  for (const raw of nodes) {
    if (raw === null || raw === undefined) {
      continue;
    }
    const id = raw.id;
    if (!isValidId(id)) {
      continue;
    }
    normalized.push({
      id,
      name: typeof raw.name === 'string' ? raw.name : '',
      description: typeof raw.description === 'string' ? raw.description : '',
      parentId: isValidId(raw.parentId) ? raw.parentId : null,
      createdAt: typeof raw.createdAt === 'string' ? raw.createdAt : '',
      version: isValidVersion(raw.version) ? raw.version : 0,
      children: normalizeChildren(raw),
    });
  }
  return normalized;
}

export function collectIds(nodes: readonly GroupNode[]): readonly number[] {
  const ids: number[] = [];
  for (const node of nodes) {
    ids.push(node.id);
    ids.push(...collectIds(node.children));
  }
  return ids;
}

export function findNode(nodes: readonly GroupNode[], id: number): GroupNode | null {
  for (const node of nodes) {
    if (node.id === id) {
      return node;
    }
    const match = findNode(node.children, id);
    if (match !== null) {
      return match;
    }
  }
  return null;
}

export function findParent(nodes: readonly GroupNode[], id: number): GroupNode | null {
  for (const node of nodes) {
    if (node.children.some((child) => child.id === id)) {
      return node;
    }
  }
  for (const node of nodes) {
    const parent = findParent(node.children, id);
    if (parent !== null) {
      return parent;
    }
  }
  return null;
}

export function descendantIds(nodes: readonly GroupNode[], id: number): readonly number[] {
  const node = findNode(nodes, id);
  return node === null ? [] : collectIds([node]);
}

export function isRoot(nodes: readonly GroupNode[], id: number): boolean {
  return nodes.some((node) => node.id === id);
}

function pathToId(nodes: readonly GroupNode[], id: number): readonly number[] | null {
  for (const node of nodes) {
    if (node.id === id) {
      return [];
    }
    const childPath = pathToId(node.children, id);
    if (childPath !== null) {
      return [node.id, ...childPath];
    }
  }
  return null;
}

export function ancestorIds(nodes: readonly GroupNode[], id: number): readonly number[] {
  const path = pathToId(nodes, id);
  return path ?? [];
}

export function reconcile(
  tree: readonly GroupNode[],
  state: GroupTreeState,
): GroupTreeState {
  const existingIds = new Set(collectIds(tree));
  const expandedIds = [...new Set(state.expandedIds.filter((id) => existingIds.has(id)))];
  const selectedId =
    state.selectedId !== null && existingIds.has(state.selectedId) ? state.selectedId : null;
  return { selectedId, expandedIds };
}
