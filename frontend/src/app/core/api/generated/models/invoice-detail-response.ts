/* tslint:disable */
/* eslint-disable */
import { InvoiceLineResponse } from '../models/invoice-line-response';
import { WaterInvoiceDetailResponse } from '../models/water-invoice-detail-response';
export interface InvoiceDetailResponse {
  billedDays?: number;
  billingPeriodEnd?: string;
  billingPeriodStart?: string;
  contractNumber?: string;
  contractedPlan?: string;
  createdAt?: string;
  currency?: string;
  documentNumber?: string;
  energyAmount?: number;
  energyDiscountAmount?: number;
  expectedPaymentDate?: string;
  holderName?: string;
  id?: number;
  invoiceNumber?: string;
  invoiceType?: string;
  issueDate?: string;
  issuerName?: string;
  issuerTaxId?: string;
  lines?: Array<InvoiceLineResponse>;
  ownerGroupId?: number;
  paymentTotalAmount?: number;
  peakPowerKw?: number;
  regulatedChargesAmount?: number;
  servicesOtherAmount?: number;
  supplierCode?: string;
  supplyAddress?: string;
  totalAmount?: number;
  valleyPowerKw?: number;
  vatAmount?: number;
  waterDetail?: WaterInvoiceDetailResponse;
}
