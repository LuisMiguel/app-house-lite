import {
  applyMailMessagesFilters,
  changeMailMessagesPage,
  changeMailMessagesPageSize,
  clearMailMessagesFilters,
  DEFAULT_MAIL_MESSAGES_PAGE_SIZE,
  DEFAULT_MAIL_MESSAGES_QUERY,
  hasMailMessagesFilters,
  isoToLocalMinute,
  localMinuteEndToIso,
  localMinuteStartToIso,
  MAIL_MESSAGES_PAGE_SIZE_OPTIONS,
  MAX_MAIL_MESSAGES_PAGE_SIZE,
  MAX_MAIL_MESSAGES_SENDER_LENGTH,
  MAX_MAIL_MESSAGES_SUBJECT_LENGTH,
  parseMailMessagesQuery,
  serializeMailMessagesQuery,
  switchMailMessagesAccount,
  toMailMessagesApiQuery,
  type MailMessagesQuery,
  type QueryParamReader,
} from './mail-messages-query';

function reader(values: Record<string, string> = {}): QueryParamReader {
  return { get: (name: string) => values[name] ?? null };
}

function serializeToReader(query: MailMessagesQuery): QueryParamReader {
  const serialized = serializeMailMessagesQuery(query) as Record<string, unknown>;
  return {
    get: (name: string) => {
      const value = serialized[name];
      return typeof value === 'string' ? value : null;
    },
  };
}

function query(overrides: Partial<MailMessagesQuery> = {}): MailMessagesQuery {
  return {
    accountId: 5,
    sender: null,
    subject: null,
    from: null,
    to: null,
    page: 0,
    size: DEFAULT_MAIL_MESSAGES_PAGE_SIZE,
    ...overrides,
  };
}

