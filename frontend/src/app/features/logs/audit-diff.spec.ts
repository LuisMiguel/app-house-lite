import {
  auditChangeKey,
  buildAuditDiff,
  canonicalizeAuditValue,
  formatAuditValue,
} from './audit-diff';

describe('audit-diff', () => {
  it('returns no rows when both values are empty or not objects', () => {
    expect(buildAuditDiff(null, null)).toEqual([]);
    expect(buildAuditDiff(undefined, {})).toEqual([]);
    expect(buildAuditDiff({}, null)).toEqual([]);
    expect(buildAuditDiff([1, 2], [3, 4])).toEqual([]);
    expect(buildAuditDiff('text', 42)).toEqual([]);
  });

  it('classifies added, removed, modified and unchanged fields with deterministic order', () => {
    const rows = buildAuditDiff(
      { name: 'Ada', role: 'READER', removed: 1 },
      { name: 'Ada', role: 'ADMIN', added: null },
      '—',
    );

    expect(rows).toEqual([
      {
        field: 'added',
        previous: '—',
        next: 'null',
        change: 'added',
      },
      {
        field: 'name',
        previous: '"Ada"',
        next: '"Ada"',
        change: 'unchanged',
      },
      {
        field: 'removed',
        previous: '1',
        next: '—',
        change: 'removed',
      },
      {
        field: 'role',
        previous: '"READER"',
        next: '"ADMIN"',
        change: 'modified',
      },
    ]);
  });

  it('distinguishes a missing key from a key whose value is null', () => {
    const addedNull = buildAuditDiff(undefined, { field: null }, 'empty');
    expect(addedNull).toEqual([
      {
        field: 'field',
        previous: 'empty',
        next: 'null',
        change: 'added',
      },
    ]);

    const removedNull = buildAuditDiff({ field: null }, undefined, 'empty');
    expect(removedNull).toEqual([
      {
        field: 'field',
        previous: 'null',
        next: 'empty',
        change: 'removed',
      },
    ]);

    const unchangedNull = buildAuditDiff({ field: null }, { field: null });
    expect(unchangedNull).toEqual([
      {
        field: 'field',
        previous: 'null',
        next: 'null',
        change: 'unchanged',
      },
    ]);
  });

  it('compares nested objects canonically and arrays by order', () => {
    const nestedUnchanged = buildAuditDiff(
      { criteria: { sender: 'a@example.com', hasAttachment: false } },
      { criteria: { hasAttachment: false, sender: 'a@example.com' } },
    );
    expect(nestedUnchanged).toHaveLength(1);
    expect(nestedUnchanged[0]?.change).toBe('unchanged');

    const arrayModified = buildAuditDiff({ list: [1, 2] }, { list: [2, 1] });
    expect(arrayModified).toHaveLength(1);
    expect(arrayModified[0]?.change).toBe('modified');

    const typeModified = buildAuditDiff({ value: 1 }, { value: '1' });
    expect(typeModified[0]?.change).toBe('modified');
  });

  it('formats values as readable indented JSON and uses the empty text for missing values', () => {
    const objectValue = { b: [1, 2], a: { nested: true } };
    expect(formatAuditValue(objectValue)).toBe(JSON.stringify(objectValue, null, 2));
    expect(formatAuditValue(null)).toBe('null');
    expect(formatAuditValue('')).toBe('""');
    expect(formatAuditValue(undefined, '—')).toBe('—');

    const circular: Record<string, unknown> = {};
    circular['self'] = circular;
    expect(formatAuditValue(circular, 'unserializable')).toBe('unserializable');

    const rows = buildAuditDiff(undefined, { payload: objectValue }, 'absent');
    expect(rows[0]).toEqual({
      field: 'payload',
      previous: 'absent',
      next: JSON.stringify(objectValue, null, 2),
      change: 'added',
    });
  });

  it('serializes canonically and maps changes to translation keys', () => {
    expect(canonicalizeAuditValue({ b: 1, a: [true, null] })).toBe(
      '{"a":[true,null],"b":1}',
    );
    expect(canonicalizeAuditValue('text')).toBe('"text"');
    expect(canonicalizeAuditValue(undefined)).toBe('undefined');
    expect(auditChangeKey('added')).toBe('logs.detail.changes.added');
    expect(auditChangeKey('removed')).toBe('logs.detail.changes.removed');
    expect(auditChangeKey('modified')).toBe('logs.detail.changes.modified');
    expect(auditChangeKey('unchanged')).toBe('logs.detail.changes.unchanged');
  });
});
