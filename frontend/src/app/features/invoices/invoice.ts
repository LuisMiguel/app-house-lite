import type { InvoiceDetailResponse } from '../../core/api/generated/models/invoice-detail-response';
import type { InvoiceLineResponse } from '../../core/api/generated/models/invoice-line-response';
import type { InvoicePageResponse } from '../../core/api/generated/models/invoice-page-response';
import type { InvoiceSummaryResponse } from '../../core/api/generated/models/invoice-summary-response';

export const INVOICE_PAGE_SIZE_OPTIONS = [10, 20, 50] as const;
export const DEFAULT_INVOICE_PAGE_SIZE = 20;
export const INVOICE_NUMBER_MAX_LENGTH = 64;
export const INVOICES_LIST_URL = '/mantenimiento/facturas';

export const INVOICE_SUPPLIERS = ['IBERDROLA'] as const;
export type InvoiceSupplier = (typeof INVOICE_SUPPLIERS)[number];

export const INVOICE_TYPES = ['ELECTRICITY'] as const;
export type InvoiceType = (typeof INVOICE_TYPES)[number];

export const INVOICE_LINE_TYPES = [
  'POWER_PEAK',
  'POWER_VALLEY',
  'POWER_TOTAL',
  'ENERGY_CONSUMPTION',
  'ENERGY_DISCOUNT',
  'REGULATED_BONO_SOCIAL',
  'ELECTRICITY_TAX',
  'ENERGY_TOTAL',
  'SERVICE_METER_RENTAL',
  'SERVICE_EMERGENCY_ELECTRIC',
  'SERVICE_SMART_HOME',
  'SERVICES_TOTAL',
  'SUBTOTAL',
  'VAT',
  'INVOICE_TOTAL',
] as const;
export type InvoiceLineType = (typeof INVOICE_LINE_TYPES)[number];

export const INVOICE_LINE_GROUPS = [
  'POWER',
  'ENERGY',
  'SERVICES',
  'TOTALS',
  'OTHER',
] as const;
export type InvoiceLineGroupId = (typeof INVOICE_LINE_GROUPS)[number];

const LINE_GROUP_BY_TYPE: Readonly<Record<InvoiceLineType, InvoiceLineGroupId>> = {
  POWER_PEAK: 'POWER',
  POWER_VALLEY: 'POWER',
  POWER_TOTAL: 'POWER',
  ENERGY_CONSUMPTION: 'ENERGY',
  ENERGY_DISCOUNT: 'ENERGY',
  REGULATED_BONO_SOCIAL: 'ENERGY',
  ELECTRICITY_TAX: 'ENERGY',
  ENERGY_TOTAL: 'ENERGY',
  SERVICE_METER_RENTAL: 'SERVICES',
  SERVICE_EMERGENCY_ELECTRIC: 'SERVICES',
  SERVICE_SMART_HOME: 'SERVICES',
  SERVICES_TOTAL: 'SERVICES',
  SUBTOTAL: 'TOTALS',
  VAT: 'TOTALS',
  INVOICE_TOTAL: 'TOTALS',
};

const DATE_ONLY_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const CURRENCY_PATTERN = /^[A-Z]{3}$/;

export interface InvoiceSummary {
  readonly id: number;
  readonly supplierCode: string;
  readonly invoiceType: string;
  readonly invoiceNumber: string;
  readonly issueDate: string | null;
  readonly billingPeriodStart: string | null;
  readonly billingPeriodEnd: string | null;
  readonly totalAmount: number | null;
  readonly currency: string | null;
}

export interface InvoiceLine {
  readonly id: number;
  readonly lineType: string;
  readonly concept: string;
  readonly quantity: number | null;
  readonly unit: string | null;
  readonly unitPrice: number | null;
  readonly discountPercent: number | null;
  readonly amount: number | null;
  readonly periodEndDate: string | null;
  readonly sortOrder: number;
}

export interface InvoiceDetail extends InvoiceSummary {
  readonly holderName: string | null;
  readonly supplyAddress: string | null;
  readonly contractedPlan: string | null;
  readonly contractNumber: string | null;
  readonly peakPowerKw: number | null;
  readonly valleyPowerKw: number | null;
  readonly billedDays: number | null;
  readonly expectedPaymentDate: string | null;
  readonly energyAmount: number | null;
  readonly energyDiscountAmount: number | null;
  readonly regulatedChargesAmount: number | null;
  readonly servicesOtherAmount: number | null;
  readonly vatAmount: number | null;
  readonly ownerGroupId: number | null;
  readonly createdAt: string | null;
  readonly lines: readonly InvoiceLine[];
}