describe('mail-messages-query', () => {
  it('exposes pagination and filter limit constants', () => {
    expect(MAIL_MESSAGES_PAGE_SIZE_OPTIONS).toEqual([10, 20, 50]);
    expect(DEFAULT_MAIL_MESSAGES_PAGE_SIZE).toBe(20);
    expect(MAX_MAIL_MESSAGES_PAGE_SIZE).toBe(100);
    expect(MAX_MAIL_MESSAGES_SENDER_LENGTH).toBe(500);
    expect(MAX_MAIL_MESSAGES_SUBJECT_LENGTH).toBe(1000);
  });

  it('parses an empty query with defaults', () => {
    expect(parseMailMessagesQuery(reader())).toEqual(DEFAULT_MAIL_MESSAGES_QUERY);
  });

  it('parses every valid query parameter and canonicalizes dates and text', () => {
    const parsed = parseMailMessagesQuery(
      reader({
        account: '12',
        sender: '  Ada  ',
        subject: '  Invoice  ',
        from: '2026-01-15T10:00:00+02:00',
        to: '2026-01-15T12:00:00Z',
        page: '3',
        size: '50',
      }),
    );

    expect(parsed).toEqual({
      accountId: 12,
      sender: 'Ada',
      subject: 'Invoice',
      from: '2026-01-15T08:00:00.000Z',
      to: '2026-01-15T12:00:00.000Z',
      page: 3,
      size: 50,
    });
  });

  it('discards invalid account, page, size and date values', () => {
    expect(
      parseMailMessagesQuery(
        reader({
          account: '0',
          page: '-1',
          size: '101',
          from: 'not-a-date',
          to: '2026-01-15T12:00:00Z',
        }),
      ),
    ).toEqual({
      accountId: null,
      sender: null,
      subject: null,
      from: null,
      to: '2026-01-15T12:00:00.000Z',
      page: 0,
      size: 20,
    });
    expect(parseMailMessagesQuery(reader({ account: 'abc', page: 'x', size: '0' }))).toEqual(
      DEFAULT_MAIL_MESSAGES_QUERY,
    );
  });

  it('ignores sender and subject values exceeding their limits or blank', () => {
    expect(
      parseMailMessagesQuery(
        reader({
          sender: 's'.repeat(MAX_MAIL_MESSAGES_SENDER_LENGTH + 1),
          subject: 't'.repeat(MAX_MAIL_MESSAGES_SUBJECT_LENGTH + 1),
        }),
      ),
    ).toEqual(DEFAULT_MAIL_MESSAGES_QUERY);

    const maxValues = parseMailMessagesQuery(
      reader({
        sender: `  ${'s'.repeat(MAX_MAIL_MESSAGES_SENDER_LENGTH)}  `,
        subject: `  ${'t'.repeat(MAX_MAIL_MESSAGES_SUBJECT_LENGTH)}  `,
      }),
    );
    expect(maxValues.sender).toHaveLength(MAX_MAIL_MESSAGES_SENDER_LENGTH);
    expect(maxValues.subject).toHaveLength(MAX_MAIL_MESSAGES_SUBJECT_LENGTH);
    expect(parseMailMessagesQuery(reader({ sender: '   ', subject: '   ' }))).toEqual(
      DEFAULT_MAIL_MESSAGES_QUERY,
    );
  });

  it('discards both dates when from is later than to', () => {
    expect(
      parseMailMessagesQuery(
        reader({
          from: '2026-01-16T00:00:00Z',
          to: '2026-01-15T00:00:00Z',
        }),
      ),
    ).toEqual(DEFAULT_MAIL_MESSAGES_QUERY);
  });

  it('serializes only non-default and non-null values canonically', () => {
    expect(serializeMailMessagesQuery(DEFAULT_MAIL_MESSAGES_QUERY)).toEqual({});
    expect(
      serializeMailMessagesQuery(
        query({
          sender: 'Ada',
          subject: 'Invoice',
          from: '2026-01-15T08:00:00.000Z',
          to: '2026-01-15T12:00:00.000Z',
          page: 2,
          size: 50,
        }),
      ),
    ).toEqual({
      account: '5',
      sender: 'Ada',
      subject: 'Invoice',
      from: '2026-01-15T08:00:00.000Z',
      to: '2026-01-15T12:00:00.000Z',
      page: '2',
      size: '50',
    });
  });

  it('round-trips a parsed and serialized query', () => {
    const parsed = parseMailMessagesQuery(
      reader({
        account: '12',
        sender: ' Ada ',
        subject: ' Invoice ',
        from: '2026-01-15T10:00:00+02:00',
        to: '2026-01-15T12:00:00Z',
        page: '3',
        size: '50',
      }),
    );

    expect(parseMailMessagesQuery(serializeToReader(parsed))).toEqual(parsed);
  });

  it('applies filters, resets the page and keeps account and size', () => {
    const applied = applyMailMessagesFilters(query({ page: 4, size: 50 }), {
      sender: '  Ada  ',
      subject: '  Invoice  ',
      from: '2026-01-15T10:00:00+02:00',
      to: '2026-01-15T12:00:00Z',
    });

    expect(applied).toEqual({
      accountId: 5,
      sender: 'Ada',
      subject: 'Invoice',
      from: '2026-01-15T08:00:00.000Z',
      to: '2026-01-15T12:00:00.000Z',
      page: 0,
      size: 50,
    });
  });

  it('ignores invalid filters and discards inverted ranges when applying', () => {
    expect(
      applyMailMessagesFilters(query({ page: 2 }), {
        sender: 's'.repeat(MAX_MAIL_MESSAGES_SENDER_LENGTH + 1),
        subject: '   ',
        from: '2026-01-16T00:00:00Z',
        to: '2026-01-15T00:00:00Z',
      }),
    ).toEqual(query());
  });

  it('clears filters while keeping the selected account and size', () => {
    expect(
      clearMailMessagesFilters(
        query({
          sender: 'Ada',
          subject: 'Invoice',
          from: '2026-01-15T08:00:00.000Z',
          to: '2026-01-15T12:00:00.000Z',
          page: 3,
          size: 50,
        }),
      ),
    ).toEqual(query({ size: 50 }));
  });

  it('switches account keeping filters and resetting the page', () => {
    const current = query({ sender: 'Ada', subject: 'Invoice', page: 3, size: 50 });

    expect(switchMailMessagesAccount(current, 9)).toEqual({
      ...current,
      accountId: 9,
      page: 0,
    });
    expect(switchMailMessagesAccount(current, 0).accountId).toBeNull();
    expect(switchMailMessagesAccount(current, null).accountId).toBeNull();
  });

  it('changes page and validates page size resetting to page zero', () => {
    expect(changeMailMessagesPage(query({ page: 2 }), 4)).toEqual(query({ page: 4 }));
    expect(changeMailMessagesPage(query({ page: 2 }), -1)).toEqual(query({ page: 0 }));
    expect(changeMailMessagesPage(query({ page: 2 }), 1.5)).toEqual(query({ page: 0 }));

    expect(changeMailMessagesPageSize(query({ page: 4 }), 50)).toEqual(
      query({ page: 0, size: 50 }),
    );
    expect(changeMailMessagesPageSize(query({ page: 4 }), 0)).toEqual(query({ page: 0 }));
    expect(changeMailMessagesPageSize(query({ page: 4, size: 50 }), 101)).toEqual(
      query({ page: 0, size: 20 }),
    );
  });

  it('detects whether any filter is active', () => {
    expect(hasMailMessagesFilters(query())).toBe(false);
    expect(hasMailMessagesFilters(query({ sender: 'Ada' }))).toBe(true);
    expect(hasMailMessagesFilters(query({ subject: 'Invoice' }))).toBe(true);
    expect(hasMailMessagesFilters(query({ from: '2026-01-15T08:00:00.000Z' }))).toBe(true);
    expect(hasMailMessagesFilters(query({ to: '2026-01-15T12:00:00.000Z' }))).toBe(true);
  });

  it('builds the API query with only present filters', () => {
    expect(toMailMessagesApiQuery(DEFAULT_MAIL_MESSAGES_QUERY)).toEqual({ page: 0, size: 20 });
    expect(
      toMailMessagesApiQuery(
        query({
          sender: 'Ada',
          subject: 'Invoice',
          from: '2026-01-15T08:00:00.000Z',
          to: '2026-01-15T12:00:00.000Z',
          page: 2,
          size: 50,
        }),
      ),
    ).toEqual({
      page: 2,
      size: 50,
      sender: 'Ada',
      subject: 'Invoice',
      from: '2026-01-15T08:00:00.000Z',
      to: '2026-01-15T12:00:00.000Z',
    });
  });

  it('reuses the local date conversion helpers from logs-query', () => {
    expect(localMinuteStartToIso('2026-01-15T10:30')).toBe(
      new Date(2026, 0, 15, 10, 30, 0, 0).toISOString(),
    );
    expect(localMinuteEndToIso('2026-01-15T10:30')).toBe(
      new Date(2026, 0, 15, 10, 30, 59, 999).toISOString(),
    );
    expect(isoToLocalMinute('2026-01-15T10:30:00.000Z')).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/);
  });
});
