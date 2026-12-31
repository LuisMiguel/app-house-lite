import type { InvoiceDetailResponse } from '../../core/api/generated/models/invoice-detail-response';
import type { InvoiceLineResponse } from '../../core/api/generated/models/invoice-line-response';
import type { InvoicePageResponse } from '../../core/api/generated/models/invoice-page-response';
import type { InvoiceSummaryResponse } from '../../core/api/generated/models/invoice-summary-response';
import {
  DEFAULT_INVOICE_PAGE_SIZE,
  INVOICE_LINE_GROUPS,
  INVOICE_LINE_TYPES,
  INVOICE_NUMBER_MAX_LENGTH,
  INVOICE_PAGE_SIZE_OPTIONS,
  INVOICES_LIST_URL,
  INVOICE_SUPPLIERS,
  INVOICE_TYPES,
  groupInvoiceLines,
  invoiceCurrency,
  invoiceDetailUrl,
  invoiceLineGroupId,
  invoiceLineGroupKey,
  invoiceLineTypeKey,
  invoiceSupplierKey,
  invoiceTypeKey,
  normalizeInvoiceDetail,
  normalizeInvoiceLine,
  normalizeInvoiceLines,
  normalizeInvoicePage,
  normalizeInvoiceSummary,
  normalizeInvoices,
} from './invoice';

function summary(overrides: Partial<InvoiceSummaryResponse> = {}): InvoiceSummaryResponse {
  return {
    id: 7,
    supplierCode: ' IBERDROLA ',
    invoiceType: ' ELECTRICITY ',
    invoiceNumber: ' 2026-0001 ',
    issueDate: '2026-01-15',
    billingPeriodStart: '2025-12-01',
    billingPeriodEnd: '2025-12-31',
    totalAmount: 123.45,
    currency: ' eur ',
    ...overrides,
  };
}

function line(overrides: Partial<InvoiceLineResponse> = {}): InvoiceLineResponse {
  return {
    id: 1,
    lineType: 'POWER_PEAK',
    concept: ' Potencia punta ',
    quantity: 3.45,
    unit: ' kW ',
    unitPrice: 2.5,
    discountPercent: 0,
    amount: 8.63,
    periodEndDate: '2025-12-31',
    sortOrder: 0,
    ...overrides,
  };
}

function detail(overrides: Partial<InvoiceDetailResponse> = {}): InvoiceDetailResponse {
  return {
    ...summary(),
    holderName: ' Ana ',
    supplyAddress: ' Calle Mayor 1 ',
    contractedPlan: ' 2.0TD ',
    contractNumber: ' C-1 ',
    peakPowerKw: 3.45,
    valleyPowerKw: 2.3,
    billedDays: 31,
    expectedPaymentDate: '2026-02-05',
    energyAmount: 80,
    energyDiscountAmount: -5,
    regulatedChargesAmount: 10,
    servicesOtherAmount: 1.5,
    vatAmount: 20,
    ownerGroupId: 3,
    createdAt: '2026-01-15T10:00:00Z',
    lines: [line()],
    ...overrides,
  };
}

