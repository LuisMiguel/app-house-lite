/* tslint:disable */
/* eslint-disable */
export interface InvoiceSummaryResponse {
  billingPeriodEnd?: string;
  billingPeriodStart?: string;
  currency?: string;

  /**
   * Identificador interno de la factura
   */
  id?: number;
  invoiceNumber?: string;

  /**
   * Tipo de factura
   */
  invoiceType?: string;
  issueDate?: string;

  /**
   * Código del proveedor
   */
  supplierCode?: string;
  totalAmount?: number;
}
