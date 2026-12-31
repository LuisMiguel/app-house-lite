/* tslint:disable */
/* eslint-disable */
export interface InvoiceSummaryResponse {
  billingPeriodEnd?: string;
  billingPeriodStart?: string;
  currency?: string;

  /**
   * Número de documento común a varias facturas del mismo PDF
   */
  documentNumber?: string;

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
   * Total a pagar del documento, si la factura lo expone
   */
  paymentTotalAmount?: number;

  /**
   * Código del proveedor
   */
  supplierCode?: string;
  totalAmount?: number;
}