describe('invoice model', () => {
  it('exposes stable constants', () => {
    expect(INVOICE_PAGE_SIZE_OPTIONS).toEqual([10, 20, 50]);
    expect(DEFAULT_INVOICE_PAGE_SIZE).toBe(20);
    expect(INVOICE_NUMBER_MAX_LENGTH).toBe(64);
    expect(INVOICES_LIST_URL).toBe('/mantenimiento/facturas');
    expect(INVOICE_SUPPLIERS).toEqual(['IBERDROLA']);
    expect(INVOICE_TYPES).toEqual(['ELECTRICITY']);
    expect(INVOICE_LINE_TYPES).toHaveLength(15);
    expect(INVOICE_LINE_GROUPS).toEqual(['POWER', 'ENERGY', 'SERVICES', 'TOTALS', 'OTHER']);
  });

  it('normalizes invoice summaries and rejects invalid ids', () => {
    expect(normalizeInvoiceSummary(summary())).toEqual({
      id: 7,
      supplierCode: 'IBERDROLA',
      invoiceType: 'ELECTRICITY',
      invoiceNumber: '2026-0001',
      issueDate: '2026-01-15',
      billingPeriodStart: '2025-12-01',
      billingPeriodEnd: '2025-12-31',
      totalAmount: 123.45,
      currency: 'EUR',
    });

    expect(normalizeInvoiceSummary(null)).toBeNull();
    expect(normalizeInvoiceSummary(undefined)).toBeNull();
    expect(normalizeInvoiceSummary(summary({ id: 0 }))).toBeNull();
    expect(normalizeInvoiceSummary(summary({ id: 1.5 }))).toBeNull();
    expect(normalizeInvoiceSummary(summary({ id: -1 }))).toBeNull();
  });

  it('sanitizes dates, numbers, currencies and text', () => {
    const normalized = normalizeInvoiceSummary(
      summary({
        supplierCode: '   ',
        invoiceType: undefined,
        invoiceNumber: '',
        issueDate: '15/01/2026',
        billingPeriodStart: '2026-02-30',
        billingPeriodEnd: null as unknown as string,
        totalAmount: Number.NaN,
        currency: 'EURO',
      }),
    );

    expect(normalized).toEqual({
      id: 7,
      supplierCode: '',
      invoiceType: '',
      invoiceNumber: '',
      issueDate: null,
      billingPeriodStart: null,
      billingPeriodEnd: null,
      totalAmount: null,
      currency: null,
    });
  });

  it('normalizes lists ignoring invalid entries', () => {
    expect(normalizeInvoices(null)).toEqual([]);
    expect(normalizeInvoices(undefined)).toEqual([]);
    expect(normalizeInvoices([summary(), null, summary({ id: 0 }), summary({ id: 8 })])).toEqual([
      normalizeInvoiceSummary(summary()),
      normalizeInvoiceSummary(summary({ id: 8 })),
    ]);
  });

  it('normalizes pages with safe defaults', () => {
    const page: InvoicePageResponse = {
      content: [summary()],
      page: 1,
      size: 10,
      totalElements: 11,
      totalPages: 2,
    };
    expect(normalizeInvoicePage(page)).toEqual({
      content: [normalizeInvoiceSummary(summary())],
      page: 1,
      size: 10,
      totalElements: 11,
      totalPages: 2,
    });

    expect(normalizeInvoicePage(null)).toEqual({
      content: [],
      page: 0,
      size: DEFAULT_INVOICE_PAGE_SIZE,
      totalElements: 0,
      totalPages: 0,
    });

    expect(
      normalizeInvoicePage({
        content: [summary(), summary({ id: 8 })],
        page: -1,
        size: 0,
        totalElements: null as unknown as number,
        totalPages: -3,
      }),
    ).toEqual({
      content: [normalizeInvoiceSummary(summary()), normalizeInvoiceSummary(summary({ id: 8 }))],
      page: 0,
      size: DEFAULT_INVOICE_PAGE_SIZE,
      totalElements: 2,
      totalPages: 1,
    });
  });

  it('maps line types to groups including unknown values', () => {
    expect(invoiceLineGroupId('POWER_PEAK')).toBe('POWER');
    expect(invoiceLineGroupId('POWER_VALLEY')).toBe('POWER');
    expect(invoiceLineGroupId('POWER_TOTAL')).toBe('POWER');
    expect(invoiceLineGroupId('ENERGY_CONSUMPTION')).toBe('ENERGY');
    expect(invoiceLineGroupId('ENERGY_DISCOUNT')).toBe('ENERGY');
    expect(invoiceLineGroupId('REGULATED_BONO_SOCIAL')).toBe('ENERGY');
    expect(invoiceLineGroupId('ELECTRICITY_TAX')).toBe('ENERGY');
    expect(invoiceLineGroupId('ENERGY_TOTAL')).toBe('ENERGY');
    expect(invoiceLineGroupId('SERVICE_METER_RENTAL')).toBe('SERVICES');
    expect(invoiceLineGroupId('SERVICE_EMERGENCY_ELECTRIC')).toBe('SERVICES');
    expect(invoiceLineGroupId('SERVICE_SMART_HOME')).toBe('SERVICES');
    expect(invoiceLineGroupId('SERVICES_TOTAL')).toBe('SERVICES');
    expect(invoiceLineGroupId('SUBTOTAL')).toBe('TOTALS');
    expect(invoiceLineGroupId('VAT')).toBe('TOTALS');
    expect(invoiceLineGroupId('INVOICE_TOTAL')).toBe('TOTALS');
    expect(invoiceLineGroupId('UNKNOWN_TYPE')).toBe('OTHER');
    expect(invoiceLineGroupId(null)).toBe('OTHER');
    expect(invoiceLineGroupId('  ')).toBe('OTHER');
    expect(invoiceLineGroupId(' power_peak ')).toBe('OTHER');
  });

  it('normalizes and sorts invoice lines', () => {
    expect(
      normalizeInvoiceLine(
        line({ id: 5, sortOrder: 2, lineType: ' POWER_PEAK ', concept: ' Concept ' }),
      ),
    ).toEqual({
      id: 5,
      lineType: 'POWER_PEAK',
      concept: 'Concept',
      quantity: 3.45,
      unit: 'kW',
      unitPrice: 2.5,
      discountPercent: 0,
      amount: 8.63,
      periodEndDate: '2025-12-31',
      sortOrder: 2,
    });

    expect(
      normalizeInvoiceLine(
        line({
          id: 6,
          concept: '  ',
          unit: undefined,
          quantity: null as unknown as number,
          unitPrice: Number.POSITIVE_INFINITY,
          discountPercent: Number.NaN,
          amount: null as unknown as number,
          periodEndDate: 'bad-date',
          sortOrder: -2,
        }),
      ),
    ).toEqual({
      id: 6,
      lineType: 'POWER_PEAK',
      concept: '',
      quantity: null,
      unit: null,
      unitPrice: null,
      discountPercent: null,
      amount: null,
      periodEndDate: null,
      sortOrder: 0,
    });

    expect(normalizeInvoiceLine(null)).toBeNull();
    expect(normalizeInvoiceLine(undefined)).toBeNull();
    expect(normalizeInvoiceLine(line({ id: 0 }))).toBeNull();

    expect(normalizeInvoiceLines(null)).toEqual([]);
    expect(normalizeInvoiceLines(undefined)).toEqual([]);
    const lines = normalizeInvoiceLines([
      line({ id: 3, sortOrder: 2 }),
      null,
      line({ id: 1, sortOrder: 1 }),
      line({ id: 2, sortOrder: 1 }),
      line({ id: 0, sortOrder: 0 }),
    ]);
    expect(lines.map((entry) => entry.id)).toEqual([1, 2, 3]);
  });

  it('normalizes invoice details with their lines', () => {
    const normalized = normalizeInvoiceDetail(detail());
    expect(normalized).toMatchObject({
      id: 7,
      holderName: 'Ana',
      supplyAddress: 'Calle Mayor 1',
      contractedPlan: '2.0TD',
      contractNumber: 'C-1',
      peakPowerKw: 3.45,
      valleyPowerKw: 2.3,
      billedDays: 31,
      expectedPaymentDate: '2026-02-05',
      energyAmount: 80,
      energyDiscountAmount: -5,
      regulatedChargesAmount: 10,
      servicesOtherAmount: 1.5,
      vatAmount: 20,
      ownerGroupId: 3,
      createdAt: '2026-01-15T10:00:00.000Z',
    });
    expect(normalized?.lines).toHaveLength(1);

    expect(normalizeInvoiceDetail(null)).toBeNull();
    expect(normalizeInvoiceDetail(undefined)).toBeNull();
    expect(normalizeInvoiceDetail(detail({ id: 0 }))).toBeNull();

    const minimal = normalizeInvoiceDetail(
      detail({
        holderName: '  ',
        supplyAddress: undefined,
        contractedPlan: null as unknown as string,
        contractNumber: '',
        peakPowerKw: Number.NaN,
        valleyPowerKw: null as unknown as number,
        billedDays: -1,
        expectedPaymentDate: 'not-a-date',
        energyAmount: null as unknown as number,
        energyDiscountAmount: null as unknown as number,
        regulatedChargesAmount: null as unknown as number,
        servicesOtherAmount: null as unknown as number,
        vatAmount: null as unknown as number,
        ownerGroupId: 0,
        createdAt: 'invalid',
        lines: undefined,
      }),
    );
    expect(minimal).toMatchObject({
      holderName: null,
      supplyAddress: null,
      contractedPlan: null,
      contractNumber: null,
      peakPowerKw: null,
      valleyPowerKw: null,
      billedDays: null,
      expectedPaymentDate: null,
      energyAmount: null,
      energyDiscountAmount: null,
      regulatedChargesAmount: null,
      servicesOtherAmount: null,
      vatAmount: null,
      ownerGroupId: null,
      createdAt: null,
      lines: [],
    });
  });

  it('groups lines preserving group order and skipping empty groups', () => {
    const lines = normalizeInvoiceLines([
      line({ id: 1, lineType: 'SUBTOTAL', sortOrder: 12 }),
      line({ id: 2, lineType: 'POWER_PEAK', sortOrder: 0 }),
      line({ id: 3, lineType: 'UNKNOWN_X', sortOrder: 20 }),
      line({ id: 4, lineType: 'ENERGY_CONSUMPTION', sortOrder: 3 }),
      line({ id: 5, lineType: 'VAT', sortOrder: 13 }),
    ]);

    const groups = groupInvoiceLines(lines);
    expect(groups.map((group) => group.id)).toEqual(['POWER', 'ENERGY', 'TOTALS', 'OTHER']);
    expect(groups.map((group) => group.lines.map((entry) => entry.id))).toEqual([
      [2],
      [4],
      [1, 5],
      [3],
    ]);
  });

  it('builds translation keys with safe fallbacks', () => {
    expect(invoiceSupplierKey('iberdrola')).toBe('invoices.suppliers.IBERDROLA');
    expect(invoiceSupplierKey('  IBERDROLA ')).toBe('invoices.suppliers.IBERDROLA');
    expect(invoiceSupplierKey('OTHER')).toBe('invoices.suppliers.UNKNOWN');
    expect(invoiceSupplierKey(null)).toBe('invoices.suppliers.UNKNOWN');
    expect(invoiceSupplierKey('')).toBe('invoices.suppliers.UNKNOWN');

    expect(invoiceTypeKey('electricity')).toBe('invoices.types.ELECTRICITY');
    expect(invoiceTypeKey('OTHER')).toBe('invoices.types.UNKNOWN');
    expect(invoiceTypeKey(undefined)).toBe('invoices.types.UNKNOWN');

    expect(invoiceLineTypeKey('vat')).toBe('invoices.lineTypes.VAT');
    expect(invoiceLineTypeKey('SOMETHING')).toBe('invoices.lineTypes.UNKNOWN');
    expect(invoiceLineTypeKey(null)).toBe('invoices.lineTypes.UNKNOWN');

    expect(invoiceLineGroupKey('TOTALS')).toBe('invoices.lineGroups.TOTALS');
    expect(invoiceLineGroupKey('OTHER')).toBe('invoices.lineGroups.OTHER');

    expect(invoiceCurrency('eur')).toBe('EUR');
    expect(invoiceCurrency('USD')).toBe('USD');
    expect(invoiceCurrency('EURO')).toBe('EUR');
    expect(invoiceCurrency(null)).toBe('EUR');
    expect(invoiceCurrency('')).toBe('EUR');

    expect(invoiceDetailUrl(42)).toBe('/mantenimiento/facturas/42');
  });
});
