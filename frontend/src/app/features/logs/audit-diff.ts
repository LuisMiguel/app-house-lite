export type AuditDiffChange = 'added' | 'removed' | 'modified' | 'unchanged';

export interface AuditDiffRow {
  readonly field: string;
  readonly previous: string;
  readonly next: string;
  readonly change: AuditDiffChange;
}

// Preserve the UTF-16 code unit order used by the default Array.prototype.sort().
function compareKeys(left: string, right: string): number {
  return left < right ? -1 : Number(left > right);
}

function toFieldMap(value: unknown): Record<string, unknown> {
  if (value === null || value === undefined || typeof value !== 'object' || Array.isArray(value)) {
    return {};
  }
  const map: Record<string, unknown> = {};
  for (const [key, entry] of Object.entries(value as Record<string, unknown>)) {
    map[key] = entry;
  }
  return map;
}

export function canonicalizeAuditValue(value: unknown): string {
  if (value === null) {
    return 'null';
  }
  if (Array.isArray(value)) {
    return `[${value.map((item) => canonicalizeAuditValue(item)).join(',')}]`;
  }
  if (typeof value === 'object') {
    const record = value as Record<string, unknown>;
    const fields = Object.keys(record)
      .sort(compareKeys)
      .map((key) => `${JSON.stringify(key)}:${canonicalizeAuditValue(record[key])}`);
    return `{${fields.join(',')}}`;
  }
  if (typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean') {
    return JSON.stringify(value);
  }
  const serialized = JSON.stringify(value);
  return serialized ?? 'undefined';
}

export function formatAuditValue(value: unknown, emptyText = ''): string {
  if (value === undefined) {
    return emptyText;
  }
  try {
    const serialized = JSON.stringify(value, null, 2);
    return serialized ?? emptyText;
  } catch {
    return emptyText;
  }
}

function classifyChange(
  hasPrevious: boolean,
  hasNext: boolean,
  previous: unknown,
  next: unknown,
): AuditDiffChange {
  if (!hasPrevious) {
    return 'added';
  }
  if (!hasNext) {
    return 'removed';
  }
  return canonicalizeAuditValue(previous) === canonicalizeAuditValue(next)
    ? 'unchanged'
    : 'modified';
}

export function buildAuditDiff(
  previousValue: unknown,
  newValue: unknown,
  emptyText = '',
): readonly AuditDiffRow[] {
  const previous = toFieldMap(previousValue);
  const next = toFieldMap(newValue);
  const fields = [...new Set([...Object.keys(previous), ...Object.keys(next)])].sort(compareKeys);

  return fields.map((field) => {
    const hasPrevious = Object.prototype.hasOwnProperty.call(previous, field);
    const hasNext = Object.prototype.hasOwnProperty.call(next, field);
    const previousField = hasPrevious ? previous[field] : undefined;
    const nextField = hasNext ? next[field] : undefined;
    return {
      field,
      previous: hasPrevious ? formatAuditValue(previousField, emptyText) : emptyText,
      next: hasNext ? formatAuditValue(nextField, emptyText) : emptyText,
      change: classifyChange(hasPrevious, hasNext, previousField, nextField),
    };
  });
}

export function auditChangeKey(change: AuditDiffChange): string {
  return `logs.detail.changes.${change}`;
}