export interface InvoicePage {
  readonly content: readonly InvoiceSummary[];
  readonly page: number;
  readonly size: number;
  readonly totalElements: number;
  readonly totalPages: number;
}

export interface InvoiceLineGroup {
  readonly id: InvoiceLineGroupId;
  readonly lines: readonly InvoiceLine[];
}

function isPositiveInteger(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 1;
}

function isNonNegativeInteger(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

function normalizeString(value: unknown): string | null {
  if (typeof value !== 'string') {
    return null;
  }
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : null;
}

function normalizeNumber(value: unknown): number | null {
  return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

function normalizeDateOnly(value: unknown): string | null {
  const text = normalizeString(value);
  if (text === null || !DATE_ONLY_PATTERN.test(text)) {
    return null;
  }
  const parts = text.split('-');
  const year = Number(parts[0] ?? '');
  const month = Number(parts[1] ?? '');
  const day = Number(parts[2] ?? '');
  if (
    !Number.isInteger(year) ||
    !Number.isInteger(month) ||
    !Number.isInteger(day) ||
    month < 1 ||
    month > 12 ||
    day < 1 ||
    day > 31
  ) {
    return null;
  }
  const date = new Date(Date.UTC(year, month - 1, day));
  return date.getUTCFullYear() === year &&
    date.getUTCMonth() === month - 1 &&
    date.getUTCDate() === day
    ? text
    : null;
}

function normalizeDateTime(value: unknown): string | null {
  const text = normalizeString(value);
  if (text === null) {
    return null;
  }
  const millis = Date.parse(text);
  return Number.isNaN(millis) ? null : new Date(millis).toISOString();
}

function normalizeCurrency(value: unknown): string | null {
  const text = normalizeString(value)?.toUpperCase() ?? null;
  return text !== null && CURRENCY_PATTERN.test(text) ? text : null;
}

function normalizeSummary(raw: InvoiceSummaryResponse): InvoiceSummary | null {
  if (!isPositiveInteger(raw.id)) {
    return null;
  }
  return {
    id: raw.id,
    supplierCode: normalizeString(raw.supplierCode) ?? '',
    invoiceType: normalizeString(raw.invoiceType) ?? '',
    invoiceNumber: normalizeString(raw.invoiceNumber) ?? '',
    issueDate: normalizeDateOnly(raw.issueDate),
    billingPeriodStart: normalizeDateOnly(raw.billingPeriodStart),
    billingPeriodEnd: normalizeDateOnly(raw.billingPeriodEnd),
    totalAmount: normalizeNumber(raw.totalAmount),
    currency: normalizeCurrency(raw.currency),
  };
}

export function normalizeInvoiceSummary(
  raw: InvoiceSummaryResponse | null | undefined,
): InvoiceSummary | null {
  return raw === null || raw === undefined ? null : normalizeSummary(raw);
}

export function normalizeInvoices(
  rawInvoices: readonly (InvoiceSummaryResponse | null | undefined)[] | null | undefined,
): InvoiceSummary[] {
  if (!rawInvoices) {
    return [];
  }
  const invoices: InvoiceSummary[] = [];
  for (const raw of rawInvoices) {
    const invoice = normalizeInvoiceSummary(raw);
    if (invoice !== null) {
      invoices.push(invoice);
    }
  }
  return invoices;
}

export function normalizeInvoicePage(
  raw: InvoicePageResponse | null | undefined,
): InvoicePage {
  const content = normalizeInvoices(raw?.content);
  const size = isPositiveInteger(raw?.size) ? raw.size : DEFAULT_INVOICE_PAGE_SIZE;
  const totalElements = isNonNegativeInteger(raw?.totalElements)
    ? raw.totalElements
    : content.length;
  const totalPages = isNonNegativeInteger(raw?.totalPages)
    ? raw.totalPages
    : Math.ceil(totalElements / size);
  return {
    content,
    page: isNonNegativeInteger(raw?.page) ? raw.page : 0,
    size,
    totalElements,
    totalPages,
  };
}

export function invoiceLineGroupId(lineType: string | null | undefined): InvoiceLineGroupId {
  const normalized = normalizeString(lineType);
  if (normalized === null) {
    return 'OTHER';
  }
  const group = LINE_GROUP_BY_TYPE[normalized as InvoiceLineType];
  return group ?? 'OTHER';
}

export function normalizeInvoiceLine(
  raw: InvoiceLineResponse | null | undefined,
): InvoiceLine | null {
  if (raw === null || raw === undefined || !isPositiveInteger(raw.id)) {
    return null;
  }
  return {
    id: raw.id,
    lineType: normalizeString(raw.lineType) ?? '',
    concept: normalizeString(raw.concept) ?? '',
    quantity: normalizeNumber(raw.quantity),
    unit: normalizeString(raw.unit),
    unitPrice: normalizeNumber(raw.unitPrice),
    discountPercent: normalizeNumber(raw.discountPercent),
    amount: normalizeNumber(raw.amount),
    periodEndDate: normalizeDateOnly(raw.periodEndDate),
    sortOrder: isNonNegativeInteger(raw.sortOrder) ? raw.sortOrder : 0,
  };
}

export function normalizeInvoiceLines(
  rawLines: readonly (InvoiceLineResponse | null | undefined)[] | null | undefined,
): InvoiceLine[] {
  if (!rawLines) {
    return [];
  }
  const lines: InvoiceLine[] = [];
  for (const raw of rawLines) {
    const line = normalizeInvoiceLine(raw);
    if (line !== null) {
      lines.push(line);
    }
  }
  lines.sort((left, right) => left.sortOrder - right.sortOrder || left.id - right.id);
  return lines;
}

export function normalizeInvoiceDetail(
  raw: InvoiceDetailResponse | null | undefined,
): InvoiceDetail | null {
  if (raw === null || raw === undefined) {
    return null;
  }
  const summary = normalizeSummary(raw);
  if (summary === null) {
    return null;
  }
  return {
    ...summary,
    holderName: normalizeString(raw.holderName),
    supplyAddress: normalizeString(raw.supplyAddress),
    contractedPlan: normalizeString(raw.contractedPlan),
    contractNumber: normalizeString(raw.contractNumber),
    peakPowerKw: normalizeNumber(raw.peakPowerKw),
    valleyPowerKw: normalizeNumber(raw.valleyPowerKw),
    billedDays: isNonNegativeInteger(raw.billedDays) ? raw.billedDays : null,
    expectedPaymentDate: normalizeDateOnly(raw.expectedPaymentDate),
    energyAmount: normalizeNumber(raw.energyAmount),
    energyDiscountAmount: normalizeNumber(raw.energyDiscountAmount),
    regulatedChargesAmount: normalizeNumber(raw.regulatedChargesAmount),
    servicesOtherAmount: normalizeNumber(raw.servicesOtherAmount),
    vatAmount: normalizeNumber(raw.vatAmount),
    ownerGroupId: isPositiveInteger(raw.ownerGroupId) ? raw.ownerGroupId : null,
    createdAt: normalizeDateTime(raw.createdAt),
    lines: normalizeInvoiceLines(raw.lines),
  };
}

export function groupInvoiceLines(lines: readonly InvoiceLine[]): InvoiceLineGroup[] {
  const buckets: Record<InvoiceLineGroupId, InvoiceLine[]> = {
    POWER: [],
    ENERGY: [],
    SERVICES: [],
    TOTALS: [],
    OTHER: [],
  };
  for (const line of lines) {
    buckets[invoiceLineGroupId(line.lineType)].push(line);
  }
  return INVOICE_LINE_GROUPS.filter((id) => buckets[id].length > 0).map((id) => ({
    id,
    lines: buckets[id],
  }));
}

export function invoiceSupplierKey(code: string | null | undefined): string {
  const normalized = normalizeString(code)?.toUpperCase() ?? '';
  return (INVOICE_SUPPLIERS as readonly string[]).includes(normalized)
    ? `invoices.suppliers.${normalized}`
    : 'invoices.suppliers.UNKNOWN';
}

export function invoiceTypeKey(code: string | null | undefined): string {
  const normalized = normalizeString(code)?.toUpperCase() ?? '';
  return (INVOICE_TYPES as readonly string[]).includes(normalized)
    ? `invoices.types.${normalized}`
    : 'invoices.types.UNKNOWN';
}

export function invoiceLineTypeKey(lineType: string | null | undefined): string {
  const normalized = normalizeString(lineType)?.toUpperCase() ?? '';
  return (INVOICE_LINE_TYPES as readonly string[]).includes(normalized)
    ? `invoices.lineTypes.${normalized}`
    : 'invoices.lineTypes.UNKNOWN';
}

export function invoiceLineGroupKey(group: InvoiceLineGroupId): string {
  return `invoices.lineGroups.${group}`;
}

export function invoiceCurrency(currency: string | null | undefined): string {
  return normalizeCurrency(currency) ?? 'EUR';
}

export function invoiceDetailUrl(id: number): string {
  return `${INVOICES_LIST_URL}/${id}`;
}
