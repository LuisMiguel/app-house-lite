import {
  applyFilters,
  clearFilters,
  DEFAULT_LOGS_QUERY,
  DEFAULT_PAGE_SIZE,
  isoToLocalMinute,
  localMinuteEndToIso,
  localMinuteStartToIso,
  MAX_PAGE_SIZE,
  PAGE_SIZE_OPTIONS,
  parseLogsQuery,
  serializeLogsQuery,
  switchTab,
  type LogsQuery,
  type QueryParamReader,
} from './logs-query';

function reader(values: Record<string, string> = {}): QueryParamReader {
  return { get: (name) => values[name] ?? null };
}

function serializeToReader(query: LogsQuery): QueryParamReader {
  const serialized = serializeLogsQuery(query) as Record<string, unknown>;
  return {
    get: (name) => {
      const value = serialized[name];
      return typeof value === 'string' ? value : null;
    },
  };
}

describe('logs-query', () => {
  it('exposes pagination constants', () => {
    expect(PAGE_SIZE_OPTIONS).toEqual([10, 20, 50, 100]);
    expect(DEFAULT_PAGE_SIZE).toBe(20);
    expect(MAX_PAGE_SIZE).toBe(100);
  });

  it('parses an empty query with defaults', () => {
    expect(parseLogsQuery(reader())).toEqual(DEFAULT_LOGS_QUERY);
  });

  it('parses every valid access query parameter', () => {
    const query = parseLogsQuery(
      reader({
        tab: 'access',
        userId: '42',
        type: 'LOGIN_DENIED_DOMAIN',
        from: '2026-01-15T10:00:00+02:00',
        to: '2026-01-15T12:00:00Z',
        page: '3',
        size: '50',
      }),
    );

    expect(query).toEqual({
      tab: 'access',
      userId: 42,
      type: 'LOGIN_DENIED_DOMAIN',
      action: null,
      from: '2026-01-15T08:00:00.000Z',
      to: '2026-01-15T12:00:00.000Z',
      page: 3,
      size: 50,
    });
  });

  it('parses audit filters and keeps only the active tab specific filter', () => {
    expect(
      parseLogsQuery(
        reader({
          tab: 'audit',
          action: 'MAIL_FILTER_RUN_MANUAL',
          type: 'LOGIN_OK',
          page: '0',
          size: '100',
        }),
      ),
    ).toEqual({
      tab: 'audit',
      userId: null,
      type: null,
      action: 'MAIL_FILTER_RUN_MANUAL',
      from: null,
      to: null,
      page: 0,
      size: 100,
    });

    expect(
      parseLogsQuery(
        reader({
          tab: 'access',
          action: 'USER_APPROVED',
          type: 'LOGOUT',
        }),
      ).action,
    ).toBeNull();
  });

  it('ignores invalid values and applies defaults', () => {
    expect(
      parseLogsQuery(
        reader({
          tab: 'other',
          userId: '0',
          type: 'UNKNOWN_TYPE',
          action: 'lowercase_action',
          from: 'not-a-date',
          to: '',
          page: '-2',
          size: '0',
        }),
      ),
    ).toEqual(DEFAULT_LOGS_QUERY);

    expect(
      parseLogsQuery(
        reader({
          tab: 'audit',
          userId: '1.5',
          action: 'bad action',
          from: '2026-13-40T10:00:00Z',
          page: 'abc',
          size: '101',
        }),
      ),
    ).toEqual({
      ...DEFAULT_LOGS_QUERY,
      tab: 'audit',
    });

    expect(parseLogsQuery(reader({ userId: '-1', page: '1.5', size: '1.5' }))).toEqual(
      DEFAULT_LOGS_QUERY,
    );
    expect(parseLogsQuery(reader({ size: '1' })).size).toBe(1);
    expect(parseLogsQuery(reader({ size: '100' })).size).toBe(100);
  });

  it('drops both dates when the range is inverted and accepts equal or ascending ranges', () => {
    const inverted = parseLogsQuery(
      reader({
        from: '2026-01-16T10:00:00Z',
        to: '2026-01-15T10:00:00Z',
      }),
    );
    expect(inverted.from).toBeNull();
    expect(inverted.to).toBeNull();

    const equal = parseLogsQuery(
      reader({
        from: '2026-01-15T10:00:00Z',
        to: '2026-01-15T10:00:00Z',
      }),
    );
    expect(equal.from).toBe('2026-01-15T10:00:00.000Z');
    expect(equal.to).toBe('2026-01-15T10:00:00.000Z');

    const ascending = parseLogsQuery(
      reader({
        from: '2026-01-15T10:00:00Z',
        to: '2026-01-15T11:00:00Z',
      }),
    );
    expect(ascending.from).toBe('2026-01-15T10:00:00.000Z');
    expect(ascending.to).toBe('2026-01-15T11:00:00.000Z');
  });

  it('serializes a canonical URL omitting defaults and inactive filters', () => {
    expect(serializeLogsQuery(DEFAULT_LOGS_QUERY)).toEqual({});

    expect(
      serializeLogsQuery({
        tab: 'access',
        userId: 7,
        type: 'LOGIN_OK',
        action: 'USER_APPROVED',
        from: '2026-01-15T10:00:00.000Z',
        to: '2026-01-15T11:00:00.000Z',
        page: 2,
        size: 50,
      }),
    ).toEqual({
      userId: '7',
      type: 'LOGIN_OK',
      from: '2026-01-15T10:00:00.000Z',
      to: '2026-01-15T11:00:00.000Z',
      page: '2',
      size: '50',
    });

    expect(
      serializeLogsQuery({
        tab: 'audit',
        userId: 7,
        type: 'LOGIN_OK',
        action: 'MAIL_FILTER_RUN_MANUAL',
        from: null,
        to: null,
        page: 0,
        size: 20,
      }),
    ).toEqual({
      tab: 'audit',
      userId: '7',
      action: 'MAIL_FILTER_RUN_MANUAL',
    });
  });

  it('round trips any canonical query through serialization and parsing', () => {
    const queries: readonly LogsQuery[] = [
      DEFAULT_LOGS_QUERY,
      {
        tab: 'access',
        userId: 5,
        type: 'LOGOUT',
        action: null,
        from: '2026-01-15T10:30:00.000Z',
        to: '2026-01-15T12:30:59.999Z',
        page: 4,
        size: 10,
      },
      {
        tab: 'audit',
        userId: null,
        type: null,
        action: 'MAIL_ATTACHMENT_DOWNLOADED',
        from: null,
        to: null,
        page: 1,
        size: 100,
      },
    ];

    for (const query of queries) {
      expect(parseLogsQuery(serializeToReader(query))).toEqual(query);
    }
  });

  it('applies filters resetting pagination and keeping only active tab filters', () => {
    const base: LogsQuery = {
      tab: 'access',
      userId: null,
      type: null,
      action: null,
      from: null,
      to: null,
      page: 3,
      size: 50,
    };

    expect(
      applyFilters(base, {
        userId: 9,
        type: 'LOGIN_FAILED',
        action: 'USER_APPROVED',
        from: '2026-01-15T10:00:00.000Z',
        to: '2026-01-15T11:00:00.000Z',
      }),
    ).toEqual({
      tab: 'access',
      userId: 9,
      type: 'LOGIN_FAILED',
      action: null,
      from: '2026-01-15T10:00:00.000Z',
      to: '2026-01-15T11:00:00.000Z',
      page: 0,
      size: 50,
    });

    expect(
      applyFilters(
        { ...base, tab: 'audit' },
        {
          userId: -1,
          type: 'LOGIN_OK',
          action: 'USER_APPROVED',
          from: '2026-01-16T10:00:00Z',
          to: '2026-01-15T10:00:00Z',
        },
      ),
    ).toEqual({
      tab: 'audit',
      userId: null,
      type: null,
      action: 'USER_APPROVED',
      from: null,
      to: null,
      page: 0,
      size: 50,
    });

    expect(
      applyFilters(base, {
        userId: null,
        type: null,
        action: 'invalid action',
        from: null,
        to: null,
      }),
    ).toEqual({ ...base, page: 0 });
  });

  it('clears filters preserving tab, size and resetting page', () => {
    expect(
      clearFilters({
        tab: 'audit',
        userId: 3,
        type: null,
        action: 'USER_REJECTED',
        from: '2026-01-15T10:00:00.000Z',
        to: '2026-01-15T11:00:00.000Z',
        page: 5,
        size: 10,
      }),
    ).toEqual({
      tab: 'audit',
      userId: null,
      type: null,
      action: null,
      from: null,
      to: null,
      page: 0,
      size: 10,
    });
  });

  it('switches tabs keeping common filters and dropping the previous specific filter', () => {
    const accessQuery: LogsQuery = {
      tab: 'access',
      userId: 4,
      type: 'LOGIN_OK',
      action: null,
      from: '2026-01-15T10:00:00.000Z',
      to: '2026-01-15T11:00:00.000Z',
      page: 2,
      size: 10,
    };

    expect(switchTab(accessQuery, 'audit')).toEqual({
      tab: 'audit',
      userId: 4,
      type: null,
      action: null,
      from: '2026-01-15T10:00:00.000Z',
      to: '2026-01-15T11:00:00.000Z',
      page: 0,
      size: 10,
    });

    const auditQuery: LogsQuery = {
      ...accessQuery,
      tab: 'audit',
      type: null,
      action: 'GROUP_UPDATED',
    };

    expect(switchTab(auditQuery, 'access')).toEqual({
      tab: 'access',
      userId: 4,
      type: null,
      action: null,
      from: '2026-01-15T10:00:00.000Z',
      to: '2026-01-15T11:00:00.000Z',
      page: 0,
      size: 10,
    });
  });

  it('converts local datetime minutes to ISO boundaries and back', () => {
    const expectedStart = new Date(2026, 0, 15, 10, 30, 0, 0).toISOString();
    const expectedEnd = new Date(2026, 0, 15, 10, 30, 59, 999).toISOString();

    expect(localMinuteStartToIso('2026-01-15T10:30')).toBe(expectedStart);
    expect(localMinuteEndToIso('2026-01-15T10:30')).toBe(expectedEnd);
    expect(isoToLocalMinute(expectedStart)).toBe('2026-01-15T10:30');
    expect(isoToLocalMinute(expectedEnd)).toBe('2026-01-15T10:30');
  });

  it('returns null or empty for invalid local and ISO date values', () => {
    expect(localMinuteStartToIso('')).toBeNull();
    expect(localMinuteStartToIso('2026-01-15')).toBeNull();
    expect(localMinuteStartToIso('2026-01-15 10:30')).toBeNull();
    expect(localMinuteStartToIso('2026-02-30T10:00')).toBeNull();
    expect(localMinuteStartToIso('2026-01-15T25:00')).toBeNull();
    expect(localMinuteEndToIso('not-a-date')).toBeNull();
    expect(localMinuteEndToIso('2026-01-15T10:60')).toBeNull();
    expect(isoToLocalMinute(null)).toBe('');
    expect(isoToLocalMinute('not-a-date')).toBe('');
  });
});
